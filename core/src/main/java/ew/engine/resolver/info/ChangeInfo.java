
package ew.engine.resolver.info;

import ew.engine.board.LivingObject;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.ImmutableEffectObject;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;
import ew.server.controller.Chooseable;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Predicate;

/** Class used to denote every bit of information needed to resolve effects. */
public sealed interface ChangeInfo {
    /// Throws if the class being checked for is EventInfo, in case I accidentally swap what I'm looking for.
    static <T> void classCheck(Class<T> check) { if (EventInfo.class.isAssignableFrom(check))
        throw new IllegalArgumentException("Cannot check EventInfo for ChangeInfo (" + check + ")"); }

    /// Checks every LivingObject field of {@code this} for the given target.
    default <T extends LivingObject> boolean hasTarget(Class<T> given, T l) {
        return this.allAs(given).stream().anyMatch(e -> e.getInstanceID() == l.getInstanceID());
    }
    /// @return {@code this} strength, or if {@code this} doesn't have strength, returns 0.
    default int strengthOr0() { return as(Strength.class).map(Strength::strength).orElse(0); }

    /// @return All given which are of type present in {@code this}, including {@code this}. May be empty.
    /// @apiNote <p>Prioritize searching for the specific changeInfo you're looking for instead of a wrapper on it that may be included in this class.</p>
    /// <p>For example, when looking for every target, do {@code allAs(LivingObject.class)} rather than {@code allAs(ChangeInfo.LivingTarget.class)}.</p>
    /// <p>This is because {@code CommanderTarget} also exists, whose wrapper isn't an instance of {@code LivingTarget}.</p>
    /// <p>Then, for example, if you're looking for the target of something that also lists, check the equality of the result
    /// with {@code as(LivingTarget)}</p>
    default <T> List<T> allAs(Class<T> type) {
        classCheck(type);
        List<T> found = new ArrayList<>();
        search(this, type, found);
        return found;
    }

    /// @param value the object being checked
    /// @param type the class to find
    /// @param found the list to add to when object matches with type
    private static <T> void search(Object value, Class<T> type, List<T> found) {
        if (type.isInstance(value)) {
            found.add(type.cast(value));
        }
        if (value instanceof ChangeInfo i) {
            for (Object component : Accessors.valuesOf(i)) {
                search(component, type, found);
            }
        } else if (value instanceof List<?> list) {
            for (Object o : list) search(o, type, found);
        } else if (value instanceof Optional<?> opt) {
            opt.ifPresent(o -> search(o, type, found));
        }
    }

    /// @return The first class of type which is present in {@code this}, or is {@code this}.
    /// If nothing is found, returns {@code Optional.empty()}.
    default <T> Optional<T> as(Class<T> type) {
        classCheck(type);
        return searchFirst(this, type);
    }

    /// @return true if {@code this} has, or is, type.
    default <T> boolean has(Class<T> type) {
        classCheck(type);
        return searchFirst(this, type).isPresent();
    }

    /// @param value the object being checked
    /// @param type the class to find
    private static <T> Optional<T> searchFirst(Object value, Class<T> type) {
        if (type.isInstance(value)) {
            return Optional.of(type.cast(value));
        } else if (value instanceof ChangeInfo i) {
            for (Object component : Accessors.valuesOf(i)) {
                Optional<T> found = searchFirst(component, type);
                if (found.isPresent()) return found;
            }
        } else if (value instanceof List<?> list) {
            for (Object o : list) {
                Optional<T> found = searchFirst(o, type);
                if (found.isPresent()) return found;
            }
        } else if (value instanceof Optional<?> opt) {
            if (opt.isPresent()) {
                return searchFirst(opt.get(), type);
            }
        }
        return Optional.empty();
    }

    /// Per-class cache of record accessor methods
    final class Accessors {
        private Accessors() { }
        private static final ClassValue<Method[]> CACHE = new ClassValue<>() {
            @Override protected Method[] computeValue(Class<?> type) {
                return Arrays.stream(type.getRecordComponents())
                    .map(RecordComponent::getAccessor)
                    .toArray(Method[]::new);
            }
        };

        /// Reads every component value of the given record, in declaration order.
        static Object[] valuesOf(ChangeInfo info) {
            Method[] accessors = CACHE.get(info.getClass());
            Object[] values = new Object[accessors.length];
            try {
                for (int i = 0; i < accessors.length; i++) {
                    values[i] = accessors[i].invoke(info);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("Could not read: " + info.getClass().getSimpleName(), e);
            }
            return values;
        }
    }

    // --- Unspecified ---
    record FailedUse() implements ChangeInfo { }
    static FailedUse FailedUse() {
        return new FailedUse(); }

    record NotUsed() implements ChangeInfo { }
    static NotUsed NotUsed() {
        return new NotUsed(); }

    record None() implements ChangeInfo { }
    static None None() {
        return new None(); }

