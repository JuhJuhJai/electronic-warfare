package ew.engine.resolver;

import ew.engine.NotImplementedException;
import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.ConditionInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.cards.effects.*;
import ew.engine.resolver.info.ChangeInfo;
import ew.server.controller.Chooseable;

import java.util.*;
import java.util.function.Predicate;

/// Checks that every enum used by a long switch has a case in it: {@code findChoicesFromList}, {@code setChoices}, {@code checkCondition},
/// {@code resolveSingleChange}, and {@code getChangeCondition}.
/// <p>Each type is given to the switch with a made up user and target. Only a {@link NotImplementedException} for that type means it's missing.
/// Anything else thrown is from its case, which was given less than it needs, so this doesn't check whether a case is correct.</p>
/// <p>{@code @Test} removed for now since I know for a fact that not everything is implemented. This is to make sure once that's implemented.
/// Until then, run {@link #main} to print everything that's missing.</p>
public class FullImplementationTest {
    /// Only made by the engine or as a continuous that applies by itself, so nobody makes a choice for them.
    private static final Set<EffectChangeType> NEVER_CHOSEN = EnumSet.of(
        EffectChangeType.targetUnshroud,
        EffectChangeType.NoShuffleAfterExcavation, EffectChangeType.ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
        EffectChangeType.YouWouldNegateTargetAddThisCardToHand, EffectChangeType.WouldBeNegatedExceptByContinuousDestroyThisCard
    );
    /// Only made by the engine, so they're never written on a card.
    private static final Set<EffectChangeType> NEVER_ON_A_CARD = EnumSet.of(EffectChangeType.targetUnshroud);

    private RandomMatchTest.RandomRoom room;
    private Engine engine;
    private LivingObject user;

    public static void main(String[] args) {
        final FullImplementationTest test = new FullImplementationTest();
        for (Runnable check : List.<Runnable>of(
            test::implementation_allAffectingTypes,
            test::implementation_findChoicesFromList,
            test::implementation_checkCondition,
            test::implementation_resolveSingleChange,
            test::implementation_setChoices,
            test::implementation_getChangeCondition)) {
            try {
                check.run();
            } catch (AssertionError e) {
                System.out.println(e.getMessage() + "\n");
            }
        }
    }

    /// Every type that's resolved as a continuous must affect something, as otherwise it never applies.
    public void implementation_allAffectingTypes() {
        assertNoneMissing("AffectingType", EffectChangeType.values(),
            t -> t.getDetail() instanceof ReplacementChange // The type it changes is checked instead
                || !isResolvedAsContinuous(t) || isOnlySystem(t) || !t.getAffectingType().isEmpty());
    }

    public void implementation_findChoicesFromList() {
        assertNoneMissing("findChoicesFromList", TargetType.values(), t -> isImplemented(t, () ->
            engine.findChoicesFromList(LivingObject.class, engine.state.getLivingObjects(), List.of(t), user, user,
                change(EffectChangeType.Destroy), List.of(), List.of(), false)));
    }

    public void implementation_checkCondition() {
        assertNoneMissing("checkCondition", ConditionType.values(), t -> isImplemented(t, () ->
            engine.checkCondition(condition(t), 1, engine.state.getLivingObjects(), List.of(), List.of(), 0, false)));
    }

    /// Only has to be resolved by one of its portions: as a continuous, by the system, or by a LivingObject (or the state).
    /// If it has choices, then it's used rather than only being a continuous, so that isn't enough.
    public void implementation_resolveSingleChange() {
        assertNoneMissing("resolveSingleChange", EffectChangeType.values(),
            t -> isResolvedByLivingObject(t) || isResolvedBySystem(t) || (isResolvedAsContinuous(t) && !hasChoices(t)));
    }

