package ew.engine.resolver.log;

import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.Info;

/** Class used to communicate the available options for the GameChoice they made */
public class GameChoiceChange {
    final ImmutableEffectChangeObject effect;
    ChangeInfo choiceInfo; // use changes based on the effect type of the EffectInstance. May be null.

    public ImmutableEffectChangeObject getChange() { return effect; }
    /// Adds System to choice info and returns itself.
    public GameChoiceChange toSystem() { choiceInfo = new ChangeInfo.System(choiceInfo); return this; }
    public ChangeInfo info() { return choiceInfo; }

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
