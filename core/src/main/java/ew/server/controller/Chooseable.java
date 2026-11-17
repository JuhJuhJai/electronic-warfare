package ew.server.controller;

import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.info.Info;

public sealed interface Chooseable {

    default Chooseable getThis() { return this; }

    record Num(int num) implements Chooseable { }

    /**
     * Class used to communicate choices to the commander. They can choose to use the effect on one of the options.
     *
     * @param info Holds possible target options for display. If null, the commander doesn't need to choose a target.
     */
    record GameChoice(EffectInstance effect, EventInfo info) implements Chooseable {

        public static GameChoice NOT_USED() {
            return new GameChoice(null, Info.notUsed());
        }

        public static GameChoice PASS() {
            return new GameChoice(null, Info.pass());
        }

        public static GameChoice FAILED_USE() { return new GameChoice(null, new EventInfo.FailedUse()); }

        public boolean equals(Object other) {
            if (!(other instanceof GameChoice(EffectInstance effect1, EventInfo options))) return false;
            return effect1 == effect && options == info;
        }
    }

    /** Class used to communicate the available options for the GameChoice they made */
    final class GameChoiceChange implements Chooseable {
        final ImmutableEffectChangeObject effect;
        ChangeInfo choiceInfo; // use changes based on the effect type of the EffectInstance. May be null.

        public ImmutableEffectChangeObject getChange() { return effect; }
        public ChangeInfo info() { return choiceInfo; }
        /// Adds System to choice info and returns itself.
        public GameChoiceChange toSystem() { choiceInfo = new ChangeInfo.System(choiceInfo); return this; }

        public GameChoiceChange(ImmutableEffectChangeObject effect, ChangeInfo choiceInfo) {
            this.effect = effect;
            this.choiceInfo = choiceInfo;
        }

        /// Chosen when the player using the change runs out of time to use it. Every choice has this as index 1.
        public static GameChoiceChange FAILED_USE() { return new GameChoiceChange(null, new ChangeInfo.FailedUse()); }
        public static GameChoiceChange NOT_USED() { return new GameChoiceChange(null, new ChangeInfo.NotUsed()); }
        public static GameChoiceChange OPTIONAL(EffectChangeInstance effect) { return new GameChoiceChange(effect, new ChangeInfo.YesNo()); }
        public static GameChoiceChange EFFECT_OPTIONAL() { return new GameChoiceChange(null, new ChangeInfo.EffectOptional()); }

        public boolean equals(Object other) {
            if (!(other instanceof GameChoiceChange o)) return false;
            return o.getChange() == effect && o.info() == choiceInfo;
        }
    }
}
