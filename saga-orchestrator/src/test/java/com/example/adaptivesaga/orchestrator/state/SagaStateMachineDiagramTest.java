package com.example.adaptivesaga.orchestrator.state;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The code's transition tables and docs/architecture/state-machine.mmd must describe the same edges. */
class SagaStateMachineDiagramTest {

    private static final Pattern EDGE = Pattern.compile("^\\s*([A-Z_]+)\\s*-->\\s*([A-Z_]+)\\b");

    @Test
    void sagaLevelTableMatchesTheDiagram() throws IOException {
        Set<String> expected = edges(section("Saga level"));
        Set<String> actual = flatten(SagaStateMachine.sagaTransitions());
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void stepLevelTableMatchesTheDiagram() throws IOException {
        Set<String> expected = edges(section("Step level"));
        Set<String> actual = flatten(SagaStateMachine.stepTransitions());
        assertThat(actual).isEqualTo(expected);
    }

    @Test
    void terminalSagaStatesHaveNoAutomaticExit() {
        for (SagaStatus s : SagaStatus.values()) {
            if (s.isTerminal() && s != SagaStatus.MANUAL_INTERVENTION_REQUIRED) {
                assertThat(SagaStateMachine.sagaTransitions().get(s))
                        .as(s.name())
                        .isEmpty();
            }
        }
        for (StepStatus s : List.of(StepStatus.FAILED, StepStatus.COMPENSATED, StepStatus.COMPENSATION_FAILED)) {
            assertThat(SagaStateMachine.stepTransitions().get(s)).as(s.name()).isEmpty();
        }
    }

    private static List<String> section(String name) throws IOException {
        List<String> lines = Files.readAllLines(Path.of("../docs/architecture/state-machine.mmd"));
        int start = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains("state \"" + name + "\"")) {
                start = i;
                break;
            }
        }
        assertThat(start).as("section " + name).isNotNegative();
        int end = start + 1;
        while (end < lines.size() && !lines.get(end).trim().equals("}")) {
            end++;
        }
        return lines.subList(start + 1, end);
    }

    private static Set<String> edges(List<String> lines) {
        Set<String> edges = new HashSet<>();
        for (String line : lines) {
            Matcher m = EDGE.matcher(line);
            if (m.find()) {
                edges.add(m.group(1) + "->" + m.group(2));
            }
        }
        return edges;
    }

    private static <E extends Enum<E>> Set<String> flatten(Map<E, Set<E>> table) {
        Set<String> edges = new HashSet<>();
        table.forEach((from, tos) -> tos.forEach(to -> edges.add(from.name() + "->" + to.name())));
        return edges;
    }
}
