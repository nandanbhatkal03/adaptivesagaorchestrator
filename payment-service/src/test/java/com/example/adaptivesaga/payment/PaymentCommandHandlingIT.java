package com.example.adaptivesaga.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.PaymentDeclined;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** payment-service command handling over the real broker and database (T04 decline, ADR-0007 §7–8). */
class PaymentCommandHandlingIT extends ParticipantIntegrationTest {

    @Test
    void authorizeThenRefund() {
        UUID sagaId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        MessageEnvelope authorize =
                command(sagaId, StepName.AUTHORIZE_PAYMENT, StepAction.EXECUTE, authorize(orderId, "c-1", "59.90"));

        send(authorize);
        assertThat(awaitReplyTo(authorize).type()).isEqualTo(MessageType.PAYMENT_AUTHORIZED);
        assertThat(status(orderId)).isEqualTo("AUTHORIZED");

        MessageEnvelope refund = command(
                sagaId,
                StepName.AUTHORIZE_PAYMENT,
                StepAction.COMPENSATE,
                new RefundPaymentCommand(orderId, new Money(new BigDecimal("59.90"), "EUR")));
        send(refund);
        assertThat(awaitReplyTo(refund).type()).isEqualTo(MessageType.PAYMENT_REFUNDED);
        assertThat(status(orderId)).isEqualTo("REFUNDED");
    }

    @Test
    void amountAboveTheSimulatedLimitIsDeclinedAndTheDeclineIsReplayedOnRetry() {
        UUID orderId = UUID.randomUUID();
        MessageEnvelope authorize = command(
                UUID.randomUUID(),
                StepName.AUTHORIZE_PAYMENT,
                StepAction.EXECUTE,
                authorize(orderId, "c-1", "10000.01"));

        send(authorize);
        assertThat(awaitReplyTo(authorize).payload())
                .isInstanceOfSatisfying(
                        PaymentDeclined.class, d -> assertThat(d.reasonCode()).isEqualTo("LIMIT_EXCEEDED"));
        MessageEnvelope retry = retryOf(authorize);
        send(retry);
        assertThat(awaitReplyTo(retry).type()).isEqualTo(MessageType.PAYMENT_DECLINED);

        assertThat(status(orderId)).isEqualTo("DECLINED");
        assertThat(jdbc.queryForObject("select count(*) from payment where order_id = ?", Integer.class, orderId))
                .isEqualTo(1);
    }

    @Test
    void transientFaultHookIsOffWithoutTheFaultProfile() {
        MessageEnvelope authorize = command(
                UUID.randomUUID(),
                StepName.AUTHORIZE_PAYMENT,
                StepAction.EXECUTE,
                authorize(UUID.randomUUID(), "fault-transient-1", "10.00"));

        send(authorize);

        assertThat(awaitReplyTo(authorize).type()).isEqualTo(MessageType.PAYMENT_AUTHORIZED);
    }

    static AuthorizePaymentCommand authorize(UUID orderId, String customerId, String amount) {
        return new AuthorizePaymentCommand(orderId, customerId, new Money(new BigDecimal(amount), "EUR"));
    }

    private String status(UUID orderId) {
        return jdbc.queryForObject("select status from payment where order_id = ?", String.class, orderId);
    }
}
