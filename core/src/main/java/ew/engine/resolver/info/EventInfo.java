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

import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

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
        }
        if (value instanceof EventInfo i) {
            for (Object component : EventInfo.Accessors.valuesOf(i)) {
                search(component, type, found);
            }
        } else if (value instanceof List<?> list) {
            for (Object o : list) search(o, type, found);
        } else if (value instanceof Optional<?> opt) {
            opt.ifPresent(o -> search(o, type, found));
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
    private static <T> Optional<T> searchFirst(Object value, Class<T> type) {
        if (type.isInstance(value)) {
            return Optional.of(type.cast(value));
        } else if (value instanceof EventInfo i) {
            for (Object component : EventInfo.Accessors.valuesOf(i)) {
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
        static Object[] valuesOf(EventInfo info) {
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

    // --- Terminal Values Info ---
    record MaxResolutionReached(int resolutionNum) implements EventInfo { }
    static MaxResolutionReached maxResolutionReached(int maxResolutionNum) {
        return new MaxResolutionReached(maxResolutionNum); }

    record StartOfResolution() implements EventInfo { }
    static StartOfResolution startOfResolution() {
        return new StartOfResolution(); }

    record Surrendered(CommanderInstance surrendered) implements EventInfo { }
    static Surrendered surrendered(CommanderInstance surrendered) {
        return new Surrendered(surrendered); }

    record FailedUse() implements EventInfo { }
    static FailedUse failedUse() {
        return new FailedUse(); }

    record NotUsed() implements EventInfo { }
    static NotUsed notUsed() {
        return new NotUsed(); }

    record Pass() implements EventInfo { }
    static Pass pass() {
        return new Pass(); }

    record OptionalDeclined() implements EventInfo { }
    static OptionalDeclined optionalDeclined() {
        return new OptionalDeclined(); }

    // --- Used by the state to signify it's by game rules ---
    /// Use to signify that the continuous is still being checked for.
    record ContinuousActive(EventInfo continuous) implements EventInfo { }
    static ContinuousActive continuousActive(EventInfo continuous) {
        return new ContinuousActive(continuous); }

    record ShufflePile(Pile pile, List<CardInstance> newPositions) implements EventInfo { }
    static ShufflePile shufflePile(Pile pile, List<CardInstance> newPositions) {
        return new ShufflePile(pile, new ArrayList<>(newPositions)); }
    /// Must shuffle before calling this EventInfo.
    static ShufflePile shufflePile(Pile pile) {
        return new ShufflePile(pile, new ArrayList<>(pile.contents)); }

    record RetryForSetup() implements EventInfo { }
    static RetryForSetup retryForSetup() {
        return new RetryForSetup(); }

    /// @param fromMinimum {@code true} if the minimum collection amount is used rather than actual collection.
    record collectionGain(int oldBase, int newBase, int bonusCollection, int removedByFirstTurn, CommanderInstance gaining, boolean fromMinimum) implements EventInfo { }
    static collectionGain collectionGain(int oldBase, int newBase, int bonusCollection, int removedByFirstTurn, CommanderInstance gaining, boolean fromMinimum) {
        return new collectionGain(oldBase, newBase, bonusCollection, removedByFirstTurn, gaining, fromMinimum); }

    record setOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    static setOpportunity setOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) {
        return new setOpportunity(originalHolder, newHolder); }

    record flameHalved(LivingObject target) implements EventInfo { }
    static flameHalved flameHalved(LivingObject target) {
        return new flameHalved(target); }

    record etherealDouble(LivingObject target) implements EventInfo { }
    static etherealDouble etherealDouble(LivingObject target) {
        return new etherealDouble(target); }

    record etherealDisplace(CardInstance target) implements EventInfo { }
    static etherealDisplace etherealDisplace(CardInstance target) {
        return new etherealDisplace(target); }

    record systemDisplace(LivingObject target) implements EventInfo { }
    static systemDisplace systemDisplace(LivingObject target) {
        return new systemDisplace(target); }

    record frozenRemoval(LivingObject target) implements EventInfo { }
    static frozenRemoval frozenRemoval(LivingObject target) {
        return new frozenRemoval(target); }

    record etherealHalve(LivingObject target) implements EventInfo { }
    static etherealHalve etherealHalve(LivingObject target) {
        return new etherealHalve(target); }

    record aftermathDiscard(LivingObject target) implements EventInfo { }
    static aftermathDiscard aftermathDiscard(LivingObject target) {
        return new aftermathDiscard(target); }

    /// A card was removed from the game, such as a token leaving its board location.
    record removedFromGame(CardInstance target, Position oldPosition) implements EventInfo { }
    static removedFromGame removedFromGame(CardInstance target, Position oldPosition) {
        return new removedFromGame(target, oldPosition); }

    /// A card stopped riding, or being ridden.
    record dismount(CardInstance target) implements EventInfo { }
    static dismount dismount(CardInstance target) {
        return new dismount(target); }

    /// A card was destroyed because it couldn't legally be on its zone.
    record rideDestruction(CardInstance target) implements EventInfo { }
    static rideDestruction rideDestruction(CardInstance target) {
        return new rideDestruction(target); }

    record ClearJustHappened() implements EventInfo { }
    static ClearJustHappened clearJustHappened() {
        return new ClearJustHappened(); }

    record SwapFirstOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    static SwapFirstOpportunity swapFirstOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) {
        return new SwapFirstOpportunity(originalHolder, newHolder); }

    record SwapOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) implements EventInfo { }
    static SwapOpportunity swapOpportunity(CommanderInstance originalHolder, CommanderInstance newHolder) {
        return new SwapOpportunity(originalHolder, newHolder); }

    record SetFirstToPass(CommanderInstance firstToPass) implements EventInfo { }
    static SetFirstToPass setFirstToPass(CommanderInstance firstToPass) {
        return new SetFirstToPass(firstToPass); }

    record SetFirstLaneSelector(CommanderInstance selector) implements EventInfo { }
    static SetFirstLaneSelector setFirstLaneSelector(CommanderInstance selector) {
        return new SetFirstLaneSelector(selector); }

    record SetNewLaneSelector(CommanderInstance newHolder) implements EventInfo { }
    static SetNewLaneSelector setNewLaneSelector(CommanderInstance newHolder) {
        return new SetNewLaneSelector(newHolder); }

    record SetSelectedLane(int lane) implements EventInfo { }
    static SetSelectedLane setSelectedLane(int lane) {
        return new SetSelectedLane(lane); }

    // --- Event Info ---
    record None() implements EventInfo { }
    static None none() { return new None(); }

    record AndInfo(List<EventInfo> additional, EventInfo payload) implements EventInfo {
        public AndInfo(EventInfo additional, EventInfo payload) { this(List.of(additional), payload); } }
    static AndInfo andInfo(List<EventInfo> info, EventInfo payload) {
        return new AndInfo(info, payload); }
    static AndInfo andInfo(EventInfo info, EventInfo payload) {
        return new AndInfo(info, payload); }

    record Strength(int strength) implements EventInfo { }
    static Strength strength(int strength) {
        return new Strength(strength); }

    record OnTarget(LivingObject target, EventInfo payload) implements EventInfo { }
    static OnTarget onTarget(LivingObject target, EventInfo effect) {
        return new OnTarget(target, effect); }
    /// Returns this as an {@code OnTarget} with the target.
    default EventInfo addTarget(LivingObject target) { return onTarget(target, this); }

    record Target(List<LivingObject> targets) implements EventInfo {
        public Target(LivingObject target) { this(List.of(target)); }}
    static Target target(LivingObject target) {
        return new Target(target); } // Doesn't need alternatives for LivingObject extension since they're converted to ID anyways.
    static Target targets(List<LivingObject> targets) {
        return new Target(targets); }

    record EffectReference(ImmutableEffectObject reference) implements EventInfo { }
    static EffectReference effectReference(ImmutableEffectObject reference) {
        return new EffectReference(reference); }

    record CounterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) implements EventInfo { }
    static CounterGain counterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) {
        return new CounterGain(type, originalNumOfCounter, newNumOfCounter); }

    /// @param loss true if this is a "loss" by a rule (e.g. destroyed, etc.), false if this was a willing removal.
    record CounterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) implements EventInfo { }
    static CounterRemoved counterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) {
        return new CounterRemoved(type, originalNumOfCounter, newNumOfCounter, loss); }

    record MaterialGain(int originalMaterial, int materialGain, int newMaterial) implements EventInfo { }
    static MaterialGain materialGain(int commanderOriginal, int commanderGain, int commanderNew) {
        return new MaterialGain(commanderOriginal, commanderGain, commanderNew); }

    record MaterialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) implements EventInfo { }
    static MaterialPay materialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) {
        return new MaterialPay(originalMaterial, materialOriginallyPaid, materialActuallyPaid, remainingMaterial); }

    record Damage(int startingDamage, int damage, int newHealth, int damageReduced) implements EventInfo { }
    static Damage damage(int startingDamage, int damage, int newHealth, int fortificationReduction) {
        return new Damage(startingDamage, damage, newHealth, fortificationReduction); }

    record HalveHealth(LivingObject target, int originalHealth, int newHealth, boolean roundedUp) implements EventInfo { }
    static HalveHealth halveHealth(LivingObject target, int originalHealth, int newHealth, boolean roundedUp) {
        return new HalveHealth(target, originalHealth, newHealth, roundedUp); }

    record SetHealth(LivingObject target, int originalHealth, int setHealth) implements EventInfo { }
    static SetHealth setHealth(LivingObject target, int originalHealth, int newHealth) {
        return new SetHealth(target, originalHealth, newHealth); }

    record Destroy(LivingObject destroyed, int healthRemaining) implements EventInfo { }
    static Destroy destroy(LivingObject destroyed, int remainingHealth) {
        return new Destroy(destroyed, remainingHealth); }

    record Restoration(int startingRestoration, int restoration, int newHealth, int infectionReduction) implements EventInfo { }
    static Restoration restoration(int startingRestoration, int restoration, int newHealth, int infectionReduction) {
        return new Restoration(startingRestoration, restoration, newHealth, infectionReduction); }

    record SuccessfulPlacement(CardInstance cardPlaced, ZoneInstance zonePlacedOn, boolean shrouded, List<? extends LivingObject> usedThings) implements EventInfo { }
    static SuccessfulPlacement placement(CardInstance cardPlaced, ZoneInstance zonePlacedOn, boolean shrouded, List<? extends LivingObject> usedCards) {
        return new SuccessfulPlacement(cardPlaced, zonePlacedOn, shrouded, usedCards); }

    record Shroud(CardInstance target) implements EventInfo { }
    static Shroud shroud(CardInstance target) {
        return new Shroud(target); }

    record Unshroud(CardInstance target) implements EventInfo { }
    static Unshroud unshroud(CardInstance target) {
        return new Unshroud(target); }

    record RemoveDuration(ContinuousInstance duration) implements EventInfo { }
    static RemoveDuration removeDuration(ContinuousInstance duration) {
        return new RemoveDuration(duration); }

    record TickDuration(ContinuousInstance duration, int oldTickNum, int newTickNum) implements EventInfo { }
    static TickDuration tickDuration(ContinuousInstance duration, int oldTickNum, int newTickNum) {
        return new TickDuration(duration, oldTickNum, newTickNum); }

    record NewMainTiming(MainTimingPoint timing) implements EventInfo { }
    static NewMainTiming newMainTiming(MainTimingPoint timing) {
        return new NewMainTiming(timing); }

    record NewSubTiming(SubTimingPoint timing) implements EventInfo { }
    static NewSubTiming newSubTiming(SubTimingPoint timing) {
        return new NewSubTiming(timing); }

    record MoveCard(CardInstance moved, Position oldPosition, Position newPosition, Position undisplacementPosition, int newPriority) implements EventInfo { }
    /// @param undisplacementPosition Should be the same as newPosition, unless this change has a duration.
    static MoveCard moveCard(CardInstance moved, Position oldPosition, Position newPosition, Position undisplacementPosition, int newPriority) {
        return new MoveCard(moved, oldPosition, newPosition, undisplacementPosition, newPriority); }

    record FailedMove(CardInstance moved, Position attempted) implements EventInfo { }
    static FailedMove failedMove(CardInstance moved, Position attempted) {
        return new FailedMove(moved, attempted); }

    record Swap(CardInstance oneMoved, CardInstance oneRider, CardInstance twoMoved, CardInstance twoRider, Position oneMovedTo, Position twoMovedTo) implements EventInfo { }
    static Swap swap(CardInstance oneMoved, CardInstance oneRider, CardInstance twoMoved, CardInstance twoRider, Position oneMovedTo, Position twoMovedTo) {
        return new Swap(oneMoved, oneRider, twoMoved, twoRider, oneMovedTo, twoMovedTo); }

    record FailedSwap(CardInstance oneNotMoved, CardInstance twoNotMoved) implements EventInfo { }
    static FailedSwap FailedSwap(CardInstance oneNotMoved, CardInstance twoNotMoved) {
        return new FailedSwap(oneNotMoved, twoNotMoved); }

    record Warp(CardInstance warped, CardInstance warpedRider, Position from, Position to) implements EventInfo { }
    static Warp warp(CardInstance warped, CardInstance warpedRider, Position from, Position to) {
        return new Warp(warped, warpedRider, from, to); }

    record FailedWarp(CardInstance notWarped, Position notWarpedTo) implements EventInfo { }
    static FailedWarp FailedWarp(CardInstance notWarped, Position notWarpedTo) {
        return new FailedWarp(notWarped, notWarpedTo); }

    record ChangeTarget(LivingObject target, TargetInstance changed, Position before, Position after, int IDBefore, int IDAfter) implements EventInfo { }
    static ChangeTarget changeTarget(LivingObject target, TargetInstance changed, Position before, Position after, int IDBefore, int IDAfter) {
        return new ChangeTarget(target, changed, before, after, IDBefore, IDAfter); }

    record Negate(LivingObject target) implements EventInfo { }
    static Negate negate(LivingObject target) {
        return new Negate(target); }

    record Ride(CardInstance rider, CardInstance rode, boolean successful) implements EventInfo { }
    static Ride ride(CardInstance rider, CardInstance rode, boolean successful) {
        return new Ride(rider, rode, successful); }

    // --- Declarations ---
    record Choice(List<Integer> choice) implements EventInfo { }
    static Choice choice(List<Integer> choice) {
        return new Choice(choice); }

    record DeclaredAttribute(List<CardAttribute> attributes) implements EventInfo { }
    static DeclaredAttribute declaredAttribute(List<CardAttribute> attributes) {
        return new DeclaredAttribute(attributes); }

    record DeclaredDirection(List<Direction> directions) implements EventInfo { }
    static DeclaredDirection declaredDirection(List<Direction> directions) {
        return new DeclaredDirection(directions); }

    record DeclaredZones(List<ZoneInstance> zones) implements EventInfo { }
    static DeclaredZones declaredZones(List<ZoneInstance> zones) {
        return new DeclaredZones(zones); }

    record DeclaredPile(List<Pile> piles) implements EventInfo { }
    static DeclaredPile declaredPile(List<Pile> piles) {
        return new DeclaredPile(piles); }

    record DeclaredName(List<String> names) implements EventInfo { }
    static DeclaredName declaredName(List<String> names) {
        return new DeclaredName(names); }

    record DeclaredNum(List<Integer> nums) implements EventInfo { }
    static DeclaredNum declaredNum(List<Integer> nums) {
        return new DeclaredNum(nums); }

    // --- Continuous ---
    record AddSiGNLCountersAtEndResolution(CommanderInstance user, int strength) implements EventInfo { }
    static AddSiGNLCountersAtEndResolution addSiGNLCountersAtEndResolution(CommanderInstance user, int strength) {
        return new AddSiGNLCountersAtEndResolution(user, strength); }

    record NoShuffleAfterExcavation(CommanderInstance user) implements EventInfo { }
    static NoShuffleAfterExcavation noShuffleAfterExcavation(CommanderInstance user) {
        return new NoShuffleAfterExcavation(user); }

    record PreventedShuffleByContinuous(CommanderInstance prevented) implements EventInfo { }
    static PreventedShuffleByContinuous preventedShuffleByContinuous(CommanderInstance prevented) {
        return new PreventedShuffleByContinuous(prevented); }

    record IncreaseDamage(int oldDamage, int newDamage, EffectReference target) implements EventInfo { }
    static IncreaseDamage increaseDamage(int oldDamage, int newDamage, EffectReference target) {
        return new IncreaseDamage(oldDamage, newDamage, target); }

    record ReplaceEffect(EffectObject replaced, EffectObject newEffect) implements EventInfo { }
    static ReplaceEffect replaceEffect(EffectObject replaced, EffectObject newEffect) {
        return new ReplaceEffect(replaced, newEffect); }

    // --- Display ---
    /// Used for GameChoice selection to give the player what the cost target and effect target are,
    /// as well as additional information of the EffectInstance.
    record EffectInfo(List<LivingObject> costTarget, List<LivingObject> effectTarget, EventInfo other) implements EventInfo { }
    static EffectInfo effectInfo(List<LivingObject> costTarget, List<LivingObject> effectTarget, EventInfo other) {
        return new EffectInfo(costTarget, effectTarget, other); }

    record IsSecret(boolean secret) implements EventInfo { }
    static IsSecret isSecret(boolean secret) {
        return new IsSecret(secret); }
    default EventInfo addSecret(ChangeInfo possiblySecret) { return andInfo(isSecret(possiblySecret.has(ChangeInfo.Secret.class)), this); }

    /// @param random being {@code true} means that the effect was chosen randomly.
    /// @apiNote Since effects can make random things not random, the effect change type cannot be fully relied on.
    record IsRandom(boolean random) implements EventInfo { }
    static IsRandom isRandom(boolean random) {
        return new IsRandom(random); }
    /// Use to add {@link EventInfo#isRandom(boolean)} to EventInfo which could be random, for display.
    default EventInfo addRandom(ChangeInfo possiblyRandom) { return andInfo(isRandom(possiblyRandom.has(ChangeInfo.Random.class)), this); }

    /// @param good being {@code true} causes the effect to display as green to the user, while {@code false} causes it to display as red.
    record Identifier(boolean good) implements EventInfo { }
    static Identifier identifier(boolean good) {
        return new Identifier(good); }
    default EventInfo addIdentifier(boolean good) { return andInfo(identifier(good), this); }

    /// @param unaffected being true Causes the effect to display as nothing happening or being "blocked".
    record Unaffected(boolean unaffected) implements EventInfo { }
    static Unaffected unaffected(boolean unaffected) {
        return new Unaffected(unaffected); }
    default EventInfo addUnaffected(boolean unaffected) { return andInfo(unaffected(unaffected), this); }

}
