package io.github.metavacua.rule11.architecture.bad.cycle.b;

import io.github.metavacua.rule11.architecture.bad.cycle.a.CycleA;

/** The other half of a cycle between two packages. */
public record CycleB(CycleA other) { }
