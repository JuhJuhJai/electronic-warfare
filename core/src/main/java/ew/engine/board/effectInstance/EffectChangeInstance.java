package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.*;
import ew.engine.resolver.VariableGameNum;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class EffectChangeInstance implements EffectStipulationObject, ImmutableEffectChangeObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.EffectChange);
    public List<AffectingType> affectsThis() { return affecting; }

    EffectChangeType typeInstance;
    List<TargetType> targetRequirementsInstance;
    VariableGameNum strengthInstance;
    EffectDurationInstance durationInstance;
    List<ConditionInstance> instanceConditions;
    final int addedBy;

    final LivingObject owner;
    final EffectInstance effectChangeFrom;
    LivingObject user;
    final int effectInstanceID; // effectID's can conflict with living objects. They aren't living objects.
    int timesUsedThisTurn = 0;
    boolean isNegated = false;

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EffectChangeInstance)) return false;
        return ((EffectChangeInstance) other).getEffectID() == effectInstanceID;
    }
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
        if (durationInstance.getTicksOnInstance().get(0).getTypeInstance() != ConditionType.TRUE) {
            builder.append(" for ").append(durationInstance);
        }
        return builder.toString();
    }

    public boolean equalsType(EffectChangeInstance other) {
        return typeInstance == other.typeInstance;
    }

    public EffectInstance getEffectFrom() { return effectChangeFrom; }
    public List<ConditionInstance> getInstanceConditions() { return instanceConditions; }
    public EffectChangeType getTypeInstance() { return typeInstance; }
    public List<TargetType> getTargetInstance() { return targetRequirementsInstance; }
    public VariableGameNum getStrengthInstance() { return strengthInstance; }
    public EffectDurationInstance getDurationInstance() { return durationInstance; }
    public LivingObject getOwner() { return owner; }
    public LivingObject getUser() { return user; }
    public int getEffectID() { return effectInstanceID; }
    public int getTimesUsedThisTurn() { return timesUsedThisTurn; }
    public boolean isNegated() { return isNegated; }
    public EffectChangeInstance getEffectChangeFrom() { return this; }
    public boolean isCost() { return this.getEffectFrom().getInstanceCost().contains(this); }
    public boolean isUsableBetweenEffectsInstance() { return effectChangeFrom.isUsableBetweenEffectsInstance(); }
    public boolean isUsableWhileShroudedInstance() { return effectChangeFrom.isUsableWhileShroudedInstance(); }
    public int getAddedBy() { return addedBy; }

    final EffectChange original;
    public EffectChange original() { return original; }
    public int getOriginalID() { return original.getOriginalID(); }


    public void setInstanceConditions(List<ConditionInstance> conditions) { this.instanceConditions = conditions; }
    public void setTypeInstance(EffectChangeType effectChangeType) { this.typeInstance = effectChangeType; }
    public void setTargetInstance(List<TargetType> newTargetReqs) { this.targetRequirementsInstance = newTargetReqs; }
    public void setStrengthInstance(VariableGameNum newStrength) { this.strengthInstance = newStrength; }
    public void setDurationInstance(EffectDurationInstance newDuration) { this.durationInstance = newDuration; }
    public void incrementTimesUsed() { ++timesUsedThisTurn; }
    public void setTimesUsedThisTurn(int timesUsedThisTurn) { this.timesUsedThisTurn = timesUsedThisTurn; }
    public void setNegation(boolean negated) { this.isNegated = negated; }
    public void setUser(LivingObject newUser) { this.user = newUser; }

    public EffectChangeInstance returnAndSetTypeInstance(EffectChangeType newType) { this.typeInstance = newType; return this; }
    public EffectChangeInstance returnAndSetTypeAndStrengthInstance(EffectChangeType newType, VariableGameNum newStrength) { this.typeInstance = newType; this.strengthInstance = newStrength; return this; }

    public EffectChangeInstance(EffectChange effectChange, LivingObject owner, int addedBy, AtomicInteger nextEffectIDs, EffectInstance effectChangeFrom) {
        this.owner = owner;
        this.original = effectChange;
        this.addedBy = addedBy;
        this.effectChangeFrom = effectChangeFrom;
        this.user = owner;
        this.effectInstanceID = nextEffectIDs.getAndIncrement();
        this.typeInstance = effectChange.getType();
        this.targetRequirementsInstance = effectChange.getTargetRequirements();
        this.strengthInstance = effectChange.getStrength();
        this.instanceConditions = new ArrayList<ConditionInstance>();
        for (Condition condition : effectChange.getChangeConditions()) {
            instanceConditions.add(new ConditionInstance(condition, owner, addedBy, nextEffectIDs, effectChangeFrom));
        }
        this.durationInstance = new EffectDurationInstance(effectChange.getDuration(), owner, addedBy, nextEffectIDs, this);
    }

    public EffectChangeInstance(EffectChangeInstance copyChange) {
        this.owner = copyChange.getOwner();
        this.original = copyChange.original();
        this.effectChangeFrom = copyChange.getEffectFrom();
        this.addedBy = copyChange.getAddedBy();
        this.user = copyChange.getUser();
        this.effectInstanceID = copyChange.getEffectID();
        this.typeInstance = copyChange.original().getType();
        this.targetRequirementsInstance = copyChange.original().getTargetRequirements();
        this.strengthInstance = copyChange.original().getStrength();
        this.instanceConditions = new ArrayList<ConditionInstance>();
        for (ConditionInstance condition : copyChange.getInstanceConditions()) {
            instanceConditions.add(new ConditionInstance(condition));
        }
        this.durationInstance = new EffectDurationInstance(copyChange.getDurationInstance());
        this.timesUsedThisTurn = copyChange.getTimesUsedThisTurn();
        this.isNegated = copyChange.isNegated;
    }
}
