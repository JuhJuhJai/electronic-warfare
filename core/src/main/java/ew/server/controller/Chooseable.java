package ew.server.controller;

import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.*;
import ew.engine.cards.effects.Effect;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public sealed interface Chooseable {

    default Chooseable getThis() { return this; }

    /**
     * What can't be chosen more than once across the choices of one selection, or {@code null} if it can be.
     * <p>Num: the option itself (equals is by identity), so two choices cannot be selected together only if
     * they are the same Num reference.
     * <p>GameChoice: its effect's ID, so an action and its empty action count as the same choice.
     * <p>GameChoiceChange: the option itself (equals is by identity). So two choices only exclude each other's options
     * when they're given the same option objects, which is how a selection asks for unique choices.
     * Options can also exclude others with EqualsNum and EqualsExclusion (see {@link #isSame}), and be limited together by TotalAtMost.
     */
    default Object uniquenessKey() {
        return switch (this) {
            case Num n -> n.num;
            case GameChoice g -> g.effect() == null ? g : (Object) g.effect().getEffectID();
            case GameChoiceChange g -> g;
        };
    }

    /// @return true if nothing in {@code chosen} was chosen more than once. (See {@link #uniquenessKey()})
    static boolean isUnique(List<? extends Chooseable> chosen) {
        final Set<Object> seen = new HashSet<>();
        final List<GameChoiceChange> changes = new ArrayList<>();
        for (Chooseable choice : chosen) {
            if (choice instanceof GameChoiceChange change) {
                // Compared to each, since a HashSet only finds equal options that also have the same hash.
                for (GameChoiceChange other : changes) if (isSame(change, other)) return false;
                changes.add(change);
                // Every choice of the change that's selected, including this one, can't total too much.
                final var limit = change.info().as(ChangeInfo.TotalAtMost.class);
                if (limit.isPresent() && limit.get().max() < changes.stream().filter(c -> c.change() == change.change())
                    .flatMap(c -> c.info().as(ChangeInfo.TotalAtMost.class).stream()).mapToInt(ChangeInfo.TotalAtMost::amount).sum()) return false;
                continue;
            }
            final Object key = choice.uniquenessKey();
            if (key != null && !seen.add(key)) return false;
        }
        return true;
    }

    /// @return true if the two can't be selected together. Either one may exclude the other.
    static boolean isSame(GameChoiceChange one, GameChoiceChange two) { return one.equals(two) || two.equals(one); }

    /**
     * Class used to communicate available numbers to the player.
     * @param num represents which number is available.
     */
    record Num(int num) implements Chooseable { }

    /**
     * Class used to communicate choices to the player. They can choose to use the change on one of the options.
     * @param info Holds possible target options for display. If null, the commander doesn't need to choose a target.
     *             Should be converted into an EventInfoRecord
     */
    record GameChoice(EffectInstance effect, EventInfo info) implements Chooseable {
        public boolean equals(Object other) {
            if (!(other instanceof GameChoice(EffectInstance effect1, EventInfo options))) return false;
            return effect1 == effect && options == info;
        }

        /// Creates a new Pass EffectInstance for the choice, so that the {@code pass} Effect is never added to the commander, which could make it illegal.
        public static GameChoice PASS(CommanderInstance from, AtomicInteger nextEffectID) {
            return new GameChoice(new EffectInstance(Effect.PASS(), from, 0, nextEffectID),
                EventInfo.andInfo(EventInfo.target(from),
                    EventInfo.pass()));
        }

        // --- Terminal Values ---
        public static GameChoice NOT_USED(Chooseable.GameChoice from) {
            return new GameChoice(null,
                EventInfo.andInfo(EventInfo.effectReference(from.effect),
                    EventInfo.notUsed()));
        }

        public static GameChoice FAILED_USE() {
            return new GameChoice(null, EventInfo.failedUse());
        }

        public static GameChoice OPTIONAL_DECLINED(CommanderInstance from) {
            return new GameChoice(null,
                EventInfo.andInfo(EventInfo.target(from),
                    EventInfo.optionalDeclined()));
        }
    }


    /** Class used to communicate the available options for the GameChoice they made.
     * @param change the actual change this represents
     * @param info communicates the differences between each available GameChoiceChange to choose from. */
    record GameChoiceChange(ImmutableEffectChangeObject change, ChangeInfo info) implements Chooseable {
        public boolean equals(Object other) {
            if (!(other instanceof GameChoiceChange(ImmutableEffectChangeObject effect1, ChangeInfo i))) return false;
            if (info.has(ChangeInfo.EqualsExclusion.class)) {
                if (info.as(ChangeInfo.EqualsExclusion.class).orElseThrow().cannotBeSelectedWith()
                    .test(((GameChoiceChange) other).info)) {
                    return true;
                }
            }
            if (info.has(ChangeInfo.EqualsNum.class) && i.has(ChangeInfo.EqualsNum.class)) {
                return info.as(ChangeInfo.EqualsNum.class).orElseThrow().num()
                    == i.as(ChangeInfo.EqualsNum.class).orElseThrow().num();
            }
            return effect1 == change && i == info;
        }

        // --- Terminal Values ---
        /// Chosen when the player using the change runs out of time to use it.
        public static GameChoiceChange FAILED_USE(ImmutableEffectObject from) {
            return new GameChoiceChange(null, ChangeInfo.AndInfo(ChangeInfo.EffectReference(from), ChangeInfo.FailedUse())); }

        public static GameChoiceChange NOT_USED(ImmutableEffectObject from) {
            return new GameChoiceChange(null, ChangeInfo.AndInfo(ChangeInfo.EffectReference(from), ChangeInfo.NotUsed())); }

        public static GameChoiceChange OPTIONAL(EffectChangeInstance effect) {
            return new GameChoiceChange(effect, ChangeInfo.YesNo()); }
    }
}
