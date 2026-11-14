package ew.engine.resolver.log;

import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.info.Info;

/** Class used to communicate choices to the commander. They can choose to use the effect on one of the options.  */
public class GameChoice {
    final EffectInstance effect;
    final EventInfo givenOptions; // Holds possible target options for display. If null, the commander doesn't need to choose a target.

    public EffectInstance getEffect() { return effect; }
    public EventInfo getGivenOptions() { return givenOptions; }

    public GameChoice(EffectInstance effect, EventInfo givenOptions) {
        this.effect = effect;
        this.givenOptions = givenOptions;
    }

    public static GameChoice NOT_USED() { return new GameChoice(null, Info.notUsed()); }
    public static GameChoice PASS() { return new GameChoice(null, Info.pass())); }

    public boolean equals(Object other) {
        if (!(other instanceof GameChoice o)) return false;
        return o.getEffect() == effect && o.getInitialOptions() == initialOptions;
    }
}
