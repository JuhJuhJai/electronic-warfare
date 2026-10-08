package ew.engine.cards.effects;

import ew.engine.resolver.VariableGameNum;

import java.util.List;

public class EffectDuration {
    /// The number of a ticks before a duration ends.
    final VariableGameNum tickNum;
    /// Condition that determines when the duration ticks.
    final List<Condition> ticksOn;
    /// Condition that must be true during the duration of the effect - while false, the duration is also false, but doesn't end.
    /// E.g. "Until the end of the phase, while you control this card -> ..."
    final List<Condition> durationCondition;

    public VariableGameNum getStrength() { return tickNum; }
    public List<Condition> getTicksOn() { return ticksOn; }
    public List<Condition> getDurationCondition() { return durationCondition; }

    public static EffectDuration INSTANT() {
        // Always ticks, tick condition is always true. Also, at zero strength, duration ends anyways.
        return new EffectDuration(List.of(), Condition.of(ConditionType.TRUE, TargetType.Self, 0), VariableGameNum.ZERO());
    }

    public static EffectDuration FOREVER() {
        // Never ticks, tick condition is always false
        return new EffectDuration(List.of(), Condition.of(ConditionType.FALSE, TargetType.Self, 0), VariableGameNum.ONE());
    }

    public static EffectDuration EFFECT_END() {
        return new EffectDuration(List.of(), Condition.of(ConditionType.EffectEnds, TargetType.Gamestate, 1), VariableGameNum.ONE());
    }

    public static EffectDuration PHASE_END() {
        return new EffectDuration(List.of(), Condition.of(ConditionType.PhaseEnds, TargetType.Gamestate, 1), VariableGameNum.ONE());
    }

    public EffectDuration(Condition ticksOn, int tickNum) {
        this.ticksOn = List.of(ticksOn);
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = List.of();
    }

    public EffectDuration(Condition ticksOn, VariableGameNum tickNum) {
        this.ticksOn = List.of(ticksOn);
        this.tickNum = tickNum;
        this.durationCondition = List.of();
    }

    public EffectDuration(List<Condition> durationCondition, Condition ticksOn, int tickNum) {
        this.ticksOn = List.of(ticksOn);
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = durationCondition;
    }

    public EffectDuration(List<Condition> durationCondition, Condition ticksOn, VariableGameNum tickNum) {
        this.ticksOn = List.of(ticksOn);
        this.tickNum = tickNum;
        this.durationCondition = durationCondition;
    }

    public EffectDuration(List<Condition> ticksOn, int tickNum) {
        this.ticksOn = ticksOn;
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = List.of();
    }

    public EffectDuration(List<Condition> ticksOn, VariableGameNum tickNum) {
        this.ticksOn = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = List.of();
    }

    public EffectDuration(List<Condition> durationCondition, List<Condition> ticksOn, int tickNum) {
        this.ticksOn = ticksOn;
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = durationCondition;
    }

    public EffectDuration(List<Condition> durationCondition, List<Condition> ticksOn, VariableGameNum tickNum) {
        this.ticksOn = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = durationCondition;
    }

}
