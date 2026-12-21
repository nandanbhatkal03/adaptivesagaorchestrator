package com.example.adaptivesaga.contracts.codec;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.SampleMessages;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageType;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

class EnvelopeCodecTest {

    private final EnvelopeCodec codec = new EnvelopeCodec();

    @ParameterizedTest
    @EnumSource(MessageType.class)
    void everyMessageTypeSurvivesARoundTrip(MessageType type) {
        MessageEnvelope original = SampleMessages.envelopeFor(type);

        MessageEnvelope decoded = codec.decode(codec.encode(original));

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void keepsLargeAmountsExactInsteadOfPassingThroughADouble() {
        String json = sampleJson(MessageType.REFUND_PAYMENT).replace("59.90", "12345678901234567.89");

        MessageEnvelope decoded = codec.decode(bytes(json));

        assertThat(((RefundPaymentCommand) decoded.payload()).amount().amount())
                .isEqualByComparingTo("12345678901234567.89");
    }

    @Test
    void decodesTheDocumentedWireFormat() throws IOException {
        MessageEnvelope decoded = codec.decode(resource("golden/create-order-v2.json"));

        assertThat(decoded.type()).isEqualTo(MessageType.CREATE_ORDER);
        assertThat(decoded.schemaVersion()).isEqualTo(2);
        assertThat(decoded.causationId()).isNull();
        assertThat(decoded.idempotencyKey().value())
                .isEqualTo("11111111-1111-4111-8111-111111111111:CREATE_ORDER:EXECUTE");
        assertThat(decoded.payload())
                .isEqualTo(new CreateOrderCommand(
                        SampleMessages.ORDER_ID,
                        "customer-7",
                        List.of(new OrderLine("SKU-1", 2)),
                        new Money(new BigDecimal("19.98"), "EUR")));
    }

    @Test
    void rejectsTheV1WireFormatAsUnsupported() throws IOException {
        assertThatThrownBy(() -> codec.decode(resource("golden/create-order-v1.json")))
                .isInstanceOf(UnsupportedSchemaVersionException.class);
    }

    @Test
    void anEventCarriesItsCausationAndACommandAnExplicitNull() {
        MessageEnvelope event = SampleMessages.envelopeFor(MessageType.ORDER_CREATED);
        MessageEnvelope command = SampleMessages.envelopeFor(MessageType.CREATE_ORDER);

        assertThat(new String(codec.encode(command), StandardCharsets.UTF_8)).contains("\"causationId\":null");
        assertThat(codec.decode(codec.encode(event)).causationId()).isEqualTo(SampleMessages.CAUSATION_ID);
        String withoutCausation = new String(codec.encode(event), StandardCharsets.UTF_8)
                .replace("\"causationId\":\"" + SampleMessages.CAUSATION_ID + "\"", "\"causationId\":null");
        assertThatThrownBy(() -> codec.decode(bytes(withoutCausation))).isInstanceOf(MalformedMessageException.class);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 3, 99})
    void rejectsUnknownSchemaVersionWithATypedException(int version) {
        String json = sampleJson().replace("\"schemaVersion\":2", "\"schemaVersion\":" + version);

        assertThatThrownBy(() -> codec.decode(bytes(json)))
                .isInstanceOf(UnsupportedSchemaVersionException.class)
                .satisfies(e -> assertThat(((UnsupportedSchemaVersionException) e).schemaVersion())
                        .isEqualTo(version));
    }

    @Test
    void reportsANewerSchemaVersionEvenIfItsShapeDiffers() {
        String json = "{\"schemaVersion\":3,\"somethingNew\":true}";

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(UnsupportedSchemaVersionException.class);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "not json",
                "[1,2,3]",
                "{\"schemaVersion\":\"1\"}",
                "{}",
            })
    void rejectsBodiesThatAreNotEnvelopes(String body) {
        assertThatThrownBy(() -> codec.decode(bytes(body))).isInstanceOf(MalformedMessageException.class);
    }

    @Test
    void rejectsAnUnknownMessageType() {
        String json = sampleJson().replace("\"type\":\"ORDER_CREATED\"", "\"type\":\"ORDER_TELEPORTED\"");

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(MalformedMessageException.class);
    }

    @Test
    void rejectsAnUnknownEnvelopeField() {
        String json = sampleJson().replaceFirst("\\{", "{\"extra\":1,");

        assertThatThrownBy(() -> codec.decode(bytes(json)))
                .isInstanceOf(MalformedMessageException.class)
                .hasMessageContaining("extra");
    }

    @Test
    void rejectsAnUnknownPayloadField() {
        String json = sampleJson().replace("\"payload\":{", "\"payload\":{\"extra\":1,");

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(MalformedMessageException.class);
    }

    @Test
    void rejectsAMissingEnvelopeField() {
        String json = sampleJson().replaceFirst("\"correlationId\":\"[^\"]+\",", "");

        assertThatThrownBy(() -> codec.decode(bytes(json)))
                .isInstanceOf(MalformedMessageException.class)
                .hasMessageContaining("correlationId");
    }

    @Test
    void rejectsAPayloadThatViolatesItsOwnRules() {
        String json = sampleJson().replace("\"orderId\":\"" + SampleMessages.ORDER_ID + "\"", "\"orderId\":null");

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(MalformedMessageException.class);
    }

    @Test
    void rejectsAnInvalidUuid() {
        String json = sampleJson().replace(SampleMessages.SAGA_ID.toString(), "not-a-uuid");

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(MalformedMessageException.class);
    }

    @Test
    void rejectsAPayloadOfTheWrongTypeForTheDeclaredMessageType() {
        // An INVENTORY_RESERVED payload needs reservationId; declaring it as ORDER_CANCELLED must fail too.
        String json = new String(
                        codec.encode(SampleMessages.envelopeFor(MessageType.INVENTORY_RESERVED)),
                        StandardCharsets.UTF_8)
                .replace("\"type\":\"INVENTORY_RESERVED\"", "\"type\":\"ORDER_CANCELLED\"");

        assertThatThrownBy(() -> codec.decode(bytes(json))).isInstanceOf(MalformedMessageException.class);
    }

    private String sampleJson() {
        return sampleJson(MessageType.ORDER_CREATED);
    }

    private String sampleJson(MessageType type) {
        return new String(codec.encode(SampleMessages.envelopeFor(type)), StandardCharsets.UTF_8);
    }

    private static byte[] bytes(String s) {
        return s.getBytes(StandardCharsets.UTF_8);
    }

    private static byte[] resource(String path) throws IOException {
        try (InputStream in = EnvelopeCodecTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(in).as(path).isNotNull();
            return in.readAllBytes();
        }
    }
}
