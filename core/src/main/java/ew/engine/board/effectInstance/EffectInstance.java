package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Stream;

public class EffectInstance implements EffectObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.EffectInstance);
    public List<AffectingType> affectsThis() { return affecting; }

    EffectType typeInstance;
    List<ConditionInstance> instanceConditions = new ArrayList<>(3);
    List<EffectChangeInstance> instanceCost = new ArrayList<>(3);
    List<EffectChangeInstance> instanceEffectChanges = new ArrayList<>(3);

    final int addedBy;
    final LivingObject owner;
    LivingObject user;
    final int effectInstanceID;
    boolean isNegated = false;
    boolean isOptionalInstance;
    boolean usableWhileShroudedInstance;
    boolean usableBetweenEffectsInstance;
    private final boolean isEmptyCopy;

    /** An effectInstance's equals checks for the same InstanceID. */
    @Override
    public boolean equals(Object other) {
        if (!(other instanceof EffectInstance e)) return false;
        return e.getEffectID() == this.effectInstanceID
            && e.isEmptyCopy == this.isEmptyCopy;
    }

    public boolean originalEquals(Object other) {
        if (!(other instanceof EffectInstance e)) return false;
        return e.original.getOriginalID() == this.original.getOriginalID();
    }

    @Override
    public String toString() {
        StringBuilder builder = new StringBuilder();

        builder.append(original().type.toString()).append(": "); // Append type

        // Append change text (This doesn't allow for effects to have instanced text resolution and is a placeholder until then.)
        builder.append(original().getEffectText());

        // Append conditions (If any)
        List<String> conditions = instanceConditions.stream().map(Object::toString).toList();
        if (!conditions.isEmpty()) {
            builder.append(" (Conditions: ");
            for (int i = 0; i < conditions.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(", ");
            }
            builder.append(") ");
        }

        return builder.toString();
    }

    /// Replaces the given EffectChange with the EffectChange toAdd, whether it's in the cost or effect portion.
    public void replaceEffectChange(EffectChangeInstance toReplace, EffectChangeInstance toAdd) {
        List<EffectChangeInstance> portion = toReplace.isCost() ? this.getInstanceCost() : this.getInstanceEffectChanges();
        for (int i = 0; i < portion.size(); i++) {
            if (portion.get(i).equals(toReplace)) {
                portion.remove(i);
                portion.add(i, toAdd);
                break;
            }
        }
    }

    /// @return True if this has the given EffectChangeInstance.
    public boolean has(EffectChangeInstance check) {
        return (check.isCost() ? this.getInstanceCost() : this.getInstanceEffectChanges()).stream().anyMatch(check::equals);
    }

    /// Returns every change in the specified portion that matches the predicate.
    /// @param portion If {@code null}, returns from the cost and effect portion. If {@code false} returns only those in the cost.
    ///                If {@code true} returns only those in the effect.
    public List<EffectChangeInstance> getChangesIn(Boolean portion, Predicate<EffectChangeInstance> valid) {
        if (portion == null) {
            return Stream.of(this.getInstanceCost(), this.getInstanceEffectChanges()).flatMap(List::stream)
                .filter(valid).toList();
        } else {
            return (portion ? this.getInstanceEffectChanges() : this.getInstanceCost()).stream()
                .filter(valid).toList();
        }
    }

    /// Returns every EffectObject {@code this} carries, including {@code this}.
    /// Returns condition first, then the effectChange in order (with their conditions and duration each)
    public List<EffectObject> getEveryEffectInThis() {
        List<EffectObject> r = new ArrayList<>();
        r.add(this);
        for (ConditionInstance c : getInstanceConditions()) {
            getAllCondition(r, c);
        }
        for (EffectChangeInstance e : getInstanceCost()) addEveryEffectInChange(r, e);
        for (EffectChangeInstance e : getInstanceEffectChanges()) addEveryEffectInChange(r, e);
        return r;
    }
    private void addEveryEffectInChange(List<EffectObject> toAddTo, EffectChangeInstance change) {
        for (ConditionInstance c : change.getInstanceConditions()) {
            getAllCondition(toAddTo, c);
        }
        toAddTo.add(change);
        toAddTo.add(change.durationInstance);
    }
    /// Since condition can have condition, this is recursive.
    private void getAllCondition(List<EffectObject> toAddTo, ConditionInstance begin) {
        toAddTo.add(begin);
        for (ConditionInstance t : begin.getInstanceConditions()) {
            getAllCondition(toAddTo, t);
        }
    }
    public List<ConditionInstance> getInstanceConditions() { return instanceConditions; }
    public List<Condition> getOriginalConditions() { return original().getConditions(); }
    public List<EffectChangeInstance> getInstanceCost() { return instanceCost; }
    public List<EffectChangeInstance> getInstanceEffectChanges() { return instanceEffectChanges; }
    public EffectInstance getEffectFrom() { return this; }
    public LivingObject getOwner() { return owner; }
    public LivingObject getUser() { return user; }
    public int getEffectID() { return effectInstanceID; }
    public boolean isNegated() { return isNegated; }
    public boolean isOptionalInstance() { return isOptionalInstance; }
    public boolean isUsableBetweenEffectsInstance() { return usableBetweenEffectsInstance; }
    public boolean isUsableWhileShroudedInstance() { return usableWhileShroudedInstance; }
    public int getAddedBy() { return addedBy; }
    public EffectType getTypeInstance() { return typeInstance; }

    final Effect original;
    public Effect original() { return original; }
    public int getOriginalID() { return original.getOriginalID(); }

    public void setInstanceConditions(List<ConditionInstance> conditions) { this.instanceConditions = conditions; }
    public void setInstanceCost(List<EffectChangeInstance> costs) { this.instanceCost = costs; }
    public void setInstanceEffects(List<EffectChangeInstance> effectChanges) { this.instanceEffectChanges = effectChanges; }
    public void setTypeInstance(EffectType newType) { this.typeInstance = newType; }
    public void setNegation(boolean negated) { this.isNegated = negated; }
    public void setUser(LivingObject newUser) { this.user = newUser; }
    public void setUsableBetweenEffectsInstance(boolean usableBetweenEffects) { this.usableBetweenEffectsInstance = usableBetweenEffects; }
    public void setUsableWhileShroudedInstance(boolean usableWhileShrouded) { this.usableWhileShroudedInstance = usableWhileShrouded; }
    public void setIsOptionalInstance(boolean optional) { this.isOptionalInstance = optional; }
    public EffectInstance toEmpty() { return new EffectInstance(Effect.EMPTY_ACTION(), owner, 0, effectInstanceID); }

    public EffectInstance(Effect effect, LivingObject owner, int addedBy, AtomicInteger nextEffectIDs) {
        this.owner = owner;
        typeInstance = effect.getType();
        this.original = effect;
        this.user = owner;
        this.addedBy = addedBy;
        this.effectInstanceID = nextEffectIDs.getAndIncrement();
        this.usableWhileShroudedInstance = effect.isUsableWhileShrouded();
        this.usableBetweenEffectsInstance = effect.isUsableBetweenEffects();
        this.isOptionalInstance = effect.isOptional();
        for (Condition condition : effect.getConditions()) { instanceConditions.add(
            new ConditionInstance(condition, owner, addedBy, nextEffectIDs, this)); }
        for (EffectChange effectChange : effect.getCostChanges()) { instanceCost.add(
            new EffectChangeInstance(effectChange, owner, addedBy, nextEffectIDs, this)); }
        for (EffectChange effectChange : effect.getEffectChanges()) { instanceEffectChanges.add(
            new EffectChangeInstance(effectChange, owner, addedBy, nextEffectIDs, this)); }
        this.isEmptyCopy = false;
    }

    public static EffectInstance toEmptyAction(EffectInstance from) {
        if (from.typeInstance != EffectType.Action) throw new IllegalArgumentException("Cannot create an empty action from non-Action Effect " + from);
        return new EffectInstance(from.original, from.owner, from.addedBy, from.effectInstanceID);
    }

    /// Used to create an EmptyAction. Their ID is the same.
    private EffectInstance(Effect effect, LivingObject owner, int addedBy, int ID) {
        this.owner = owner;
        typeInstance = effect.getType();
        this.original = effect;
        this.user = owner;
        this.addedBy = addedBy;
        this.effectInstanceID = ID;
        this.usableWhileShroudedInstance = effect.isUsableWhileShrouded();
        this.usableBetweenEffectsInstance = effect.isUsableBetweenEffects();
        this.isOptionalInstance = true;
        this.instanceConditions = List.of();
        this.instanceCost = List.of();
        this.instanceEffectChanges = List.of();
        this.isEmptyCopy = true;
    }
}
