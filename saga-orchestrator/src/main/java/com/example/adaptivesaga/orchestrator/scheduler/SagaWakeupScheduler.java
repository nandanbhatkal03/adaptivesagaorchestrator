package com.example.adaptivesaga.orchestrator.scheduler;

import com.example.adaptivesaga.orchestrator.application.SagaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Dispatches due retries and expired step timeouts ({@code next_wakeup_at}, ADR-0007 §3). */
public class SagaWakeupScheduler {

    private static final Logger log = LoggerFactory.getLogger(SagaWakeupScheduler.class);

    private final SagaService sagas;
    private final int batchSize;

    public SagaWakeupScheduler(SagaService sagas, int batchSize) {
        this.sagas = sagas;
        this.batchSize = batchSize;
    }

    /** One pass. Exceptions are logged, never propagated, so the schedule keeps running. */
    public void runOnce() {
        try {
            int processed = sagas.wakeUpDueSagas(batchSize);
            if (processed > 0) {
                log.debug("woke up {} saga(s)", processed);
            }
        } catch (RuntimeException e) {
            log.warn("saga wake-up pass failed: {}", e.getMessage(), e);
        }
    }
}
