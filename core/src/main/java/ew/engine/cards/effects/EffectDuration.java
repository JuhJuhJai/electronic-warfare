package ew.engine.cards.effects;

import ew.engine.resolver.VariableGameNum;

import java.util.List;

public class EffectDuration {
    final VariableGameNum tickNum;
    final ConditionType type;
    final List<Condition> durationCondition;

    public VariableGameNum getStrength() { return tickNum; }
    public ConditionType getTicksOn() { return type; }
    public List<Condition> getDurationCondition() { return durationCondition; }

    public static EffectDuration INSTANT() {
        return new EffectDuration(List.of(), ConditionType.NONE, new VariableGameNum(0));
    }

    public EffectDuration(ConditionType ticksOn, int tickNum) {
        this.type = ticksOn;
        this.tickNum = new VariableGameNum(tickNum);
        this.durationCondition = List.of();
    }

    public EffectDuration(ConditionType ticksOn, VariableGameNum tickNum) {
        this.type = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = List.of();
    }

    public EffectDuration(List<Condition> durationCondition, ConditionType ticksOn, int tickNum) {
        this.type = ticksOn;
        this.tickNum = new VariableGameNum(tickNum);
        this.durationCondition = durationCondition;
    }

    public EffectDuration(List<Condition> durationCondition, ConditionType ticksOn, VariableGameNum tickNum) {
        this.type = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = durationCondition;
    }
}
