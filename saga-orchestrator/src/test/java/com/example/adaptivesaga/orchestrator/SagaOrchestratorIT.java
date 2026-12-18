package com.example.adaptivesaga.orchestrator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.MessagingTopology;
import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.Participant;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.InventoryReserved;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.OrderApproved;
import com.example.adaptivesaga.contracts.event.OrderCancelled;
import com.example.adaptivesaga.contracts.event.OrderCreated;
import com.example.adaptivesaga.contracts.event.OrderRejected;
import com.example.adaptivesaga.contracts.event.PaymentAuthorized;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The orchestrator over a real PostgreSQL and RabbitMQ (real {@code definitions.json}); the test plays the
 * participants by reading their command queues and publishing replies. Short retry delays keep it fast.
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "saga.recovery.base-delay=50ms",
            "saga.recovery.max-delay=100ms",
            "saga.recovery.max-jitter=0ms",
            "saga.step-timeout=3s"
        })
class SagaOrchestratorIT {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(System.getProperty("test.postgres.image"));

    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer(System.getProperty("test.rabbitmq.image"));

    static {
        POSTGRES.start();
        RABBIT.start();
        RABBIT.copyFileToContainer(
                MountableFile.forHostPath("../infrastructure/rabbitmq/definitions.json"), "/tmp/definitions.json");
        try {
            ExecResult r = RABBIT.execInContainer("rabbitmqctl", "import_definitions", "/tmp/definitions.json");
            if (r.getExitCode() != 0) {
                throw new IllegalStateException(r.getStderr());
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();
    private final EnvelopeCodec codec = new EnvelopeCodec();

    @LocalServerPort
    private int port;

    @Autowired
    private RabbitTemplate rabbit;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void isolateFromEarlierTests() {
        // Sagas left unfinished by earlier tests must not time out and send commands into this one.
        jdbc.update("update saga_instance set next_wakeup_at = null");
        for (Participant p : Participant.values()) {
            while (rabbit.receive(p.commandQueue()) != null) {
                // leftovers of earlier tests
            }
        }
    }

    @Test
    void t01HappyPathCompletesAndTheStateSequenceIsVisible() throws Exception {
        JsonNode started = startOrder("c-1", "59.90");
        UUID sagaId = UUID.fromString(started.get("sagaId").stringValue());
        UUID orderId = UUID.fromString(started.get("orderId").stringValue());
        assertThat(started.get("sagaUrl").stringValue()).isEqualTo("/api/sagas/" + sagaId);

        reply(expect(Participant.ORDER, MessageType.CREATE_ORDER), new OrderCreated(orderId));
        reply(
                expect(Participant.INVENTORY, MessageType.RESERVE_INVENTORY),
                new InventoryReserved(orderId, UUID.randomUUID()));
        reply(
                expect(Participant.PAYMENT, MessageType.AUTHORIZE_PAYMENT),
                new PaymentAuthorized(orderId, UUID.randomUUID()));
        reply(expect(Participant.ORDER, MessageType.APPROVE_ORDER), new OrderApproved(orderId));

        JsonNode saga = awaitStatus(sagaId, "COMPLETED");
        assertThat(saga.get("recoveryMode").stringValue()).isEqualTo("FIXED");
        assertThat(saga.get("steps").valueStream().map(s -> s.get("status").stringValue()))
                .containsOnly("SUCCEEDED");
        assertThat(sagaTransitions(saga)).containsExactly("STARTED", "RUNNING", "COMPLETED");
        assertThat(stepTransitions(saga, "CREATE_ORDER"))
                .containsExactly("COMMAND_PUBLISHED", "IN_PROGRESS", "SUCCEEDED");
        assertThat(jdbc.queryForObject(
                        "select count(*) from orchestrator_outbox where published_at is null", Integer.class))
                .isZero();
    }

    @Test
    void t02TransientFailureIsRetriedWithTheSameKey() throws Exception {
        JsonNode started = startOrder("c-2", "10.00");
        UUID sagaId = UUID.fromString(started.get("sagaId").stringValue());
        UUID orderId = UUID.fromString(started.get("orderId").stringValue());

        reply(expect(Participant.ORDER, MessageType.CREATE_ORDER), new OrderCreated(orderId));
        MessageEnvelope first = expect(Participant.INVENTORY, MessageType.RESERVE_INVENTORY);
        reply(first, new OperationFailed("DB_BUSY", "simulated", true));
        MessageEnvelope retry = expect(Participant.INVENTORY, MessageType.RESERVE_INVENTORY);

        assertThat(retry.idempotencyKey()).isEqualTo(first.idempotencyKey());
        assertThat(retry.messageId()).isNotEqualTo(first.messageId());
        reply(retry, new InventoryReserved(orderId, UUID.randomUUID()));
        reply(
                expect(Participant.PAYMENT, MessageType.AUTHORIZE_PAYMENT),
                new PaymentAuthorized(orderId, UUID.randomUUID()));
        reply(expect(Participant.ORDER, MessageType.APPROVE_ORDER), new OrderApproved(orderId));

        JsonNode saga = awaitStatus(sagaId, "COMPLETED");
        assertThat(sagaTransitions(saga))
                .containsExactly("STARTED", "RUNNING", "WAITING_FOR_RETRY", "RUNNING", "COMPLETED");
        assertThat(jdbc.queryForList(
                        "select selected_action from recovery_decision where saga_id = ?", String.class, sagaId))
                .containsExactly("RETRY");
    }

    @Test
    void t04RejectionIsRetriedToTheBudgetThenCompensated() throws Exception {
        JsonNode started = startOrder("c-3", "10.00");
        UUID sagaId = UUID.fromString(started.get("sagaId").stringValue());
        UUID orderId = UUID.fromString(started.get("orderId").stringValue());

        reply(expect(Participant.ORDER, MessageType.CREATE_ORDER), new OrderCreated(orderId));
        for (int attempt = 1; attempt <= 3; attempt++) {
            reply(
                    expect(Participant.INVENTORY, MessageType.RESERVE_INVENTORY),
                    new InventoryRejected(orderId, "INSUFFICIENT_STOCK"));
        }
        MessageEnvelope cancel = expect(Participant.ORDER, MessageType.CANCEL_ORDER);
        assertThat(cancel.idempotencyKey().value()).isEqualTo(sagaId + ":CREATE_ORDER:COMPENSATE");
        reply(cancel, new OrderCancelled(orderId));

        JsonNode saga = awaitStatus(sagaId, "FAILED_COMPENSATED");
        assertThat(sagaTransitions(saga))
                .containsExactly(
                        "STARTED",
                        "RUNNING",
                        "WAITING_FOR_RETRY",
                        "RUNNING",
                        "WAITING_FOR_RETRY",
                        "RUNNING",
                        "COMPENSATING",
                        "FAILED_COMPENSATED");
        assertThat(saga.get("compensations").get(0).get("status").stringValue()).isEqualTo("COMPENSATED");
        assertThat(jdbc.queryForList(
                        "select selected_action from recovery_decision where saga_id = ? order by decision_time",
                        String.class,
                        sagaId))
                .containsExactly("RETRY", "RETRY", "COMPENSATE");
    }

    @Test
    void duplicateAndLateRepliesAreRecordedButNotApplied() throws Exception {
        JsonNode started = startOrder("c-4", "10.00");
        UUID sagaId = UUID.fromString(started.get("sagaId").stringValue());
        UUID orderId = UUID.fromString(started.get("orderId").stringValue());
        MessageEnvelope create = expect(Participant.ORDER, MessageType.CREATE_ORDER);
        MessageEnvelope created = create.replyWith(java.time.Instant.now(), new OrderCreated(orderId));

        publish(created, Participant.ORDER);
        publish(created, Participant.ORDER); // same message ID again
        expect(Participant.INVENTORY, MessageType.RESERVE_INVENTORY);
        publish(create.replyWith(java.time.Instant.now(), new OrderCreated(orderId)), Participant.ORDER); // late copy

        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> assertThat(jdbc.queryForList(
                                "select processing_status from orchestrator_inbox where saga_id = ? order by received_at",
                                String.class,
                                sagaId))
                        .containsExactly("APPLIED", "STALE"));
        assertThat(jdbc.queryForObject(
                        "select count(*) from saga_step_execution where saga_id = ? and status = 'SUCCEEDED'",
                        Integer.class,
                        sagaId))
                .isEqualTo(1);
    }

    @Test
    void aSagaThatCannotBeProcessedDoesNotBlockTheTimeoutsOfOthers() throws Exception {
        UUID brokenId = UUID.fromString(startOrder("c-5", "10.00").get("sagaId").stringValue());
        expect(Participant.ORDER, MessageType.CREATE_ORDER);
        await().atMost(Duration.ofSeconds(10))
                .until(() -> "IN_PROGRESS"
                        .equals(jdbc.queryForObject(
                                "select status from saga_step_execution where saga_id = ? and step_order = 1",
                                String.class,
                                brokenId)));
        jdbc.update(
                "update saga_instance set saga_data = '{}', next_wakeup_at = now() - interval '1 hour' where saga_id = ?",
                brokenId);

        JsonNode started = startOrder("c-6", "10.00");
        UUID sagaId = UUID.fromString(started.get("sagaId").stringValue());
        UUID orderId = UUID.fromString(started.get("orderId").stringValue());
        MessageEnvelope first = expect(Participant.ORDER, MessageType.CREATE_ORDER);
        // No reply: only the scheduler can notice the timeout and send the retry.
        MessageEnvelope retry = expect(Participant.ORDER, MessageType.CREATE_ORDER);

        assertThat(retry.sagaId()).isEqualTo(sagaId);
        assertThat(retry.idempotencyKey()).isEqualTo(first.idempotencyKey());
        reply(retry, new OrderRejected(orderId, "TEST"));
        reply(expect(Participant.ORDER, MessageType.CREATE_ORDER), new OrderRejected(orderId, "TEST"));
        awaitStatus(sagaId, "FAILED_UNRECOVERABLE");
        assertThat(jdbc.queryForList(
                        "select failure_class from recovery_decision where saga_id = ? order by decision_time",
                        String.class,
                        sagaId))
                .containsExactly("TIMEOUT", "REJECTED", "REJECTED");
    }

    @Test
    void invalidRequestsAreRejectedWithProblemDetails() throws Exception {
        HttpResponse<String> noLines =
                post("{\"customerId\":\"c\",\"lines\":[],\"total\":{\"amount\":1,\"currency\":\"EUR\"}}");
        HttpResponse<String> dupSku = post("{\"customerId\":\"c\",\"lines\":[{\"sku\":\"A\",\"quantity\":1},"
                + "{\"sku\":\"A\",\"quantity\":2}],\"total\":{\"amount\":1,\"currency\":\"EUR\"}}");
        HttpResponse<String> zero = post("{\"customerId\":\"c\",\"lines\":[{\"sku\":\"A\",\"quantity\":1}],"
                + "\"total\":{\"amount\":0,\"currency\":\"EUR\"}}");

        for (HttpResponse<String> r : List.of(noLines, dupSku, zero)) {
            assertThat(r.statusCode()).isEqualTo(400);
            assertThat(r.headers().firstValue("Content-Type"))
                    .hasValueSatisfying(ct -> assertThat(ct).startsWith("application/problem+json"));
            assertThat(r.body()).doesNotContain("exception", "trace");
        }
        assertThat(get("/api/sagas/" + UUID.randomUUID()).statusCode()).isEqualTo(404);
        assertThat(jdbc.queryForObject(
                        "select count(*) from saga_instance where saga_data::text like '%\"customerId\":\"c\"%'",
                        Integer.class))
                .isZero();
    }

    private JsonNode startOrder(String customerId, String amount) throws Exception {
        HttpResponse<String> response = post(json.writeValueAsString(Map.of(
                "customerId", customerId,
                "lines", List.of(Map.of("sku", "SKU-1", "quantity", 2)),
                "total", Map.of("amount", amount, "currency", "EUR"))));
        assertThat(response.statusCode()).isEqualTo(202);
        assertThat(response.headers().firstValue("Location")).isPresent();
        return json.readTree(response.body());
    }

    private MessageEnvelope expect(Participant participant, MessageType type) {
        Message m = rabbit.receive(participant.commandQueue(), 10_000);
        assertThat(m).as("a command on " + participant.commandQueue()).isNotNull();
        MessageEnvelope command = codec.decode(m.getBody());
        assertThat(command.type()).isEqualTo(type);
        return command;
    }

    private void reply(MessageEnvelope command, Payload payload) {
        publish(
                command.replyWith(java.time.Instant.now(), payload),
                command.type().target().orElseThrow());
    }

    private void publish(MessageEnvelope reply, Participant from) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setMessageId(reply.messageId().toString());
        rabbit.send(MessagingTopology.EVENTS_EXCHANGE, from.replyRoutingKey(), new Message(codec.encode(reply), props));
    }

    private JsonNode awaitStatus(UUID sagaId, String status) {
        return await().atMost(Duration.ofSeconds(15))
                .until(
                        () -> json.readTree(get("/api/sagas/" + sagaId).body()),
                        n -> status.equals(n.get("status").stringValue()));
    }

    private static List<String> sagaTransitions(JsonNode saga) {
        return saga.get("transitions")
                .valueStream()
                .filter(t -> "SAGA".equals(t.get("scope").stringValue()))
                .map(t -> t.get("to").stringValue())
                .toList();
    }

    private static List<String> stepTransitions(JsonNode saga, String step) {
        return saga.get("transitions")
                .valueStream()
                .filter(t -> step.equals(t.path("stepName").stringValue(null)))
                .map(t -> t.get("to").stringValue())
                .toList();
    }

    private HttpResponse<String> post(String body) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/orders"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return http.send(
                HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                        .GET()
                        .build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
