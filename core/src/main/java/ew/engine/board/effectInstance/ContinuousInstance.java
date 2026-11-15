package ew.engine.board.effectInstance;

import ew.engine.resolver.info.ChangeInfo;

/// Record for continuous AND for effects that have duration.
public record ContinuousInstance(ImmutableEffectChangeObject effect, ChangeInfo.ContinuousInfo info) { }