    /// Use for recursive changes that do want choice resolution for the change.
    record getDifferentChoicesForRecursiveChange(Function<Chooseable.GameChoiceChange, ChangeInfo> toInfo) implements ChangeInfo { }
    static getDifferentChoicesForRecursiveChange getDifferentChoicesForRecursiveChange(Function<Chooseable.GameChoiceChange, ChangeInfo> toInfo) {
        return new getDifferentChoicesForRecursiveChange(toInfo); }
    static getDifferentChoicesForRecursiveChange getDifferentChoicesForRecursiveChange() {
        return new getDifferentChoicesForRecursiveChange(Chooseable.GameChoiceChange::info); }

    record Random() implements ChangeInfo { }
    static Random Random() {
        return new Random(); }

    record Secret() implements ChangeInfo { }
    static Secret Secret() {
        return new Secret(); }

    /// Changes the way {@link Chooseable.GameChoiceChange} checks for equality by allowing change with the same EqualsNum to also be legal,
    /// which would make them the "Same Change" and thus unable to be selected together.
    record EqualsNum(int num, ChangeInfo info) implements ChangeInfo { }
    static EqualsNum EqualsNum(int num, ChangeInfo info) {
        return new EqualsNum(num, info); }

    /// Changes the way {@link Chooseable.GameChoiceChange} checks for equality by setting this equal to any change for which
    /// {@code cannotBeSelectedWith} is true. This prevents the choice from being selected with the ChangeInfo this is true for.
    /// @param cannotBeSelectedWith Should probably also be true for self. However, it doesn't have to be.
    record EqualsExclusion(Predicate<ChangeInfo> cannotBeSelectedWith, ChangeInfo info) implements ChangeInfo { }
    static EqualsExclusion EqualsExclusion(Predicate<ChangeInfo> cannotBeSelectedWith, ChangeInfo info) {
        return new EqualsExclusion(cannotBeSelectedWith, info); }

    /// Limits which choices of the same change can be selected together, by the sum of every {@code amount} (e.g. the material they cost).
    /// Unlike {@link EqualsExclusion}, this depends on everything that's selected, rather than each pair.
    /// @param max The most that {@code amount} can total. It's the same for every choice of the change.
    record TotalAtMost(int amount, int max, ChangeInfo info) implements ChangeInfo { }
    static TotalAtMost TotalAtMost(int amount, int max, ChangeInfo info) {
        return new TotalAtMost(amount, max, info); }

    record EndLastResolution(ChangeInfo additionalInfo) implements ChangeInfo { }
    static EndLastResolution EndLastResolution(ChangeInfo additionalInfo) {
        return new EndLastResolution(additionalInfo); }

    // For a description of what the choice means
    record YesNo() implements ChangeInfo { }
    static YesNo YesNo() {
        return new YesNo(); }

    record KeepPlacing() implements ChangeInfo { }
    static KeepPlacing KeepPlacing() {
        return new KeepPlacing(); }

    record Side(SideID side) implements ChangeInfo { }
    static Side Side(SideID side) {
        return new Side(side); }

    // For additional information.
    record AndInfo(List<ChangeInfo> info, ChangeInfo payload) implements ChangeInfo {
        public AndInfo(ChangeInfo info, ChangeInfo payload) { this(List.of(info), payload); } }
    static AndInfo AndInfo(List<ChangeInfo> info, ChangeInfo payload) {
        return new AndInfo(info, payload); }
    static AndInfo AndInfo(ChangeInfo info, ChangeInfo payload) {
        return new AndInfo(info, payload); }

    /// Include this in a counter removal change to signify that the EventInfo should be "Loss" rather than "Removed"
    record CounterLoss() implements ChangeInfo { }
    static CounterLoss CounterLoss() {
        return new CounterLoss(); }

    /// Include in a damage change to signify that it's not affected by fortification counters.
    record FortificationImmune() implements ChangeInfo { }
    static FortificationImmune FortificationImmune() {
        return new FortificationImmune(); }

    /// Include to signify that the change is from the system.
    record System(ChangeInfo change) implements ChangeInfo { }
    static System System(ChangeInfo change) {
        return new System(change); }

    /// Include to not check the effect for legality when it resolves.
    /// This should only be used for SystemChange calling EffectRecursiveChange.
    record NoLegalityCheck(ChangeInfo change) implements ChangeInfo { }
    static NoLegalityCheck NoLegalityCheck(ChangeInfo change) {
        return new NoLegalityCheck(change); }

    /// For the setup "add to hand" change, include to signify this was from an add and material should be taken equal to the cost, later.
    record SetupDrawPaying() implements ChangeInfo { }
    static SetupDrawPaying SetupDrawPaying() {
        return new SetupDrawPaying(); }

    // --- EffectChange ---
    record Strength(int strength) implements ChangeInfo { }
    static Strength Strength(int strength) {
        return new Strength(strength); }

    record Nums(List<Integer> nums) implements ChangeInfo { }
    static Nums Nums(List<Integer> nums) {
        return new Nums(nums); }
    static Nums Nums(int min, int max) {
        return new Nums(VariableGameNum.getRange(min, max, i -> true)); }
    static Nums Nums(int min, int max, Predicate<Integer> valid) {
        return new Nums(VariableGameNum.getRange(min, max, valid)); }

