package com.example.adaptivesaga.contracts;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.contracts.enums.Participant;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Keeps the broker topology file and the names used in code in step. */
class TopologyDefinitionsTest {

    private static final Path DEFINITIONS = Path.of("..", "infrastructure", "rabbitmq", "definitions.json");

    private static JsonNode root;

    @BeforeAll
    static void load() throws Exception {
        assertThat(DEFINITIONS)
                .as("run from the common-contracts module directory")
                .exists();
        root = JsonMapper.builder().build().readTree(Files.readAllBytes(DEFINITIONS));
    }

    @Test
    void declaresTheThreeExchangesAsDurable() {
        assertThat(find("exchanges", MessagingTopology.COMMANDS_EXCHANGE))
                .hasValueSatisfying(e -> assertThat(e.get("type").stringValue()).isEqualTo("direct"));
        assertThat(find("exchanges", MessagingTopology.EVENTS_EXCHANGE))
                .hasValueSatisfying(e -> assertThat(e.get("type").stringValue()).isEqualTo("topic"));
        assertThat(find("exchanges", MessagingTopology.DEAD_LETTER_EXCHANGE)).isPresent();
        for (JsonNode exchange : root.get("exchanges")) {
            assertThat(exchange.get("durable").booleanValue()).isTrue();
        }
    }

    @ParameterizedTest
    @EnumSource(Participant.class)
    void everyParticipantHasACommandQueueBoundWithItsRoutingKey(Participant participant) {
        assertWorkQueue(participant.commandQueue());
        assertThat(hasBinding(
                        MessagingTopology.COMMANDS_EXCHANGE,
                        participant.commandQueue(),
                        participant.commandRoutingKey()))
                .isTrue();
    }

    @Test
    void orchestratorReplyQueueReceivesEveryParticipantReply() {
        assertWorkQueue(MessagingTopology.ORCHESTRATOR_REPLY_QUEUE);
        assertThat(hasBinding(
                        MessagingTopology.EVENTS_EXCHANGE,
                        MessagingTopology.ORCHESTRATOR_REPLY_QUEUE,
                        MessagingTopology.ORCHESTRATOR_REPLY_BINDING))
                .isTrue();
        for (Participant participant : Participant.values()) {
            assertThat(participant.replyRoutingKey()).matches("reply\\.[a-z]+");
        }
    }

    @Test
    void noUsersOrSecretsAreCommitted() {
        assertThat(root.has("users")).isFalse();
        assertThat(root.has("permissions")).isFalse();
    }

    private void assertWorkQueue(String name) {
        String dlq = MessagingTopology.deadLetterQueueFor(name);
        JsonNode queue = find("queues", name).orElseThrow(() -> new AssertionError("missing queue " + name));
        JsonNode args = queue.get("arguments");

        assertThat(queue.get("durable").booleanValue()).isTrue();
        assertThat(args.get("x-queue-type").stringValue()).isEqualTo("quorum");
        assertThat(args.get("x-dead-letter-exchange").stringValue()).isEqualTo(MessagingTopology.DEAD_LETTER_EXCHANGE);
        assertThat(args.get("x-dead-letter-routing-key").stringValue()).isEqualTo(dlq);
        assertThat(args.get("x-delivery-limit").intValue()).isPositive();
        assertThat(find("queues", dlq)).as("DLQ for " + name).isPresent();
        assertThat(hasBinding(MessagingTopology.DEAD_LETTER_EXCHANGE, dlq, dlq)).isTrue();
    }

    private static Optional<JsonNode> find(String section, String name) {
        List<JsonNode> matches = new ArrayList<>();
        for (JsonNode node : root.get(section)) {
            if (name.equals(node.get("name").stringValue())) {
                matches.add(node);
            }
        }
        assertThat(matches).as(section + " named " + name).hasSizeLessThanOrEqualTo(1);
        return matches.stream().findFirst();
    }

    private static boolean hasBinding(String source, String destination, String routingKey) {
        for (JsonNode binding : root.get("bindings")) {
            if (source.equals(binding.get("source").stringValue())
                    && destination.equals(binding.get("destination").stringValue())
                    && routingKey.equals(binding.get("routing_key").stringValue())) {
                return true;
            }
        }
        return false;
    }
}
