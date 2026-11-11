package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.AffectingType;
import ew.engine.cards.effects.Condition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public class EffectInstance extends Effect implements EffectObject {
    /** <p>Variables from extension:
     *     ArrayList<Condition> conditions;
     *     ArrayList<EffectChange> cost;
     *     ArrayList<EffectChange> effect;
     *     EffectType type;
     *     String effectText;
     *     boolean usableWhileShrouded;
     *     boolean usableBetweenEffects;
     *
     *  <p>.equals provided as well.
     */

    private final static List<AffectingType> affecting = List.of(AffectingType.EffectInstance);
    public List<AffectingType> affects() { return affecting; }

    ArrayList<ConditionInstance> instanceConditions = new ArrayList<>(3);
    ArrayList<EffectChangeInstance> instanceCost = new ArrayList<>(3);
    ArrayList<EffectChangeInstance> instanceEffectChanges = new ArrayList<>(3);

    final LivingObject owner;
    LivingObject user;
    final int effectInstanceID;
    int timesUsedThisTurn = 0;
    boolean isNegated = false;
    boolean isOptionalInstance;
    boolean usableWhileShroudedInstance;
    boolean usableBetweenEffectsInstance;

    /** An effectInstance's equals checks for the same InstanceID. */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EffectInstance)) return false;
        return ((EffectInstance) other).getEffectID() == effectInstanceID;
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();

        if (timesUsedThisTurn != 0) builder.append("[Used: ").append(timesUsedThisTurn).append("] "); // Append uses
        builder.append(type.toString()).append(": "); // Append type

        // Append effect text (This doesn't allow for effects to have instanced text resolution and is a placeholder until then.)
        builder.append(getEffectText());
        /*
        // Append conditions (there must be conditions)
        List<String> conditions = instanceConditions.stream().map(Object::toString).toList();
        builder.append(" (Conditions: ");
        for (int i = 0; i < conditions.size(); i++) {
            builder.append(conditions.get(i));
            if (i < conditions.size() - 1) builder.append(", ");
        }
        builder.append(") ");
         */
        return builder.toString();
    }

    public List<ConditionInstance> getInstanceConditions() { return instanceConditions; }
    public List<EffectChangeInstance> getInstanceCost() { return instanceCost; }
    public List<EffectChangeInstance> getInstanceEffectChanges() { return instanceEffectChanges; }
    public EffectInstance getEffectFrom() { return this; }
    public LivingObject getOwner() { return owner; }
    public LivingObject getUser() { return user; }
    public int getEffectID() { return effectInstanceID; }
    public int getTimesUsedThisTurn() { return timesUsedThisTurn; }
    public boolean isNegated() { return isNegated; }
    public boolean isOptionalInstance() { return isOptionalInstance; }
    public boolean isUsableBetweenEffectsInstance() { return usableBetweenEffectsInstance; }
    public boolean isUsableWhileShroudedInstance() { return usableWhileShroudedInstance; }

    public void setInstanceConditions(List<ConditionInstance> conditions) { this.instanceConditions = (ArrayList<ConditionInstance>) conditions; }
    public void setInstanceCost(List<EffectChangeInstance> costs) { this.instanceCost = (ArrayList<EffectChangeInstance>) costs; }
    public void setInstanceEffects(List<EffectChangeInstance> effectChanges) { this.instanceEffectChanges = (ArrayList<EffectChangeInstance>) effectChanges; }
    public void incrementTimesUsed() { ++timesUsedThisTurn; }
    public void setTimesUsedThisTurn(int timesUsedThisTurn) { this.timesUsedThisTurn = timesUsedThisTurn; }
    public void setNegation(boolean negated) { this.isNegated = negated; }
    public void setUser(LivingObject newUser) { this.user = newUser; }
    public void setUsableBetweenEffectsInstance(boolean usableBetweenEffects) { this.usableBetweenEffectsInstance = usableBetweenEffects; }
    public void setUsableWhileShroudedInstance(boolean usableWhileShrouded) { this.usableWhileShroudedInstance = usableWhileShrouded; }
    public void setIsOptionalInstance(boolean optional) { this.usableWhileShroudedInstance = optional; }

    public boolean equals(EffectInstance other) {
        return this.getCostChanges().equals(other.getCostChanges()) && this.getEffectChanges().equals(other.getEffectChanges());
    }

    public EffectInstance(Effect effect, LivingObject owner, AtomicInteger nextEffectIDs) {
        super (effect.getEffectText(), effect.isOptional(), effect.isUsableWhileShrouded(), effect.isUsableBetweenEffects(), effect.getType(), effect.getConditions(), effect.getCostChanges(), effect.getEffectChanges());
        this.owner = owner;
        this.user = owner;
        this.effectInstanceID = nextEffectIDs.getAndIncrement();
        this.usableWhileShroudedInstance = effect.isUsableWhileShrouded();
        this.usableBetweenEffectsInstance = effect.isUsableBetweenEffects();
        for (Condition condition : effect.getConditions()) { instanceConditions.add(
            new ConditionInstance(condition, owner, nextEffectIDs, this)); }
        for (EffectChange effectChange : effect.getCostChanges()) { instanceCost.add(
            new EffectChangeInstance(effectChange, owner, nextEffectIDs, this)); }
        for (EffectChange effectChange : effect.getEffectChanges()) { instanceEffectChanges.add(
            new EffectChangeInstance(effectChange, owner, nextEffectIDs, this)); }
    }
}
