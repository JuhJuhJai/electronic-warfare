package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.*;
import ew.engine.resolver.VariableGameNum;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Class that saves the duration of effectChanges that have a duration. */
public final class EffectDurationInstance implements EffectStipulationObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.EffectChange);
    public List<AffectingType> affectsThis() { return affecting; }

    List<ConditionInstance> instanceConditions;
    List<ConditionInstance> ticksInstance;
    VariableGameNum strengthInstance;
    final int addedBy;

    final LivingObject owner;
    final EffectChangeInstance effectChangeFrom;
    LivingObject user;
    final int effectInstanceID;
    int timesUsedThisTurn = 0;
    boolean isNegated = false;

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EffectDurationInstance)) return false;
        return ((EffectDurationInstance) other).getEffectID() == effectInstanceID;
    }

    public String toString() {
        if (ticksInstance.getFirst().typeInstance == ConditionType.ALWAYS_MET) return "";
        StringBuilder builder = new StringBuilder();

        builder.append("Ticks [").append(strengthInstance).append("] ");
        List<String> ticks = ticksInstance.stream().map(Object::toString).toList();
        builder.append("(Occurs: ");
        for (int i = 0; i < ticks.size(); i++) {
            builder.append(ticks.get(i));
            if (i < ticks.size() - 1) builder.append(", ");
        }
        builder.append(")");

        List<String> conditions = instanceConditions.stream().map(Object::toString).toList();
        if (!conditions.isEmpty()) { // It has conditions
            builder.append("(Ends if: ");
            for (int i = 0; i < conditions.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(", ");
            }
            builder.append(")");
        }

        return builder.toString();
    }

    public List<ConditionInstance> getInstanceConditions() { return instanceConditions; }
    public List<Condition> getOriginalConditions() { return original().getDurationCondition(); }
    public EffectInstance getEffectFrom() { return effectChangeFrom.getEffectFrom(); }
    public List<ConditionInstance> getTicksOnInstance() { return ticksInstance; }
    /// Duration do not have targetType. They have a list of condition with target type.
    public List<TargetType> getTargetInstance() { return List.of(); }
    /// Duration do not have targetType. They have a list of condition with target type.
    public List<TargetType> getOriginalTargetInstance() { return List.of(); }
    public VariableGameNum getStrengthInstance() { return strengthInstance; }
    public VariableGameNum getOriginalStrengthInstance() { return original.getStrength(); }
    public LivingObject getOwner() { return owner; }
    public LivingObject getUser() { return user; }
    public int getEffectID() { return effectInstanceID; }
    public int getTimesUsedThisTurn() { return timesUsedThisTurn; }
    public boolean isNegated() { return isNegated; }
    public EffectChangeInstance getEffectChangeFrom() { return effectChangeFrom; }
    public boolean isCost() {
        return this.getEffectFrom().getInstanceCost().stream()
            .map(EffectChangeInstance::getDurationInstance)
            .toList()
            .contains(this);
    }
    public boolean isUsableBetweenEffectsInstance() { return effectChangeFrom.isUsableBetweenEffectsInstance(); }
    public boolean isUsableWhileShroudedInstance() { return effectChangeFrom.isUsableWhileShroudedInstance(); }
    public int getAddedBy() { return addedBy; }

    final EffectDuration original;
    public EffectDuration original() { return original; }
    public int getOriginalID() { return original.getOriginalID(); }

    public void setInstanceConditions(List<ConditionInstance> conditions) { this.instanceConditions = conditions; }
    public void incrementTimesUsed() { ++timesUsedThisTurn; }
    public void setTimesUsedThisTurn(int timesUsedThisTurn) { this.timesUsedThisTurn = timesUsedThisTurn; }
    public void setNegation(boolean negated) { this.isNegated = negated; }
    public void setUser(LivingObject newUser) { this.user = newUser; }
    /// May not set the target of a duration.
    public void setTargetInstance(List<TargetType> newTargetReqs) { throw new ClassCastException("Attempted to set target of DurationInstance " + this); }
    public void setStrengthInstance(VariableGameNum newStrength) { this.strengthInstance = newStrength; }

    public EffectDurationInstance(EffectDuration duration, LivingObject owner, int addedBy, AtomicInteger nextEffectIDs, EffectChangeInstance changeFrom) {
        this.original = duration;
        this.instanceConditions = new ArrayList<ConditionInstance>();
        this.addedBy = addedBy;
        for (Condition condition : duration.getDurationCondition()) {
            instanceConditions.add(new ConditionInstance(condition, owner, addedBy, nextEffectIDs, changeFrom));
        }
        this.strengthInstance = duration.getStrength();
        this.ticksInstance = new ArrayList<ConditionInstance>();
        for (Condition condition : duration.getDurationCondition()) {
            ticksInstance.add(new ConditionInstance(condition, owner, addedBy, nextEffectIDs, changeFrom));
        }
        this.owner = owner;
        this.user = owner;
        this.effectInstanceID = nextEffectIDs.getAndIncrement();
        this.effectChangeFrom = changeFrom;
    }

    public EffectDurationInstance(EffectDurationInstance copyInstance) {
        this.original = copyInstance.original();
        this.addedBy = copyInstance.getAddedBy();
        this.strengthInstance = copyInstance.getStrengthInstance();
        this.ticksInstance = copyInstance.getTicksOnInstance();
        this.owner = copyInstance.getOwner();
        this.user = copyInstance.getUser();
        this.instanceConditions = copyInstance.getInstanceConditions();
        this.effectInstanceID = copyInstance.getEffectID();
        this.timesUsedThisTurn = copyInstance.getTimesUsedThisTurn();
        this.isNegated = copyInstance.isNegated();
        this.effectChangeFrom = copyInstance.getEffectChangeFrom();
    }
}
