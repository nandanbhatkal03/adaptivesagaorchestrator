package com.example.adaptivesaga.payment;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;

/** The T02 hook (ADR-0007 §8): with the fault profile the first two attempts fail transiently, the third commits. */
@ActiveProfiles("fault")
class PaymentTransientFaultIT extends ParticipantIntegrationTest {

    @Test
    void firstAttemptsFailRetryablyWithoutAnyEffectThenTheRetrySucceeds() {
        UUID orderId = UUID.randomUUID();
        MessageEnvelope authorize = command(
                UUID.randomUUID(),
                StepName.AUTHORIZE_PAYMENT,
                StepAction.EXECUTE,
                PaymentCommandHandlingIT.authorize(orderId, "fault-transient-7", "25.00"));

        for (int attempt = 1; attempt <= 2; attempt++) {
            MessageEnvelope sent = attempt == 1 ? authorize : retryOf(authorize);
            send(sent);
            assertThat(awaitReplyTo(sent).payload())
                    .isInstanceOfSatisfying(
                            OperationFailed.class,
                            f -> assertThat(f.retryable()).isTrue());
            assertThat(jdbc.queryForObject("select count(*) from payment where order_id = ?", Integer.class, orderId))
                    .isZero();
        }
        MessageEnvelope last = retryOf(authorize);
        send(last);

        assertThat(awaitReplyTo(last).type()).isEqualTo(MessageType.PAYMENT_AUTHORIZED);
    }
}
