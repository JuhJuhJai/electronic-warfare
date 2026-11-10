package ew.engine.resolver.view;

import ew.engine.board.effectInstance.ImmutableEffectStipulationObject;

public record EffectChangeView(int effectID, String view) {
    public EffectChangeView(ImmutableEffectStipulationObject check) {
        this(
            check.getEffectID(),
            check.toString()
        );
    }
}
