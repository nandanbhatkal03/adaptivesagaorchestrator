package com.example.adaptivesaga.orchestrator.application;

/** Source of jitter samples in [0, 1); seeded so that experiment runs are reproducible (build prompt §4.3). */
public interface JitterSource {

    double next();
}
