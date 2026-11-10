package ew.engine.resolver.view;

import ew.engine.board.effectInstance.ContinuousInstance;

public record DurationView(EffectChangeView change, int targetID) {
    public DurationView(ContinuousInstance check, int curTarget) {
        this(
            new EffectChangeView(check.effect()),
            curTarget
        );
    }
}
