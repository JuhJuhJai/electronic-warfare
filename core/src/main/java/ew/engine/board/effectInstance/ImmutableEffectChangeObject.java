package ew.engine.board.effectInstance;

import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;

public interface ImmutableEffectChangeObject {
    EffectChange original();
    EffectChangeType getTypeInstance();
    EffectDurationInstance getDurationInstance();
}
