package ew.engine.cards.effects;

import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.effectInstance.EffectObject;
import ew.engine.board.effectInstance.ImmutableEffectObject;
import ew.engine.board.state.Phase;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;

import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * The extra information an {@link EffectChangeType} carries when its name alone repeats a pattern
 * (which counter is added, which token is placed...). Everything else has {@link None}.
 *
 * <p>In a switch over EffectChangeType, handle a whole family at once and get its information with:
 * <pre>{@code case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AddCounters(CounterType counter) -> { }}</pre>
 * Since cases are checked from top to bottom, a special case for one member must be written above its family.
 */
public sealed interface ChangeDetail {
    /// @return The first class which is present in {@code this}, or is {@code this}.
    /// If nothing is found, returns {@code Optional.empty()}.
    default <T> java.util.Optional<T> as(Class<T> type) {
        return searchFirst(this, type);
    }

    /// @return true if {@code this} has, or is, type.
    default <T> boolean has(Class<T> type) {
        return searchFirst(this, type).isPresent();
    }

    /// @param value the object being checked
    /// @param type the class to find
    private static <T> java.util.Optional<T> searchFirst(Object value, Class<T> type) {
        if (type.isInstance(value)) {
            return java.util.Optional.of(type.cast(value));
        } else if (value instanceof EventInfo i) {
            try {
                for (RecordComponent rc : i.getClass().getRecordComponents()) {
                    java.util.Optional<T> found = searchFirst(rc.getAccessor().invoke(i), type);
                    if (found.isPresent()) return found;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("Could not read: " + i.getClass().getSimpleName(), e);
            }
        } else if (value instanceof List<?> i) {
            for (Object o : i) {
                java.util.Optional<T> found = searchFirst(o, type);
                if (found.isPresent()) return found;
            }
        }
        return java.util.Optional.empty();
    }

    /// For every change whose name already says everything.
    record None() implements ChangeDetail { }
    static None None() {
        return new None(); }

    /// Some effects which are simultType Damage aren't "direct" damage (e.g. halving health). Those with this are direct.
    record DirectDamage() implements ChangeDetail { }
    static DirectDamage DirectDamage() {
        return new DirectDamage(); }

    /// Some effects which are simultType Pay aren't pay material (e.g. pay health). Those with this pay material.
    record PayMaterial() implements ChangeDetail { }
    static PayMaterial PayMaterial() {
        return new PayMaterial(); }

    record RideNoCost(boolean withRestriction) implements ChangeDetail { }
    static RideNoCost RideNoCost(boolean withRestriction) {
        return new RideNoCost(withRestriction); }

    record And(ChangeDetail one, ChangeDetail two) implements ChangeDetail { }
    static And And(ChangeDetail one, ChangeDetail two) {
        return new And(one, two); }

    /// @param counter Added to one target.
    record AddCounters(CounterType counter) implements ChangeDetail { }
    static AddCounters AddCounters(CounterType counter) {
        return new AddCounters(counter); }

    /// @param counter Added to every target.
    record AddAllCounters(CounterType counter) implements ChangeDetail { }
    static AddAllCounters AddAllCounters(CounterType counter) {
        return new AddAllCounters(counter); }

    /// Removes this counter from any combination of targets.
    record RemoveCounters(CounterType counter) implements ChangeDetail { }
    static RemoveCounters RemoveCounters(CounterType counter) {
        return new RemoveCounters(counter); }

    /// @param cardName The name of the token's constant in CardDefinition. It's a name rather than the CardDefinition itself because
    /// CardDefinition uses EffectChangeType while it's still being created, so the constant could still be null here.
    record PlaceToken(String cardName) implements ChangeDetail { }
    static PlaceToken PlaceToken(String cardName) {
        return new PlaceToken(cardName); }

    /// @param costCheck Checks that the placement cost can be met by the things this placement uses.
    record PlaceUsing(TargetType costCheck) implements ChangeDetail { }
    static PlaceUsing PlaceUsing(TargetType costCheck) {
        return new PlaceUsing(costCheck); }

    /// @param phase The referenced phase to add.
    record AddPhase(Phase phase) implements ChangeDetail { }
    static AddPhase AddPhase(Phase phase) {
        return new AddPhase(phase); }

    /// @param phase The referenced phase to skip.
    record SkipPhase(Phase phase) implements ChangeDetail { }
    static SkipPhase SkipPhase(Phase phase) {
        return new SkipPhase(phase); }

    /// @param phase The referenced phase to remove.
    record RemovePhase(Phase phase) implements ChangeDetail { }
    static RemovePhase RemovePhase(Phase phase) {
        return new RemovePhase(phase); }

    /// @param options The number of choices written for the choice.
    record Choice(int options) implements ChangeDetail { }
    static Choice Choice(int options) {
        return new Choice(options); }

    /// Used for placements that don't pay the placement cost of the card it's placing.
    record PlaceNoCost() implements ChangeDetail { }
    static PlaceNoCost PlaceNoCost() {
        return new PlaceNoCost(); }

    record PlaceShrouded(EffectChangeType fromPlacement) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromPlacement(); } }
    static PlaceShrouded PlaceShrouded(EffectChangeType fromPlacement) {
        return new PlaceShrouded(fromPlacement); }

    record PlaceFaceUp(EffectChangeType fromPlacement) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromPlacement(); } }
    static PlaceFaceUp PlaceFaceUp(EffectChangeType fromPlacement) {
        return new PlaceFaceUp(fromPlacement); }

    /// For a placement that uses cards, this means that self must be included in the used things.
    record AndUsingSelfIn(EffectChangeType fromUsing) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromUsing(); } }
    static AndUsingSelfIn AndUsingSelfIn(EffectChangeType fromUsing) {
        return new AndUsingSelfIn(fromUsing); }

    /// For a placement that uses cards, this means that self must be included in the used things, and be in the same location as the used things.
    record AndUsingSelf(EffectChangeType fromUsing) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromUsing(); } }
    static AndUsingSelf AndUsingSelf(EffectChangeType fromUsing) {
        return new AndUsingSelf(fromUsing); }

    /// For a placement that uses cards, this means that every target of the user must be included in the used things.
    record AndUsingTarget(EffectChangeType fromUsing) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromUsing(); } }
    static AndUsingTarget AndUsingTarget(EffectChangeType fromUsing) {
        return new AndUsingTarget(fromUsing); }

    /// @param fromChoice The effect change type to change the controller of to opponent.
    record OpponentControls(EffectChangeType fromChoice) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return fromChoice(); } }
    static OpponentControls OpponentControls(EffectChangeType fromChoice) {
        return new OpponentControls(fromChoice); }

    /// @param toRandom The effect change type to make random choices of.
    /// That effect change type should include a {@link EventInfo#addRandom(ChangeInfo)} in it's EventInfo in {@code resolveSingleChange}.
    record Random(EffectChangeType toRandom) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return toRandom(); } }
    static Random Random(EffectChangeType toRandom) {
        return new Random(toRandom); }

    /// @param toSecret The effect change type to make secret choices from.
    /// That effect change type should include a check for {@link ChangeInfo#Secret} in its visibility for the opponent
    /// and include {@link }in {@code resolveSingleChange}.
    record Secretly(EffectChangeType toSecret) implements ChangeDetail, ReplacementChange {
        public EffectChangeType getReplacing() { return toSecret(); } }
    static Secretly Secret(EffectChangeType toSecret) {
        return new Secretly(toSecret); }

    /// @param instead Used in continuous to replace an effect.
    /// <p>Made the first time it's used, since EffectChangeType can't make an EffectChange while it's still being created.
    record ChangeInstead(Supplier<EffectChange> instead) implements ChangeDetail {
        public ChangeInstead {
            final Supplier<EffectChange> make = instead;
            final EffectChange[] made = new EffectChange[1];
            instead = () -> {
                if (made[0] == null) made[0] = make.get();
                return made[0];
            };
        }
    }
    static ChangeInstead ChangeInstead(Supplier<EffectChange> instead) {
        return new ChangeInstead(instead); }

    /// @param reference Used by changes to reference an EffectChange. This is general and should thus not be switched on having.
    record ChangeReference(Supplier<EffectChange> reference) implements ChangeDetail {
        public ChangeReference {
            final Supplier<EffectChange> make = reference;
            final EffectChange[] made = new EffectChange[1];
            reference = () -> {
                if (made[0] == null) made[0] = make.get();
                return made[0];
            };
        }
    }
    static ChangeReference ChangeReference(Supplier<EffectChange> reference) {
        return new ChangeReference(reference); }

    /// @param reference Used by changes to reference an Effect. This is general and should thus not be switched on having.
    /// The strength of the reference may or may not do something.
    record EffectReference(Function<Integer, Effect> reference) implements ChangeDetail { }
    static EffectReference EffectReference(Function<Integer, Effect> reference) {
        return new EffectReference(reference); }

    record AffectsEffect(Predicate<ImmutableEffectObject> whenAffecting) implements ChangeDetail { }
    static <T extends EffectObject> AffectsEffect AffectsEffect(Class<T> check, Predicate<T> whenAffecting) {
        return new AffectsEffect(e -> check.isInstance(e) && whenAffecting.test(check.cast(e))); }

    record ToDoAfter(EffectChangeType type, Function<LivingObject, ChangeInfo> infoFunction) implements ChangeDetail { }
    static ToDoAfter ToDoAfter(EffectChangeType type, Function<LivingObject, ChangeInfo> infoFunction) {
        return new ToDoAfter(type, infoFunction); }
}
