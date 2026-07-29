package ew.engine.cards.effects;

import java.util.ArrayList;
import java.util.List;

/**
 * A ConstantContinuous effect (e.g. one that changes what other cards do) doesn't have a cost to activate
 * (Past the cost of placing the card, or revealing the card, I guess.)
 * Remember, when you make an effect of this type, add it to the list of EffectChanges, change the Match
 * resolution, and change the VariableGameNum resolution.
 */
public final class ContinuousEffect extends Effect {

    /** Use for constant continuous effects. */
    public ContinuousEffect(String effectText, ArrayList<Condition> conditions, ArrayList<EffectChange> effect) {
        super(effectText, EffectType.ConstantContinuous, conditions,null, effect);
    }

    /** Continuous production abbreviation. */
    public ContinuousEffect(int production) {
        super("Production: " + production,
            EffectType.ConstantContinuous,
            new ArrayList<Condition>(List.of(
                new Condition(ConditionType.MinThings, new ArrayList<TargetType>(List.of(TargetType.Self, TargetType.FieldZones)), 1)
            )),
            null,
            new ArrayList<EffectChange>(List.of(
                new EffectChange(EffectChangeType.Production, new ArrayList<TargetType>(List.of(TargetType.ControllingCommander)), production)
            )));
    }
}
