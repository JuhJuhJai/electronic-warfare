package ew.engine.board.effectInstance;

import ew.engine.cards.effects.ConditionType;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;

import java.util.List;

public interface ImmutableEffectChangeObject extends ImmutableEffectStipulationObject {
    EffectChange original();
    EffectChangeType getTypeInstance();
    EffectDurationInstance getDurationInstance();
    /// Returns a new EffectChangeInstance with the same ID's that has the {@code newType} as it's TypeInstance.
    default ImmutableEffectChangeObject mapTo(EffectChangeType newType) {
        EffectChangeInstance set = new EffectChangeInstance(this.getEffectChangeFrom());
        set.setTypeInstance(newType);
        return new ImmutableEffectChangeInstance(set);
    }

    static String toString(ImmutableEffectChangeObject from) {
        StringBuilder builder = new StringBuilder();
        if (from.isNegated()) builder.append("[NEGATED] ");
        builder.append(from.getTypeInstance().toString()).append(" ").append(from.getStrengthInstance().toString()); // Always append type and strength

        List<String> conditions = from.getInstanceConditions().stream().map(Object::toString).toList();
        if (!conditions.isEmpty()) { // It has conditions
            builder.append("(Conditions: ");
            for (int i = 0; i < conditions.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(", ");
            }
            builder.append(")");
        }

        List<String> targets = from.getTargetInstance().stream().map(Object::toString).toList();
        if (!targets.isEmpty()) { // It has targets
            builder.append(" on ");
            for (int i = 0; i < targets.size(); i++) {
                builder.append(targets.get(i));
                if (i < targets.size() - 1) builder.append(" && ");
            }
        } // If it doesn't
        else builder.append(" on the GameState");

        // If it has a duration
        if (from.getDurationInstance().getTicksOnInstance().getFirst().getTypeInstance() != ConditionType.ALWAYS_MET) {
            builder.append(" for ").append(from.getDurationInstance());
        }
        return builder.toString();
    }
}