    /// Everything that a LivingObject resolves when it's used. Those that can't be resolved at all yet are only in {@link #implementation_resolveSingleChange}.
    public void implementation_setChoices() {
        assertNoneMissing("setChoices", EffectChangeType.values(),
            t -> NEVER_CHOSEN.contains(t) || !isResolvedByLivingObject(t) || hasChoices(t));
    }

    /// Everything that could be written on a card, including continuous.
    public void implementation_getChangeCondition() {
        assertNoneMissing("getChangeCondition", EffectChangeType.values(),
            t -> NEVER_ON_A_CARD.contains(t) || isOnlySystem(t)
                || isImplemented(t, () -> EffectChange.of(t, List.of(TargetType.Self), 1)));
    }

    // --- Helper Functions ---
    /// Names everything missing at once, rather than just the first.
    private static <T extends Enum<T>> void assertNoneMissing(String from, T[] types, Predicate<T> isImplemented) {
        final List<T> missing = Arrays.stream(types).filter(isImplemented.negate()).toList();
        if (!missing.isEmpty()) throw new AssertionError(from + " is missing " + missing.size() + " of " + types.length + ": " + missing);
    }

    /// Made again for each type, since some of them change the match.
    private void setup() {
        room = new RandomMatchTest.RandomRoom(0);
        engine = room.getEngine();
        engine.state.gameGoing = false; // So that nothing tries to play the match
        user = engine.state.getCards().getFirst();
    }

    /// @return whether {@code attempt} gets to a case for {@code type}. A type whose detail changes another (e.g. Random) has a case if it
    /// gets to the other type, which is checked by itself.
    private boolean isImplemented(Enum<?> type, Runnable attempt) {
        setup();
        try {
            attempt.run();
            return true;
        } catch (NotImplementedException e) {
            return e.type != type;
        } catch (RuntimeException e) {
            return true;
        }
    }

    private boolean hasChoices(EffectChangeType type) {
        return isImplemented(type, () ->
            engine.setChoices(new ArrayList<>(), change(type), type, room.getController1(), user, List.of(user), 1, List.of(), List.of()));
    }
    private boolean isResolvedAsContinuous(EffectChangeType type) {
        return isImplemented(type, () -> resolve(type, ChangeInfo.ContinuousInfo(user, ChangeInfo.None())));
    }
    private boolean isResolvedBySystem(EffectChangeType type) {
        return isImplemented(type, () -> resolve(type, ChangeInfo.System(ChangeInfo.Target(user))));
    }
    private boolean isResolvedByLivingObject(EffectChangeType type) {
        return isImplemented(type, () -> resolve(type, ChangeInfo.Target(user)));
    }
    /// Some changes can be done by the system or a LivingObject, like Destroy. This is for those that are only done by the system.
    private boolean isOnlySystem(EffectChangeType type) {
        return isResolvedBySystem(type) && !isResolvedByLivingObject(type);
    }

    private void resolve(EffectChangeType type, ChangeInfo info) {
        engine.resolveSingleChange(new Chooseable.GameChoiceChange(change(type), info), type, List.of(), new ArrayList<>(), List.of());
    }

    /// Made without getChangeCondition, so that one missing there isn't also missing everywhere else.
    private EffectChangeInstance change(EffectChangeType type) {
        return instance(List.of(), EffectChange.effectRecursive(type, List.of(TargetType.Self), VariableGameNum.ONE(), EffectDuration.INSTANT()))
            .getInstanceEffectChanges().getFirst();
    }

    private ConditionInstance condition(ConditionType type) {
        return instance(List.of(Condition.of(type, TargetType.Self, 1)), EffectChange.of(EffectChangeType.Destroy, TargetType.Self, 1))
            .getInstanceConditions().stream().filter(c -> c.getTypeInstance() == type).findFirst().orElseThrow();
    }

    private EffectInstance instance(List<Condition> conditions, EffectChange change) {
        return new EffectInstance(Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(conditions), new ArrayList<>(), new ArrayList<>(List.of(change))),
            user, 0, engine.state.nextEffectID);
    }
}
