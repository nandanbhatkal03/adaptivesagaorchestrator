package com.example.adaptivesaga.orchestrator.application;

import java.util.SplittableRandom;

/** A {@link JitterSource} that yields the same sequence for the same seed. */
public final class SeededJitterSource implements JitterSource {

    private final SplittableRandom random;

    public SeededJitterSource(long seed) {
        this.random = new SplittableRandom(seed);
    }

    @Override
    public synchronized double next() {
        return random.nextDouble();
    }
}
