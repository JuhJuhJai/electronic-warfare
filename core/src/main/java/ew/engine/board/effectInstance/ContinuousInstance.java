package ew.engine.board.effectInstance;

import ew.engine.resolver.info.ChangeInfo;

/// This class is for continuous AND used for effects that have duration.
public class ContinuousInstance {
    final ImmutableEffectChangeInstance effect;
    final ChangeInfo.ContinuousInfo info;

    public ImmutableEffectChangeInstance effect() { return effect; }
    public ChangeInfo.ContinuousInfo info() { return info; }

    /// @param info The information needed to apply the continuous. Includes what the continuous targets.
    public ContinuousInstance(EffectChangeInstance effect, ChangeInfo.ContinuousInfo info) {
        this.effect = new ImmutableEffectChangeInstance(effect);
        this.info = info;
    }
}
