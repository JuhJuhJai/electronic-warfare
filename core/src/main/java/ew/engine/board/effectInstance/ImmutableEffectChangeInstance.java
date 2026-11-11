package ew.engine.board.effectInstance;

import ew.engine.board.*;
import ew.engine.cards.effects.*;
import ew.engine.resolver.VariableGameNum;

import java.util.ArrayList;
import java.util.List;

/**
 * Constructed with an EffectChangeInstance, performs a deep copy, minus the EffectFrom.
 * Has all getter functions from EffectChangeInstance
 */
public class ImmutableEffectChangeInstance extends EffectChange implements ImmutableEffectStipulationObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.EffectChange);
    public List<AffectingType> affects() { return affecting; }

    final EffectChangeType typeInstance;
    final List<TargetType> targetRequirementsInstance;
    final VariableGameNum strengthInstance;
    final EffectDurationInstance durationInstance;
    final List<ConditionInstance> instanceConditions;
    final EffectChangeInstance referenceChange;
    final boolean isUsableBetweenEffectsInstance;
    final boolean isUsableWhileShroudedInstance;

    final LivingObject owner;
    final EffectInstance changeFrom;
    final LivingObject user;
    final int effectInstanceID; // effectID's can conflict with living objects. They aren't living objects.
    final int timesUsedThisTurn;
    final boolean isNegated;

    public String toString() {
        StringBuilder builder = new StringBuilder();
        if (isNegated) builder.append("[NEGATED] ");
        if (timesUsedThisTurn != 0) builder.append("[Uses: ").append(timesUsedThisTurn).append("] ");
        builder.append(typeInstance.toString()).append(" ").append(strengthInstance.toString()).append(" "); // Always append type and strength

        List<String> conditions = instanceConditions.stream().map(Object::toString).toList();
        if (!conditions.isEmpty()) { // It has conditions
            builder.append("(Conditions: ");
            for (int i = 0; i < conditions.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(", ");
            }
            builder.append(")");
        }

        List<String> targets = targetRequirementsInstance.stream().map(Object::toString).toList();
        if (!targets.isEmpty()) { // It has targets
            builder.append(" on ");
            for (int i = 0; i < targets.size(); i++) {
                builder.append(targets.get(i));
                if (i < targets.size() - 1) builder.append(" && ");
            }
        } // If it doesn't
        else builder.append(" on the GameState");

        // If it has a duration
        if (durationInstance.getTicksOn().get(0).getType() != ConditionType.TRUE) {
            builder.append(" for ").append(durationInstance);
        }
        return builder.toString();
    }


    public EffectInstance getEffectFrom() { return changeFrom; }
    public List<ConditionInstance> getInstanceConditions() { return instanceConditions; }
    public EffectChangeType getTypeInstance() { return typeInstance; }
    public List<TargetType> getTargetRequirementsInstance() { return targetRequirementsInstance; }
    public VariableGameNum getStrengthInstance() { return strengthInstance; }
    public EffectDurationInstance getDurationInstance() { return durationInstance; }
    public LivingObject getOwner() { return owner; }
    public LivingObject getUser() { return user; }
    public int getEffectID() { return effectInstanceID; }
    public int getTimesUsedThisTurn() { return timesUsedThisTurn; }
    public boolean isNegated() { return isNegated; }
    public EffectChangeInstance getEffectChangeFrom() { return referenceChange; }
    public boolean isCost() { return this.getEffectFrom().getInstanceCost().stream().anyMatch(c -> c.getEffectID() == this.effectInstanceID); }
    public boolean isUsableBetweenEffectsInstance() { return isUsableBetweenEffectsInstance; }
    public boolean isUsableWhileShroudedInstance() { return isUsableWhileShroudedInstance; }

    public ImmutableEffectChangeInstance(EffectChangeInstance reference) {
        super(reference.getChangeConditions(), reference.getType(), reference.getTargetRequirements(), reference.getStrength(), reference.getDuration());
        this.referenceChange = reference;
        this.owner = reference.getOwner();
        this.changeFrom = reference.getEffectFrom();
        this.instanceConditions = new ArrayList<>();
        for (ConditionInstance condition : reference.getInstanceConditions()) {
            instanceConditions.add(new ConditionInstance(condition));
        }
        this.user = reference.getUser();
        this.effectInstanceID = reference.getEffectID();
        this.typeInstance = reference.getTypeInstance();
        this.targetRequirementsInstance = List.copyOf(reference.getTargetRequirementsInstance());
        this.strengthInstance = VariableGameNum.Copy(reference.getStrengthInstance());
        this.durationInstance = new EffectDurationInstance(reference.getDurationInstance());
        this.timesUsedThisTurn = reference.getTimesUsedThisTurn();
        this.isNegated = reference.isNegated();
        this.isUsableBetweenEffectsInstance = reference.isUsableBetweenEffectsInstance();
        this.isUsableWhileShroudedInstance = reference.isUsableWhileShroudedInstance();
    }
}
