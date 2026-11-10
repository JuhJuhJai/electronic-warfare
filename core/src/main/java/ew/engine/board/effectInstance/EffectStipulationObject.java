package ew.engine.board.effectInstance;

import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.VariableGameNum;

import java.util.List;

public interface EffectStipulationObject extends EffectObject, ImmutableEffectStipulationObject {
    void setTargetRequirementsInstance(List<TargetType> newTargetReqs);
    void setStrengthInstance(VariableGameNum newStrength);
}
