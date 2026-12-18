package com.example.adaptivesaga.orchestrator.compensation;

import com.example.adaptivesaga.orchestrator.domain.CompensationExecution;
import com.example.adaptivesaga.orchestrator.domain.CompensationStatus;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaDefinition;
import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.StepExecution;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Decides which steps are compensated and in what order (blueprint §8.4, ADR-0007 §5). Only steps the
 * orchestrator recorded as {@code SUCCEEDED} are compensated, one at a time, latest step first. A step
 * whose outcome is unknown or that failed is never compensated: it has no confirmed effect to undo.
 */
public final class CompensationPlanner {

    /** {@code SUCCEEDED} steps, latest first. */
    public List<StepExecution> stepsToCompensate(SagaInstance saga) {
        return saga.steps().stream()
                .filter(s -> s.status() == StepStatus.SUCCEEDED)
                .sorted(Comparator.comparingInt(StepExecution::order).reversed())
                .toList();
    }

    /** Whether every given step has a compensation in the Saga definition. */
    public boolean allCompensable(List<StepExecution> steps) {
        return steps.stream()
                .allMatch(s -> OrderSagaDefinition.step(s.name())
                        .compensationDefinition()
                        .isPresent());
    }

    /** The next compensation to start: not yet started, belonging to the latest step. */
    public Optional<CompensationExecution> next(SagaInstance saga) {
        return saga.compensations().stream()
                .filter(CompensationExecution::notStarted)
                .max(Comparator.comparingInt(c -> OrderSagaDefinition.order(c.stepName())));
    }

    /** Invariant 5: every compensation that was planned is confirmed. */
    public boolean allCompensated(SagaInstance saga) {
        return !saga.compensations().isEmpty()
                && saga.compensations().stream().allMatch(c -> c.status() == CompensationStatus.COMPENSATED);
    }
}
