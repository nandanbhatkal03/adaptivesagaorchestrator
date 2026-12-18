package com.example.adaptivesaga.contracts;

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
        IdempotencyKey idempotencyKey,
        MessageType type,
        int schemaVersion,
        Instant occurredAt,
        Payload payload) {

    /** The only schema version this build reads and writes. Any change to the wire format bumps it. */
    public static final int CURRENT_SCHEMA_VERSION = 1;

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
        if (!type.payloadType().isInstance(payload)) {
            throw new IllegalArgumentException(
                    "payload " + payload.getClass().getSimpleName() + " does not match message type " + type);
        }
    }

    /** Creates a new message at the current schema version with a fresh {@code messageId}. */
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
                idempotencyKey,
                MessageType.forPayload(payload),
                CURRENT_SCHEMA_VERSION,
                occurredAt,
                payload);
    }

    /**
     * A reply to this message: same Saga, step, correlation ID and idempotency key, with a fresh
     * {@code messageId}. Participants use it so that every reply carries the routing facts of its command.
     */
    public MessageEnvelope replyWith(Instant replyOccurredAt, Payload replyPayload) {
        return create(sagaId, stepId, stepName, correlationId, idempotencyKey, replyOccurredAt, replyPayload);
    }
}
