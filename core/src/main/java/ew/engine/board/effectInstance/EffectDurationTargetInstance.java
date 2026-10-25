package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.resolver.EffectChangeTarget;

import java.util.List;

public final class EffectDurationTargetInstance implements EffectChangeTarget {
    List<Integer> unwindInformation;
    EffectDurationInstance duration;
    LivingObject target;

    public List<Integer> info() { return unwindInformation; }
    public EffectDurationInstance duration() { return duration; }
    public LivingObject target() { return target; }
    public EffectChangeInstance effect() { return duration.effectChangeFrom; }
    /// Returns the same thing as target(), but wraps it in a list. Should not be used for something known to be a duration.
    public List<LivingObject> targets() { return List.of(target); }
    public EffectChangeTarget getSelf() { return this; }

    public EffectDurationTargetInstance(EffectDurationInstance duration, LivingObject target, List<Integer> unwindInformation) {
        this.duration = duration;
        this.target = target;
        this.unwindInformation = unwindInformation;
    }
}
