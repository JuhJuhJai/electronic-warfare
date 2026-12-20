package ew.engine.board.effectInstance;

import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;

public interface ImmutableEffectChangeObject extends ImmutableEffectStipulationObject {
    EffectChange original();
    EffectChangeType getTypeInstance();
    EffectDurationInstance getDurationInstance();
    /// Returns a new EffectChangeInstance with the same ID's that has the {@code newType} as it's TypeInstance.
    default ImmutableEffectChangeObject mapTo(EffectChangeType newType) {
        EffectChangeInstance set = new EffectChangeInstance(this.getEffectChangeFrom());
        set.setTypeInstance(newType);
        return new ImmutableEffectChangeInstance(set);
    }
}
