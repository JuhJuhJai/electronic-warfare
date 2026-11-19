package ew.engine.board.effectInstance;

import ew.engine.resolver.info.ChangeInfo;

/// Record for continuous AND for effects that have duration.
public record ContinuousInstance(ImmutableEffectChangeObject effect, ChangeInfo.ContinuousInfo info) {
    public boolean equals(Object other) {
        return (other instanceof ContinuousInstance(
            ImmutableEffectChangeObject effect1, ChangeInfo.ContinuousInfo info1
        ))
            && this.effect.equals(effect1)
            && this.info.equals(info1);
    }
}
