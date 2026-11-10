package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;

import java.util.List;

/// This class is for continuous AND used for effects that have duration.
public class ContinuousInstance {
    final ImmutableEffectChangeInstance effect;
    final List<LivingObject> target;
    final List<Integer> unwindInformation;

    public ImmutableEffectChangeInstance effect() { return effect; }
    public List<LivingObject> target() { return target; }
    public List<Integer> info() { return unwindInformation; }

    /// @param target the given targets for the continuous. If null, then the continuous affects every possible target for the effectChangeInstance.
    /// @param info the information needed to apply the continuous
    public ContinuousInstance(EffectChangeInstance effect, List<LivingObject> target, List<Integer> info) {
        this.effect = new ImmutableEffectChangeInstance(effect);
        this.target = target;
        this.unwindInformation = info;
    }
}
