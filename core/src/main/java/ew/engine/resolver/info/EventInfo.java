package ew.engine.resolver.info;

import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.*;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

/** Class used to denote every bit of information needed to display effects. */
public sealed interface EventInfo {
    // Still has the searching methods because effects may look at the log.
    /// Throws if the class being checked for is ChangeInfo, in case I accidentally swap what I'm looking for.
    private static <T> void classCheck(Class<T> check) {if (ChangeInfo.class.isAssignableFrom(check))
        throw new IllegalArgumentException("Cannot check EventInfo for ChangeInfo (" + check + ")"); }
    /// Returns whether there is any {@code LivingObject} in {@code this} equal to {@code target}.
    default boolean hasTarget(LivingObject target) { return allAs(LivingObject.class).contains(target); }

    /// @return All given which are of {@code type} present in {@code this}, including {@code this}.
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
            try {
                for (RecordComponent rc : i.getClass().getRecordComponents()) {
                    search(rc.getAccessor().invoke(i), type, found);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("Could not read: " + i.getClass().getSimpleName(), e);
            }
        } else if (value instanceof List<?> i) {
            for (Object o : i) {
                search(o, type, found);
            }
        }
    }

    /// @return The first class which is present in {@code this}, or is {@code this}.
    /// If nothing is found, returns {@code Optional.empty()}.
    default <T> java.util.Optional<T> as(Class<T> type) {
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
    private static <T> java.util.Optional<T> searchFirst(Object value, Class<T> type) {
        if (type.isInstance(value)) {
            return java.util.Optional.of(type.cast(value));
        } else if (value instanceof ChangeInfo i) {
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

    // --- Terminal Values Info ---
    record MaxResolutionReached(int resolutionNum) implements EventInfo { }
    record StartOfResolution() implements EventInfo { }
    record FailedUse() implements EventInfo { }
    record NotUsed() implements EventInfo { }
    record Pass() implements EventInfo { }
    record OptionalDeclined() implements EventInfo { }

    // --- Used by the state to signify it's by game rules ---
    /// Use to signify that the continuous is still being checked for.
    record continuousActive(EventInfo continuous) implements EventInfo { }
    record shuffleDeck(CommanderInstance target, List<CardInstance> newPositions) implements EventInfo { }
    record shuffleHand(CommanderInstance target, List<CardInstance> newPositions) implements EventInfo { }
    record collectionGain(CommanderInstance target) implements EventInfo { }
    record setOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    record flameHalved(LivingObject target) implements EventInfo { }
    record etherealDouble(LivingObject target) implements EventInfo { }
    record etherealDisplace(CardInstance target) implements EventInfo { }
    record systemDisplace(LivingObject target) implements EventInfo { }
    record frozenRemoval(LivingObject target) implements EventInfo { }
    record etherealHalve(LivingObject target) implements EventInfo { }
    record aftermathDiscard(LivingObject target) implements EventInfo { }

    record ClearJustHappened() implements EventInfo { }
    record SwapFirstOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    record SwapOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    record SetFirstToPass(CommanderInstance firstToPass) implements EventInfo { }

    record SetFirstLaneSelector(CommanderInstance selector) implements EventInfo { }
    record SetNewLaneSelector(CommanderInstance newHolder) implements EventInfo { }
    record SetSelectedLane(int lane) implements EventInfo { }

    // --- Event Info ---
    record None() implements EventInfo { }
    record AndInfo(List<EventInfo> additional, EventInfo payload) implements EventInfo {
        public AndInfo(EventInfo additional, EventInfo payload) { this(List.of(additional), payload); } }
    record Strength(int strength) implements EventInfo { }
    record OnTarget(LivingObject target, EventInfo payload) implements EventInfo { }
    record Target(List<LivingObject> targets) implements EventInfo {
        public Target(LivingObject target) { this(List.of(target)); }}
    record EffectReference(ImmutableEffectObject reference) implements EventInfo { }
    record CounterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) implements EventInfo { }
    /// @param loss true if this is a "loss" by a rule (e.g. destroyed, etc.), false if this was a willing removal.
    record CounterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) implements EventInfo { }
    record MaterialGain(int originalMaterial, int materialGain, int newMaterial) implements EventInfo { }
    record MaterialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) implements EventInfo { }
    record Drawn(CommanderInstance drawnFor, CardInstance cardDrawn, boolean removedFromGame) implements EventInfo { }
    record Draws(List<Drawn> drawn) implements EventInfo { }
    record Damage(int startingDamage, int damage, int newHealth, int damageReduced) implements EventInfo { }
    record Destroy(LivingObject destroyed, int healthRemaining) implements EventInfo { }
    record Restoration(int startingRestoration, int restoration, int newHealth, int infectionReduction) implements EventInfo { }
    record SuccessfulPlacement(CardInstance cardPlaced, ZoneInstance zonePlacedOn, List<? extends LivingObject> usedThings) implements EventInfo { }
    record Unshroud(CardInstance target, boolean shroudedBefore, boolean shroudedAfter) implements EventInfo { }
    record RemoveDuration(ContinuousInstance duration) implements EventInfo { }
    record TickDuration(ContinuousInstance duration, int oldTickNum, int newTickNum) implements EventInfo { }
    record NewMainTiming(MainTimingPoint timing) implements EventInfo { }
    record NewSubTiming(SubTimingPoint timing) implements EventInfo { }
    record MoveCard(CardInstance moved, Position oldPosition, Position newPosition, Position undisplacementPosition) implements EventInfo { }
    record HalveHealth(LivingObject target, int originalHealth, int newHealth, boolean roundedUp) implements EventInfo { }
    record AddSiGNLCountersAtEndResolution(CommanderInstance user, int strength) implements EventInfo { }
    record NoShuffleAfterExcavation(CommanderInstance user) implements EventInfo { }
    record PreventedShuffleByContinuous(CommanderInstance prevented) implements EventInfo { }

    // --- Declarations ---
    record DeclaredAttribute(List<CardAttribute> attributes) implements EventInfo { }
    record DeclaredDirection(List<Direction> directions) implements EventInfo { }
    record DeclaredZones(List<ZoneInstance> zones) implements EventInfo { }
    record DeclaredPile(List<Pile> piles) implements EventInfo { }
    record DeclaredName(List<String> names) implements EventInfo { }
    record DeclaredNum(List<Integer> nums) implements EventInfo { }

    // --- Display ---
    record EffectInfo(List<LivingObject> costTarget, List<LivingObject> effectTarget, EventInfo other) implements EventInfo { }
    /// @param good being {@code true} causes the effect to display as green to the user, while {@code false} causes it to display as red.
    record Identifier(boolean good) implements EventInfo { }
}
