package ew.engine.resolver.view;

import ew.engine.board.effectInstance.ContinuousInstance;

public record DurationView(int effectID, String effect, int targetID) {
    public DurationView(ContinuousInstance check, int curTarget) {
        this(
            check.effect().getEffectID(),
            check.effect().toString(),
            curTarget
        );
    }
}
