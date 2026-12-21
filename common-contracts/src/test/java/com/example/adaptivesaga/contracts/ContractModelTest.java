package com.example.adaptivesaga.contracts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.adaptivesaga.contracts.command.Command;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageKind;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.Event;
import com.example.adaptivesaga.contracts.event.OrderCreated;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class ContractModelTest {

    @Test
    void everyCommandAndEventRecordHasExactlyOneMessageType() {
        List<Class<?>> payloadClasses = new ArrayList<>();
        payloadClasses.addAll(Arrays.asList(Command.class.getPermittedSubclasses()));
        payloadClasses.addAll(Arrays.asList(Event.class.getPermittedSubclasses()));

        List<Class<?>> mapped = Arrays.stream(MessageType.values())
                .<Class<?>>map(MessageType::payloadType)
                .toList();

        assertThat(mapped).doesNotHaveDuplicates().containsExactlyInAnyOrderElementsOf(payloadClasses);
    }

    @ParameterizedTest
    @EnumSource(MessageType.class)
    void commandsNameATargetParticipantAndEventsDoNot(MessageType type) {
        boolean isCommand = Command.class.isAssignableFrom(type.payloadType());

        assertThat(type.kind()).isEqualTo(isCommand ? MessageKind.COMMAND : MessageKind.EVENT);
        assertThat(type.target().isPresent()).isEqualTo(isCommand);
    }

    @Test
    void idempotencyKeyIsDeterministicAcrossRetries() {
        UUID saga = UUID.randomUUID();

        IdempotencyKey first = IdempotencyKey.of(saga, StepName.AUTHORIZE_PAYMENT, StepAction.EXECUTE);
        IdempotencyKey retry = IdempotencyKey.of(saga, StepName.AUTHORIZE_PAYMENT, StepAction.EXECUTE);

        assertThat(retry).isEqualTo(first);
        assertThat(first.value()).isEqualTo(saga + ":AUTHORIZE_PAYMENT:EXECUTE");
    }

    @Test
    void compensationAndOtherStepsGetDifferentKeys() {
        UUID saga = UUID.randomUUID();

        assertThat(IdempotencyKey.of(saga, StepName.AUTHORIZE_PAYMENT, StepAction.COMPENSATE))
                .isNotEqualTo(IdempotencyKey.of(saga, StepName.AUTHORIZE_PAYMENT, StepAction.EXECUTE))
                .isNotEqualTo(IdempotencyKey.of(saga, StepName.RESERVE_INVENTORY, StepAction.COMPENSATE))
                .isNotEqualTo(IdempotencyKey.of(UUID.randomUUID(), StepName.AUTHORIZE_PAYMENT, StepAction.COMPENSATE));
    }

    @Test
    void idempotencyKeyRejectsBlankAndOverlongValues() {
        assertThatThrownBy(() -> new IdempotencyKey(" ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdempotencyKey("k".repeat(IdempotencyKey.MAX_LENGTH + 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new IdempotencyKey(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void moneyRejectsNegativeAmountsExtraDecimalsAndBadCurrencies() {
        assertThatThrownBy(() -> new Money(new BigDecimal("-0.01"), "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(new BigDecimal("1.001"), "EUR"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Money(BigDecimal.ONE, "eur")).isInstanceOf(IllegalArgumentException.class);
        assertThat(new Money(new BigDecimal("1.500"), "EUR").amount()).isEqualByComparingTo("1.5");
    }

    @Test
    void orderLineRejectsNonPositiveQuantities() {
        assertThatThrownBy(() -> new OrderLine("SKU-1", 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new OrderLine(" ", 1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void envelopeRejectsAPayloadThatDoesNotMatchItsType() {
        assertThatThrownBy(() -> new MessageEnvelope(
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        StepName.CREATE_ORDER,
                        UUID.randomUUID(),
                        UUID.randomUUID(),
                        new IdempotencyKey("k"),
                        MessageType.ORDER_CANCELLED,
                        MessageEnvelope.CURRENT_SCHEMA_VERSION,
                        SampleMessages.OCCURRED_AT,
                        new OrderCreated(UUID.randomUUID())))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void createDerivesTypeAndUsesTheCurrentSchemaVersion() {
        MessageEnvelope envelope = MessageEnvelope.create(
                SampleMessages.SAGA_ID,
                SampleMessages.STEP_ID,
                StepName.CREATE_ORDER,
                SampleMessages.CORRELATION_ID,
                IdempotencyKey.of(SampleMessages.SAGA_ID, StepName.CREATE_ORDER, StepAction.EXECUTE),
                SampleMessages.OCCURRED_AT,
                SampleMessages.payloadFor(MessageType.CREATE_ORDER));

        assertThat(envelope.type()).isEqualTo(MessageType.CREATE_ORDER);
        assertThat(envelope.schemaVersion()).isEqualTo(MessageEnvelope.CURRENT_SCHEMA_VERSION);
        assertThat(envelope.causationId()).isNull();
    }

    @Test
    void anEventMustNameTheMessageItAnswers() {
        assertThatThrownBy(() -> MessageEnvelope.create(
                        SampleMessages.SAGA_ID,
                        SampleMessages.STEP_ID,
                        StepName.CREATE_ORDER,
                        SampleMessages.CORRELATION_ID,
                        IdempotencyKey.of(SampleMessages.SAGA_ID, StepName.CREATE_ORDER, StepAction.EXECUTE),
                        SampleMessages.OCCURRED_AT,
                        new OrderCreated(SampleMessages.ORDER_ID)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("causationId");
    }

    @Test
    void replyKeepsTheRoutingFactsOfTheCommandWithAFreshMessageId() {
        MessageEnvelope command = MessageEnvelope.create(
                SampleMessages.SAGA_ID,
                SampleMessages.STEP_ID,
                StepName.CREATE_ORDER,
                SampleMessages.CORRELATION_ID,
                IdempotencyKey.of(SampleMessages.SAGA_ID, StepName.CREATE_ORDER, StepAction.EXECUTE),
                SampleMessages.OCCURRED_AT,
                SampleMessages.payloadFor(MessageType.CREATE_ORDER));

        MessageEnvelope reply =
                command.replyWith(SampleMessages.OCCURRED_AT.plusSeconds(1), new OrderCreated(SampleMessages.ORDER_ID));

        assertThat(reply.messageId()).isNotEqualTo(command.messageId());
        assertThat(reply.causationId()).isEqualTo(command.messageId());
        assertThat(reply.type()).isEqualTo(MessageType.ORDER_CREATED);
        assertThat(reply)
                .extracting(
                        MessageEnvelope::sagaId,
                        MessageEnvelope::stepId,
                        MessageEnvelope::stepName,
                        MessageEnvelope::correlationId,
                        MessageEnvelope::idempotencyKey)
                .containsExactly(
                        command.sagaId(),
                        command.stepId(),
                        command.stepName(),
                        command.correlationId(),
                        command.idempotencyKey());
    }
}
