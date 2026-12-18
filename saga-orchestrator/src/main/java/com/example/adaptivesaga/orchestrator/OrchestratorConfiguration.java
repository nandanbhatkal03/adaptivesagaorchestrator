package com.example.adaptivesaga.orchestrator;

import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.orchestrator.application.JitterSource;
import com.example.adaptivesaga.orchestrator.application.OrderSagaEngine;
import com.example.adaptivesaga.orchestrator.application.SagaService;
import com.example.adaptivesaga.orchestrator.application.SeededJitterSource;
import com.example.adaptivesaga.orchestrator.compensation.CompensationPlanner;
import com.example.adaptivesaga.orchestrator.messaging.ConfirmingPublisher;
import com.example.adaptivesaga.orchestrator.outbox.OutboxRelay;
import com.example.adaptivesaga.orchestrator.recoverypolicy.FixedRecoveryPolicy;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RecoveryPolicy;
import com.example.adaptivesaga.orchestrator.scheduler.SagaWakeupScheduler;
import com.example.adaptivesaga.orchestrator.state.SagaStateMachine;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;
import org.springframework.transaction.support.TransactionTemplate;

/** Wires the pure core (engine, state machine, policy) and the pollers from {@link SagaProperties}. */
@Configuration
@EnableScheduling
@EnableConfigurationProperties(SagaProperties.class)
class OrchestratorConfiguration implements SchedulingConfigurer {

    private final SagaProperties properties;
    private OutboxRelay relay;
    private SagaWakeupScheduler wakeups;

    OrchestratorConfiguration(SagaProperties properties) {
        this.properties = properties;
    }

    /** UTC, truncated to microseconds to match PostgreSQL {@code timestamptz}. */
    @Bean
    Clock clock() {
        return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
    }

    @Bean
    EnvelopeCodec envelopeCodec() {
        return new EnvelopeCodec();
    }

    @Bean
    JitterSource jitterSource() {
        return new SeededJitterSource(properties.recovery().jitterSeed());
    }

    /**
     * Selects the policy by {@code saga.recovery.mode}. Settings that belong to later milestones stop
     * startup instead of being silently ignored, so a run can never claim to be P1/P2 when it is not.
     */
    @Bean
    RecoveryPolicy recoveryPolicy() {
        if (properties.recovery().verifyOutcome().enabled()) {
            throw new IllegalStateException("saga.recovery.verify-outcome.enabled=true needs M6 (not built yet)");
        }
        if (properties.restartRecovery().mode() != SagaProperties.RestartRecovery.Mode.OUTBOX_ONLY) {
            throw new IllegalStateException("saga.restart-recovery.mode=FULL needs M7 (not built yet)");
        }
        return switch (properties.recovery().mode()) {
            case FIXED -> new FixedRecoveryPolicy(properties.recovery().retrySettings());
            case FAILURE_AWARE ->
                throw new IllegalStateException("saga.recovery.mode=FAILURE_AWARE needs M5 (not built yet)");
        };
    }

    @Bean
    OrderSagaEngine orderSagaEngine(RecoveryPolicy policy) {
        return new OrderSagaEngine(
                new SagaStateMachine(), policy, new CompensationPlanner(), properties.stepTimeout(), UUID::randomUUID);
    }

    @Bean
    OutboxRelay outboxRelay(
            JdbcClient jdbc, TransactionTemplate tx, ConfirmingPublisher publisher, SagaService sagas, Clock clock) {
        relay = new OutboxRelay(
                jdbc,
                tx,
                publisher,
                sagas,
                clock,
                properties.outbox().batchSize(),
                properties.outbox().confirmTimeout());
        return relay;
    }

    @Bean
    SagaWakeupScheduler sagaWakeupScheduler(SagaService sagas) {
        wakeups = new SagaWakeupScheduler(sagas, properties.scheduler().batchSize());
        return wakeups;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(() -> relay.relayOnce(), properties.outbox().pollInterval());
        registrar.addFixedDelayTask(
                () -> wakeups.runOnce(), properties.scheduler().pollInterval());
    }
}
