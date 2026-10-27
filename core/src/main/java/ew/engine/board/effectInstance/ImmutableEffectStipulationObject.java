package ew.engine.board.effectInstance;

import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.VariableGameNum;

import javax.validation.constraints.Null;
import java.util.List;

public interface ImmutableEffectStipulationObject extends ImmutableEffectObject {
    List<TargetType> getTargetInstance();
    VariableGameNum getStrengthInstance();
    @Null
    EffectChangeInstance getEffectChangeFrom();
    /** Returns whether the object is in the "Cost" of its effectFrom. */
    boolean isCost();
}
