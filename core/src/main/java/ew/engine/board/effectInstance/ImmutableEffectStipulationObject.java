package ew.engine.board.effectInstance;

import ew.engine.cards.effects.AffectingType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.VariableGameNum;

import java.util.List;

public interface ImmutableEffectStipulationObject extends ImmutableEffectObject {
    List<TargetType> getTargetInstance();
    VariableGameNum getStrengthInstance();
    EffectChangeInstance getEffectChangeFrom();
    List<TargetType> getOriginalTargetInstance();
    VariableGameNum getOriginalStrengthInstance();
    /** Returns whether the object is in the "Cost" of its effectFrom. */
    boolean isCost();
    /** Returns whether the object is in the effectFrom it points to. */
    default boolean isPresentInEffect() { return this.getEffectFrom().getEveryEffectInThis().stream().anyMatch(this::equals); }
}
