package ew.engine.resolver.view;

import ew.engine.board.effectInstance.EffectChangeInstance;

public record EffectChangeView(int effectID, String view) {
    public EffectChangeView(EffectChangeInstance check) {
        this(
            check.getEffectID(),
            check.toString()
        );
    }
}
