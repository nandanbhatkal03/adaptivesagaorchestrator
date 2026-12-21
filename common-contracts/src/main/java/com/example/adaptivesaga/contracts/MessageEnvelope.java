package com.example.adaptivesaga.contracts;

import com.example.adaptivesaga.contracts.enums.MessageKind;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.UUID;

/**
 * Every command and event travels in this envelope.
 *
 * @param messageId unique per message (and per redelivery-safe publish); consumers deduplicate on it
 * @param sagaId the Saga instance the message belongs to
 * @param stepId the step execution the message belongs to
 * @param stepName the Saga step, e.g. {@code RESERVE_INVENTORY}
 * @param correlationId propagated end to end for logs and traces
 * @param causationId the {@code messageId} of the message this one answers. Required for events: a reply
 *     names the exact command attempt it answers (ADR-0008). {@code null} for commands in schema v2
 * @param idempotencyKey stable across retries of the same operation (see {@link IdempotencyKey})
 * @param type wire type; must match the payload class
 * @param schemaVersion contract version; receivers reject versions they do not know
 * @param occurredAt when the sender created the message
 * @param payload the typed body
 */
public record MessageEnvelope(
        UUID messageId,
        UUID sagaId,
        UUID stepId,
        StepName stepName,
        UUID correlationId,
        UUID causationId,
        IdempotencyKey idempotencyKey,
        MessageType type,
        int schemaVersion,
        Instant occurredAt,
        Payload payload) {

    /** The only schema version this build reads and writes. Any change to the wire format bumps it. */
    public static final int CURRENT_SCHEMA_VERSION = 2;

    public MessageEnvelope {
        Preconditions.notNull(messageId, "messageId");
        Preconditions.notNull(sagaId, "sagaId");
        Preconditions.notNull(stepId, "stepId");
        Preconditions.notNull(stepName, "stepName");
        Preconditions.notNull(correlationId, "correlationId");
        Preconditions.notNull(idempotencyKey, "idempotencyKey");
        Preconditions.notNull(type, "type");
        Preconditions.notNull(occurredAt, "occurredAt");
        Preconditions.notNull(payload, "payload");
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("schemaVersion must be positive");
        }
        if (type.kind() == MessageKind.EVENT && causationId == null) {
            throw new IllegalArgumentException("an event must name the message it answers (causationId)");
        }
        if (!type.payloadType().isInstance(payload)) {
            throw new IllegalArgumentException(
                    "payload " + payload.getClass().getSimpleName() + " does not match message type " + type);
        }
    }

    /**
     * Creates a new command at the current schema version with a fresh {@code messageId} and no causation.
     * Events are created with {@link #replyWith}.
     */
    public static MessageEnvelope create(
            UUID sagaId,
            UUID stepId,
            StepName stepName,
            UUID correlationId,
            IdempotencyKey idempotencyKey,
            Instant occurredAt,
            Payload payload) {
        return new MessageEnvelope(
                UUID.randomUUID(),
                sagaId,
                stepId,
                stepName,
                correlationId,
                null,
                idempotencyKey,
                MessageType.forPayload(payload),
                CURRENT_SCHEMA_VERSION,
                occurredAt,
                payload);
    }

    /**
     * A reply to this message: same Saga, step, correlation ID and idempotency key, a fresh
     * {@code messageId}, and this message's {@code messageId} as its {@code causationId}. Participants use it
     * so that every reply carries the routing facts of the exact command attempt it answers.
     */
    public MessageEnvelope replyWith(Instant replyOccurredAt, Payload replyPayload) {
        return new MessageEnvelope(
                UUID.randomUUID(),
                sagaId,
                stepId,
                stepName,
                correlationId,
                messageId,
                idempotencyKey,
                MessageType.forPayload(replyPayload),
                CURRENT_SCHEMA_VERSION,
                replyOccurredAt,
                replyPayload);
    }
}
