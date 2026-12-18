package com.example.adaptivesaga.inventory;

import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.inventory.outbox.OutboxRelay;
import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

/** Shared participant wiring: clock, codec and the outbox relay schedule. */
@Configuration
@EnableScheduling
class ParticipantConfiguration implements SchedulingConfigurer {

    private final OutboxRelay relay;
    private final Duration pollInterval;

    ParticipantConfiguration(OutboxRelay relay, @Value("${outbox.poll-interval:100ms}") Duration pollInterval) {
        this.relay = relay;
        this.pollInterval = pollInterval;
    }

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        registrar.addFixedDelayTask(relay::relayOnce, pollInterval);
    }

    @Configuration
    static class Beans {

        /** UTC, truncated to microseconds to match PostgreSQL {@code timestamptz}. */
        @Bean
        Clock clock() {
            return Clock.tick(Clock.systemUTC(), Duration.ofNanos(1_000));
        }

        @Bean
        EnvelopeCodec envelopeCodec() {
            return new EnvelopeCodec();
        }
    }
}
