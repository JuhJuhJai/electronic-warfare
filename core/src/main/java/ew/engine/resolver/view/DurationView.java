package ew.engine.resolver.view;

import ew.engine.board.effectInstance.EffectDurationTargetInstance;

public record DurationView(int effectID, String effect, int targetID) {
    public DurationView(EffectDurationTargetInstance check) {
        this(
            check.effect().getEffectID(),
            check.effect().toString(),
            check.target().getInstanceID()
        );
    }
}
