package com.example.adaptivesaga.order;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.ApproveOrderCommand;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;

/** order-service command handling over the real broker and database (ADR-0005, ADR-0007 §7). */
class OrderCommandHandlingIT extends ParticipantIntegrationTest {

    @Test
    void createApproveAndCancelChangeTheOrderAndReplyThroughTheOutbox() {
        UUID sagaId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        MessageEnvelope create = command(sagaId, StepName.CREATE_ORDER, StepAction.EXECUTE, createOrder(orderId));

        send(create);
        MessageEnvelope created = awaitReplyTo(create);

        assertThat(created.type()).isEqualTo(MessageType.ORDER_CREATED);
        assertThat(created.sagaId()).isEqualTo(sagaId);
        assertThat(created.stepId()).isEqualTo(create.stepId());
        assertThat(status(orderId)).isEqualTo("PENDING");
        assertThat(jdbc.queryForObject("select count(*) from order_line where order_id = ?", Integer.class, orderId))
                .isEqualTo(2);
        await().untilAsserted(() -> assertThat(jdbc.queryForObject(
                        "select count(*) from outbox_message where published_at is null", Integer.class))
                .isZero());

        MessageEnvelope approve =
                command(sagaId, StepName.APPROVE_ORDER, StepAction.EXECUTE, new ApproveOrderCommand(orderId));
        send(approve);
        assertThat(awaitReplyTo(approve).type()).isEqualTo(MessageType.ORDER_APPROVED);
        assertThat(status(orderId)).isEqualTo("APPROVED");

        MessageEnvelope cancel = command(
                sagaId,
                StepName.CREATE_ORDER,
                StepAction.COMPENSATE,
                new CancelOrderCommand(orderId, "SAGA_COMPENSATION"));
        send(cancel);
        assertThat(awaitReplyTo(cancel).type()).isEqualTo(MessageType.ORDER_CANCELLED);
        assertThat(status(orderId)).isEqualTo("CANCELLED");
    }

    @Test
    void sameMessageTwiceHasOneEffectAndARetryReplaysTheRecordedResult() {
        UUID sagaId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        MessageEnvelope create = command(sagaId, StepName.CREATE_ORDER, StepAction.EXECUTE, createOrder(orderId));

        send(create);
        MessageEnvelope first = awaitReplyTo(create);
        send(create); // broker redelivery: same message ID
        assertNoReplyTo(create, Duration.ofSeconds(2));

        MessageEnvelope retry = retryOf(create); // orchestrator retry: same key, new message ID
        send(retry);
        MessageEnvelope replayed = awaitReplyTo(retry);

        assertThat(replayed.type()).isEqualTo(MessageType.ORDER_CREATED);
        assertThat(replayed.messageId()).isNotEqualTo(first.messageId());
        assertThat(jdbc.queryForObject(
                        "select count(*) from customer_order where order_id = ?", Integer.class, orderId))
                .isEqualTo(1);
        assertThat(jdbc.queryForObject(
                        "select outcome from idempotency_record where idempotency_key = ?",
                        String.class,
                        create.idempotencyKey().value()))
                .isEqualTo("COMMITTED");
    }

    @Test
    void secondCreateForAnExistingOrderIsRejectedAndRecorded() {
        UUID orderId = UUID.randomUUID();
        MessageEnvelope first =
                command(UUID.randomUUID(), StepName.CREATE_ORDER, StepAction.EXECUTE, createOrder(orderId));
        send(first);
        awaitReplyTo(first);

        MessageEnvelope other =
                command(UUID.randomUUID(), StepName.CREATE_ORDER, StepAction.EXECUTE, createOrder(orderId));
        send(other);

        assertThat(awaitReplyTo(other).type()).isEqualTo(MessageType.ORDER_REJECTED);
    }

    @Test
    void cancellingAnUnknownOrderFailsWithoutBeingRecorded() {
        UUID orderId = UUID.randomUUID();
        MessageEnvelope cancel = command(
                UUID.randomUUID(), StepName.CREATE_ORDER, StepAction.COMPENSATE, new CancelOrderCommand(orderId, "X"));

        send(cancel);
        MessageEnvelope reply = awaitReplyTo(cancel);

        assertThat(reply.payload()).isInstanceOfSatisfying(OperationFailed.class, f -> {
            assertThat(f.errorCode()).isEqualTo("ORDER_NOT_FOUND");
            assertThat(f.retryable()).isFalse();
        });
        assertThat(jdbc.queryForObject(
                        "select count(*) from idempotency_record where idempotency_key = ?",
                        Integer.class,
                        cancel.idempotencyKey().value()))
                .isZero();
    }

    @Test
    void malformedCommandIsDeadLettered() {
        String id = UUID.randomUUID().toString();
        sendRaw("{\"not\":\"an envelope\"}".getBytes(StandardCharsets.UTF_8), id);

        Message dead = awaitDeadLetter(Duration.ofSeconds(10));
        assertThat(dead).isNotNull();
        assertThat(dead.getMessageProperties().getMessageId()).isEqualTo(id);
    }

    private String status(UUID orderId) {
        return jdbc.queryForObject("select status from customer_order where order_id = ?", String.class, orderId);
    }

    private static CreateOrderCommand createOrder(UUID orderId) {
        return new CreateOrderCommand(
                orderId,
                "c-1",
                List.of(new OrderLine("SKU-1", 2), new OrderLine("SKU-2", 1)),
                new Money(new BigDecimal("59.90"), "EUR"));
    }
}
