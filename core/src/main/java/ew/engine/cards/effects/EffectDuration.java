package ew.engine.cards.effects;

import ew.engine.resolver.VariableGameNum;

import java.util.List;

public class EffectDuration {
    final VariableGameNum tickNum;
    final ConditionType type;
    // Condition that must be true during the duration of the effect - if ever false, the duration ends.
    final List<Condition> durationCondition;

    public VariableGameNum getStrength() { return tickNum; }
    public ConditionType getTicksOn() { return type; }
    public List<Condition> getDurationCondition() { return durationCondition; }

    public static EffectDuration INSTANT() {
        return new EffectDuration(List.of(), ConditionType.NONE, VariableGameNum.Num(0));
    }

    public static EffectDuration EFFECT_END() {
        return new EffectDuration(List.of(), ConditionType.EffectEnds, VariableGameNum.Num(1));
    }

    public EffectDuration(ConditionType ticksOn, int tickNum) {
        this.type = ticksOn;
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = List.of();
    }

    public EffectDuration(ConditionType ticksOn, VariableGameNum tickNum) {
        this.type = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = List.of();
    }

    public EffectDuration(List<Condition> durationCondition, ConditionType ticksOn, int tickNum) {
        this.type = ticksOn;
        this.tickNum = VariableGameNum.Num(tickNum);
        this.durationCondition = durationCondition;
    }

    public EffectDuration(List<Condition> durationCondition, ConditionType ticksOn, VariableGameNum tickNum) {
        this.type = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = durationCondition;
    }
}
