package com.example.adaptivesaga.contracts.codec;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Set;
import java.util.UUID;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Owns the JSON wire format of {@link MessageEnvelope}. Thread-safe.
 *
 * <p>Decoding is strict on purpose: unknown fields, missing fields, unknown types and unknown schema
 * versions are all rejected with {@link MalformedMessageException}. A message that this build cannot fully
 * understand must go to the dead-letter queue rather than be half-processed. Any wire change therefore
 * requires a new {@link MessageEnvelope#CURRENT_SCHEMA_VERSION}.
 */
public final class EnvelopeCodec {

    private static final String MESSAGE_ID = "messageId";
    private static final String SAGA_ID = "sagaId";
    private static final String STEP_ID = "stepId";
    private static final String STEP_NAME = "stepName";
    private static final String CORRELATION_ID = "correlationId";
    private static final String CAUSATION_ID = "causationId";
    private static final String IDEMPOTENCY_KEY = "idempotencyKey";
    private static final String TYPE = "type";
    private static final String SCHEMA_VERSION = "schemaVersion";
    private static final String OCCURRED_AT = "occurredAt";
    private static final String PAYLOAD = "payload";

    private static final Set<String> FIELDS = Set.of(
            MESSAGE_ID,
            SAGA_ID,
            STEP_ID,
            STEP_NAME,
            CORRELATION_ID,
            CAUSATION_ID,
            IDEMPOTENCY_KEY,
            TYPE,
            SCHEMA_VERSION,
            OCCURRED_AT,
            PAYLOAD);

    private final JsonMapper mapper = JsonMapper.builder()
            // Money must never pass through a double: keep JSON decimals as BigDecimal in the tree.
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES)
            .build();

    public byte[] encode(MessageEnvelope envelope) {
        ObjectNode node = mapper.createObjectNode();
        node.put(MESSAGE_ID, envelope.messageId().toString());
        node.put(SAGA_ID, envelope.sagaId().toString());
        node.put(STEP_ID, envelope.stepId().toString());
        node.put(STEP_NAME, envelope.stepName().name());
        node.put(CORRELATION_ID, envelope.correlationId().toString());
        if (envelope.causationId() == null) {
            node.putNull(CAUSATION_ID);
        } else {
            node.put(CAUSATION_ID, envelope.causationId().toString());
        }
        node.put(IDEMPOTENCY_KEY, envelope.idempotencyKey().value());
        node.put(TYPE, envelope.type().name());
        node.put(SCHEMA_VERSION, envelope.schemaVersion());
        node.put(OCCURRED_AT, envelope.occurredAt().toString());
        node.set(PAYLOAD, mapper.valueToTree(envelope.payload()));
        return mapper.writeValueAsBytes(node);
    }

    public MessageEnvelope decode(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new MalformedMessageException("empty message body");
        }
        JsonNode root;
        try {
            root = mapper.readTree(bytes);
        } catch (JacksonException e) {
            throw new MalformedMessageException("message body is not valid JSON", e);
        }
        if (root == null || !root.isObject()) {
            throw new MalformedMessageException("message body must be a JSON object");
        }

        // Version first: a newer schema may have a different shape, and must be reported as such.
        JsonNode version = root.get(SCHEMA_VERSION);
        if (version == null || !version.isInt()) {
            throw new MalformedMessageException("schemaVersion is missing or not an integer");
        }
        if (version.intValue() != MessageEnvelope.CURRENT_SCHEMA_VERSION) {
            throw new UnsupportedSchemaVersionException(version.intValue(), MessageEnvelope.CURRENT_SCHEMA_VERSION);
        }

        for (String name : root.propertyNames()) {
            if (!FIELDS.contains(name)) {
                throw new MalformedMessageException("unknown envelope field '" + name + "'");
            }
        }

        try {
            MessageType type = MessageType.valueOf(text(root, TYPE));
            JsonNode payloadNode = root.get(PAYLOAD);
            if (payloadNode == null || !payloadNode.isObject()) {
                throw new MalformedMessageException("payload is missing or not an object");
            }
            Payload payload = mapper.treeToValue(payloadNode, type.payloadType());
            return new MessageEnvelope(
                    UUID.fromString(text(root, MESSAGE_ID)),
                    UUID.fromString(text(root, SAGA_ID)),
                    UUID.fromString(text(root, STEP_ID)),
                    StepName.valueOf(text(root, STEP_NAME)),
                    UUID.fromString(text(root, CORRELATION_ID)),
                    nullableUuid(root, CAUSATION_ID),
                    new IdempotencyKey(text(root, IDEMPOTENCY_KEY)),
                    type,
                    version.intValue(),
                    Instant.parse(text(root, OCCURRED_AT)),
                    payload);
        } catch (JacksonException | IllegalArgumentException | NullPointerException | DateTimeParseException e) {
            throw new MalformedMessageException("invalid message: " + e.getMessage(), e);
        }
    }

    /** The field must be present; JSON {@code null} is allowed and means "none". */
    private static UUID nullableUuid(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null) {
            throw new MalformedMessageException(field + " is missing");
        }
        return node.isNull() ? null : UUID.fromString(text(root, field));
    }

    private static String text(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || !node.isString()) {
            throw new MalformedMessageException(field + " is missing or not a string");
        }
        return node.stringValue();
    }
}
