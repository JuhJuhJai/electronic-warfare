package ew.engine.resolver.view;

import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.cards.effects.EffectChangeType;

public record EffectChangeView(int effectID, String view, EffectChangeType type, VariableGameNumView strength) {
    public EffectChangeView(EffectChangeInstance check) {
        this(
            check.getEffectID(),
            check.toString(),
            check.getTypeInstance(),
            new VariableGameNumView(check.getStrengthInstance())
        );
    }
}
