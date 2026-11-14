package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;

import java.util.List;

public interface EffectObject extends ImmutableEffectObject {
    /// Returned the effectTargetID of the effect that granted this card. (0 if GameState).
    void setInstanceConditions(List<ConditionInstance> conditions);
    void incrementTimesUsed();
    void setTimesUsedThisTurn(int timesUsedThisTurn);
    void setNegation(boolean negated);
    void setUser(LivingObject user);
}
