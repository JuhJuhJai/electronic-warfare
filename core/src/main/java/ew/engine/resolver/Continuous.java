package ew.engine.resolver;

import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.LivingObject;

import java.util.List;

public class Continuous implements EffectChangeTarget {
    private final EffectChangeInstance effect;
    private final List<LivingObject> targets;
    final List<Integer> info;

    public EffectChangeInstance effect() { return effect; }
    public List<LivingObject> targets() { return targets; }
    public List<Integer> info() { return info; }
    public EffectChangeTarget getSelf() { return this; }

    public Continuous(EffectChangeInstance effect, List<LivingObject> targets, List<Integer> info) {
        this.effect = effect;
        this.targets = targets;
        this.info = info;
    }
}
