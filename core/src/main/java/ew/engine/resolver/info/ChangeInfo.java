package ew.engine.resolver.info;

import ew.engine.board.LivingObject;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.ImmutableEffectObject;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Class used to denote every bit of information needed to resolve effects. */
public sealed interface ChangeInfo {
    /// Throws if the class being checked for is EventInfo, in case I accidentally swap what I'm looking for.
    static <T> void classCheck(Class<T> check) { if (EventInfo.class.isAssignableFrom(check))
        throw new IllegalArgumentException("Cannot check EventInfo for ChangeInfo (" + check + ")"); }
    /// Checks every LivingObject field of {@code this} for the given target.
    default <T extends LivingObject> boolean hasTarget(Class<T> given, T l) {
        return this.allAs(given).stream().anyMatch(e -> e.getInstanceID() == l.getInstanceID());
    }
    /// Returns {@code this} strength, or if {@code this} doesn't have strength, returns 0.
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
        } else if (value instanceof ChangeInfo i) {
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
    record NotUsed() implements ChangeInfo { }
    record None() implements ChangeInfo { }
    record EndLastResolution(ChangeInfo additionalInfo) implements ChangeInfo { }

    // For choice names
    record YesNo() implements ChangeInfo { }
    record KeepPlacing() implements ChangeInfo { }

    // For additional information.
    record AndInfo(List<ChangeInfo> info, ChangeInfo payload) implements ChangeInfo {
        public AndInfo(ChangeInfo info, ChangeInfo payload) { this(List.of(info), payload); } }
    /// Include this in a counter removal change to signify that the EventInfo should be "Loss" rather than "Removed"
    record CounterLoss() implements ChangeInfo { }
    /// Include in a damage change to signify that it's not affected by fortification counters.
    record FortificationImmune() implements ChangeInfo { }
    /// Include to signify that the change is from the system.
    record System(ChangeInfo change) implements ChangeInfo { }

    // --- EffectChange ---
    record Strength(int strength) implements ChangeInfo { }
    record LivingTarget(LivingObject target) implements ChangeInfo { }
    record LivingTargets(List<LivingTarget> objects) implements ChangeInfo { }
    record CardTarget(CardInstance target) implements ChangeInfo { }
    record CardTargets(List<CardTarget> target) implements ChangeInfo { }
    record CommanderTarget(CommanderInstance target) implements ChangeInfo { }
    record CommanderTargets(List<CommanderTarget> target) implements ChangeInfo { }
    record ZoneTarget(ZoneInstance target) implements ChangeInfo { }
    record ZoneTargets(List<ZoneTarget> target) implements ChangeInfo { }
    record DualTarget(LivingObject target1, LivingObject target2) implements ChangeInfo { }
    record EffectReference(ImmutableEffectObject reference) implements ChangeInfo { }
    record ContinuousReference(ContinuousInstance reference) implements ChangeInfo { }
    /// @param payload Other info used on target.
    /// @param target Not null
    record OnTarget(LivingTarget target, ChangeInfo payload) implements ChangeInfo { }
    /// @param payload Other info used on targets.
    record OnTargets(LivingTargets targets, ChangeInfo payload) implements ChangeInfo { }
    /// @param payload Any other info the continuous may use than their change targets.
    record ContinuousInfo(Optional<LivingTarget> target, ChangeInfo payload) implements ChangeInfo { }
    record StrengthInDirection(Strength strength, Direction direction) implements ChangeInfo { }
    record ReturnToHandInstead(CardInstance cardToReturn) implements ChangeInfo { }
    record Placement(CardTarget cardToPlace, ZoneTarget zonePlacedOn, int baseMaterial, int actualMaterial,
                     int materialIncrease, LivingTargets usedCards) implements ChangeInfo { }
    record Name(String name) implements ChangeInfo { }
    record Position(ew.engine.board.Position position) implements ChangeInfo { }

    // --- Declarations ---
    record DeclaredAttribute(List<CardAttribute> attributes) implements ChangeInfo { }
    record DeclaredDirection(List<Direction> directions) implements ChangeInfo { }
    record DeclaredZones(List<ZoneInstance> zones) implements ChangeInfo { }
    record DeclaredPile(List<Pile> piles) implements ChangeInfo { }
    record DeclaredName(List<String> names) implements ChangeInfo { }
    record DeclaredNum(List<Integer> nums) implements ChangeInfo { }
}
