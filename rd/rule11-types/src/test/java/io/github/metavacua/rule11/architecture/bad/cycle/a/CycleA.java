package io.github.metavacua.rule11.architecture.bad.cycle.a;

import io.github.metavacua.rule11.architecture.bad.cycle.b.CycleB;

/** One half of a cycle between two packages. */
public record CycleA(CycleB other) { }
