package ew.server.controller;

import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.*;
import ew.engine.cards.effects.Effect;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public sealed interface Chooseable {

    default Chooseable getThis() { return this; }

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
        /// Returns a new GameChoiceChange with System added to its info.
        public GameChoiceChange toSystem() { return new GameChoiceChange(change, ChangeInfo.System(info)); }

        public boolean equals(Object other) {
            if (!(other instanceof GameChoiceChange(ImmutableEffectChangeObject effect1, ChangeInfo i))) return false;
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
