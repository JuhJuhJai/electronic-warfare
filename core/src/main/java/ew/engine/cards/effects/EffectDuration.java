package ew.engine.cards.effects;

import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;

import java.util.List;

public class EffectDuration implements hasOriginal, isOriginal {
    /// The number of a ticks before a duration ends.
    final VariableGameNum tickNum;
    /// Condition that determines when the duration ticks.
    final List<Condition> ticksOn;
    /// Condition that must be true during the duration of the change - while false, the duration is also false, but doesn't end.
    /// E.g. "Until the end of the phase, while you control this card -> ..."
    final List<Condition> durationCondition;
    final int originalID;

    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append(tickNum.toString()).append(" ticks remaining, ticks on: ");
        for (int i = 0 ; i < ticksOn.size(); i++) {
            builder.append(ticksOn.get(i).toString());
            if (i < ticksOn.size() - 1) builder.append(" && ");
        }
        if (!durationCondition.isEmpty()) {
            builder.append(", ends early if ");
            for (int i = 0; i < durationCondition.size(); i++) {
                builder.append(durationCondition.get(i).toString());
                if (i < durationCondition.size() - 1) builder.append(" && ");
            }
        }
        return builder.toString();
    }

    public VariableGameNum getStrength() { return tickNum; }
    public List<Condition> getTicksOn() { return ticksOn; }
    public List<Condition> getDurationCondition() { return durationCondition; }
    public int getOriginalID() { return originalID; }

    protected EffectDuration(List<Condition> durationCondition, List<Condition> ticksOn, VariableGameNum tickNum) {
        this.ticksOn = ticksOn;
        this.tickNum = tickNum;
        this.durationCondition = durationCondition;
        this.originalID = CardDefinition.getNextOriginalEffectID();
    }

    public static EffectDuration INSTANT() {
        // Always ticks since the tick condition is always true. Also, at zero strength, duration ends anyways.
        return of(Condition.MET(), 0);
    }

    public static EffectDuration FOREVER() {
        // Never ticks, since the tick condition is always false
        return of(Condition.NOT_MET(), 1);
    }

    public static EffectDuration END_OF_TURN() {
        return of(Condition.of(ConditionType.EndOfTurn, TargetType.Gamestate, 1), 1);
    }

    public static EffectDuration END_RESOLUTION() {
        return of(Condition.of(ConditionType.EndOfResolution, TargetType.Gamestate, 1), 1);
    }

    public static EffectDuration PHASE_END() {
        return of(Condition.of(ConditionType.PhaseEnds, TargetType.Gamestate, 1), 1);
    }

    public static EffectDuration END_AFTERMATH() {
        return of(Condition.of(ConditionType.AftermathPhaseEnds, TargetType.Gamestate, 1), 1);
    }

    public static EffectDuration UNTIL_TARGET_LEAVES_FIELD() {
        return conditional(
            // The target must be on the field
            Condition.Exists(TargetType.ThisDurationTarget, TargetType.FieldZones),
            // Never ticks (tick num is 1 since it ends at 0 anyways)
            Condition.NOT_MET(), 1);
    }

    /// A duration ticks when it's ticksOn conditions are true based on the LastSimultaneous.
    public static EffectDuration of(Condition ticksOn, int tickNum) {
        return conditional(List.of(), List.of(ticksOn), VariableGameNum.Num(tickNum));
    }

    /// A duration ticks when it's ticksOn conditions are true based on the LastSimultaneous.
    public static EffectDuration of(Condition ticksOn, VariableGameNum tickNum) {
        return conditional(List.of(), List.of(ticksOn), tickNum);
    }

    /// A duration ticks when it's ticksOn conditions are true based on the LastSimultaneous.
    public static EffectDuration of(List<Condition> ticksOn, int tickNum) {
        return conditional(List.of(), ticksOn, tickNum);
    }

    /// A duration ticks when it's ticksOn conditions are true based on the LastSimultaneous.
    public static EffectDuration of(List<Condition> ticksOn, VariableGameNum tickNum) {
        return conditional(List.of(), ticksOn, tickNum);
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(List<Condition> durationCondition, List<Condition> ticksOn, int tickNum) {
        return conditional(durationCondition, ticksOn, VariableGameNum.Num(tickNum));
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(List<Condition> durationCondition, List<Condition> ticksOn, VariableGameNum tickNum) {
        return new EffectDuration(durationCondition, ticksOn, tickNum);
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(List<Condition> durationCondition, Condition ticksOn, int tickNum) {
        return conditional(durationCondition, List.of(ticksOn), VariableGameNum.Num(tickNum));
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(List<Condition> durationCondition, Condition ticksOn, VariableGameNum tickNum) {
        return conditional(durationCondition, List.of(ticksOn), tickNum);
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(Condition durationCondition, List<Condition> ticksOn, int tickNum) {
        return conditional(List.of(durationCondition), ticksOn, VariableGameNum.Num(tickNum));
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(Condition durationCondition, List<Condition> ticksOn, VariableGameNum tickNum) {
        return new EffectDuration(List.of(durationCondition), ticksOn, tickNum);
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(Condition durationCondition, Condition ticksOn, int tickNum) {
        return conditional(List.of(durationCondition), List.of(ticksOn), VariableGameNum.Num(tickNum));
    }

    /// If the condition on a duration are ever not true, then the duration immediately ends.
    public static EffectDuration conditional(Condition durationCondition, Condition ticksOn, VariableGameNum tickNum) {
        return conditional(List.of(durationCondition), List.of(ticksOn), tickNum);
    }
}