    record Target(List<? extends LivingObject> targets) implements ChangeInfo {
        public Target(LivingObject target) { this(List.of(target)); }}
    static Target Target(LivingObject target) {
        return new Target(target); }
    static Target Targets(List<? extends LivingObject> targets) {
        return new Target(targets); }
    static Target DualTarget(LivingObject target1, LivingObject target2) {
        return new Target(List.of(target1, target2)); }

    record TargetEffect(TargetInstance target) implements ChangeInfo { }
    static TargetEffect TargetEffect(TargetInstance target) {
        return new TargetEffect(target); }

    record EffectReference(ImmutableEffectObject reference) implements ChangeInfo { }
    static EffectReference EffectReference(ImmutableEffectObject e) { return new EffectReference(e); }

    record EffectReferences(List<EffectReference> references) implements ChangeInfo { }
    static EffectReferences EffectReferences(List<EffectReference> e) { return new EffectReferences(e); }

    record ContinuousReference(ContinuousInstance reference) implements ChangeInfo { }
    static ContinuousReference ContinuousReference(ContinuousInstance e) {
        return new ContinuousReference(e); }

    record CardDefinitionReference(CardDefinition definition) implements ChangeInfo { }
    static CardDefinitionReference CardDefinitionReference(CardDefinition definition) {
        return new CardDefinitionReference(definition); }

    /// @param payload Other info used on targets.
    record OnTarget(Target target, ChangeInfo payload) implements ChangeInfo { }
    static OnTarget OnTarget(LivingObject target, ChangeInfo payload) {
        return new OnTarget(new Target(target), payload); }
    static OnTarget OnTarget(LivingObject target, int strength) {
        return new OnTarget(new Target(target), new Strength(strength)); }
    static OnTarget OnTargets(List<? extends LivingObject> targets, ChangeInfo payload) {
        return new OnTarget(new Target(targets), payload); }

    record ChangeTarget(TargetInstance toChange, ew.engine.board.Position newTarget, int newID) implements ChangeInfo { }
    static ChangeTarget ChangeTarget(TargetInstance toChange, TargetInstance reference) {
        return new ChangeTarget(toChange, reference.getTarget(), reference.getKnownTargetID()); }

    /// @param payload Any other info the continuous may use than their change targets.
    record ContinuousInfo(Optional<LivingObject> target, ChangeInfo payload) implements ChangeInfo { }
    static ContinuousInfo ContinuousInfo(LivingObject target, ChangeInfo additional) {
        return new ContinuousInfo(Optional.ofNullable(target), additional); }
    static ContinuousInfo ContinuousInfo(ChangeInfo additional) {
        return new ContinuousInfo(Optional.empty(), additional); }

    record StrengthInDirection(Strength strength, Direction direction) implements ChangeInfo { }
    static StrengthInDirection StrengthInDirection(int strength, Direction direction) {
        return new StrengthInDirection(new Strength(strength), direction);}

    record ReturnToHandInstead(CardInstance cardToReturn) implements ChangeInfo { }
    static ReturnToHandInstead ReturnToHandInstead(CardInstance cardToReturnInstead) {
        return new ReturnToHandInstead(cardToReturnInstead); }

    record Placement(CardInstance cardToPlace, ZoneInstance zonePlacedOn, int baseMaterial, int actualMaterial,
                     int materialIncrease, boolean shrouded, List<? extends LivingObject> usedCards) implements ChangeInfo { }
    static Placement Placement(CardInstance cardToBePlaced, ZoneInstance placeOn, int baseMaterial, int actualMaterial,
                               int materialIncrease, boolean shrouded, List<? extends LivingObject> usedCards) {
        return new Placement(cardToBePlaced, placeOn, baseMaterial, actualMaterial, materialIncrease, shrouded, usedCards); }

    record Name(String name) implements ChangeInfo { }
    static Name Name(String name) {
        return new Name(name); }

    record Position(ew.engine.board.Position position) implements ChangeInfo { }
    static Position Position(ew.engine.board.Position position) {
        return new Position(position); }

    // --- Declarations ---
    record DeclaredAttribute(List<CardAttribute> attributes) implements ChangeInfo { }
    static DeclaredAttribute DeclaredAttribute(List<CardAttribute> attributes) {
        return new DeclaredAttribute(attributes); }

    record DeclaredDirection(List<Direction> directions) implements ChangeInfo { }
    static DeclaredDirection DeclaredDirection(List<Direction> directions) {
        return new DeclaredDirection(directions); }

    record DeclaredZones(List<ZoneInstance> zones) implements ChangeInfo { }
    static DeclaredZones DeclaredZones(List<ZoneInstance> zones) {
        return new DeclaredZones(zones); }

    record DeclaredPile(List<Pile> piles) implements ChangeInfo { }
    static DeclaredPile DeclaredPile(List<Pile> piles) {
        return new DeclaredPile(piles); }

    record DeclaredName(List<String> names) implements ChangeInfo { }
    static DeclaredName DeclaredName(List<String> names) {
        return new DeclaredName(names); }

    record DeclaredNum(List<Integer> nums) implements ChangeInfo { }
    static DeclaredNum DeclaredNum(List<Integer> nums) {
        return new DeclaredNum(nums); }
}
