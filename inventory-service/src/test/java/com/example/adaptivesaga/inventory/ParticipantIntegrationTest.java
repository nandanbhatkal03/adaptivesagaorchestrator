package com.example.adaptivesaga.inventory;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.MessagingTopology;
import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.inventory.application.ServiceIdentity;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.amqp.core.AmqpAdmin;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Base for participant integration tests: one PostgreSQL and one RabbitMQ per JVM, the broker loaded with
 * the real {@code infrastructure/rabbitmq/definitions.json} (ADR-0007 §9). Replies are read from a
 * temporary queue bound to this participant's reply routing key.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class ParticipantIntegrationTest {

    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(System.getProperty("test.postgres.image"));

    @ServiceConnection
    static final RabbitMQContainer RABBIT = new RabbitMQContainer(System.getProperty("test.rabbitmq.image"));

    private static final String TAP_QUEUE = "test.tap." + ServiceIdentity.SELF.id();

    static {
        POSTGRES.start();
        RABBIT.start();
        RABBIT.copyFileToContainer(
                MountableFile.forHostPath("../infrastructure/rabbitmq/definitions.json"), "/tmp/definitions.json");
        exec("rabbitmqctl", "import_definitions", "/tmp/definitions.json");
    }

    @Autowired
    protected RabbitTemplate rabbit;

    @Autowired
    protected JdbcTemplate jdbc;

    protected final EnvelopeCodec codec = new EnvelopeCodec();

    @Autowired
    private AmqpAdmin admin;

    @BeforeEach
    void drainTap() {
        admin.declareQueue(
                new Queue(TAP_QUEUE, true, false, false)); // RabbitMQ 4 forbids transient non-exclusive queues
        admin.declareBinding(new Binding(
                TAP_QUEUE,
                Binding.DestinationType.QUEUE,
                MessagingTopology.EVENTS_EXCHANGE,
                ServiceIdentity.SELF.replyRoutingKey(),
                null));
        while (rabbit.receive(TAP_QUEUE) != null) {
            // discard replies left by earlier tests
        }
    }

    private static void exec(String... command) {
        try {
            ExecResult result = RABBIT.execInContainer(command);
            if (result.getExitCode() != 0) {
                throw new IllegalStateException(String.join(" ", command) + " failed: " + result.getStderr());
            }
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    protected static MessageEnvelope command(UUID sagaId, StepName step, StepAction action, Payload payload) {
        return MessageEnvelope.create(
                sagaId,
                UUID.randomUUID(),
                step,
                UUID.randomUUID(),
                IdempotencyKey.of(sagaId, step, action),
                Instant.now(),
                payload);
    }

    /** A redelivery-style copy: same operation and key, new message ID (what an orchestrator retry sends). */
    protected static MessageEnvelope retryOf(MessageEnvelope c) {
        return MessageEnvelope.create(
                c.sagaId(),
                c.stepId(),
                c.stepName(),
                c.correlationId(),
                c.idempotencyKey(),
                Instant.now(),
                c.payload());
    }

    protected void send(MessageEnvelope envelope) {
        sendRaw(codec.encode(envelope), envelope.messageId().toString());
    }

    protected void sendRaw(byte[] body, String messageId) {
        MessageProperties props = new MessageProperties();
        props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        props.setMessageId(messageId);
        rabbit.send(
                MessagingTopology.COMMANDS_EXCHANGE,
                ServiceIdentity.SELF.commandRoutingKey(),
                new Message(body, props));
    }

    /** Waits for the next reply matching {@code filter}; replies that do not match are kept for later calls. */
    protected MessageEnvelope awaitReply(Predicate<MessageEnvelope> filter) {
        List<MessageEnvelope> skipped = new ArrayList<>();
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        while (System.nanoTime() < deadline) {
            Message m = rabbit.receive(TAP_QUEUE, 500);
            if (m == null) {
                continue;
            }
            MessageEnvelope reply = codec.decode(m.getBody());
            if (filter.test(reply)) {
                return reply;
            }
            skipped.add(reply);
        }
        throw new AssertionError("no matching reply within 15 s; other replies seen: " + skipped);
    }

    /** The reply that names exactly this command (attempt) as its cause (ADR-0008). */
    protected MessageEnvelope awaitReplyTo(MessageEnvelope command) {
        MessageEnvelope reply = awaitReply(r -> r.idempotencyKey().equals(command.idempotencyKey()));
        assertThat(reply.causationId()).as("causationId of the reply").isEqualTo(command.messageId());
        return reply;
    }

    /** Asserts that no further reply for this key arrives within {@code wait}. */
    protected void assertNoReplyTo(MessageEnvelope command, Duration wait) {
        long deadline = System.nanoTime() + wait.toNanos();
        while (System.nanoTime() < deadline) {
            Message m = rabbit.receive(TAP_QUEUE, 200);
            if (m != null) {
                assertThat(codec.decode(m.getBody()).idempotencyKey()).isNotEqualTo(command.idempotencyKey());
            }
        }
    }

    protected Message awaitDeadLetter(Duration wait) {
        return rabbit.receive(
                MessagingTopology.deadLetterQueueFor(ServiceIdentity.SELF.commandQueue()), wait.toMillis());
    }
}
