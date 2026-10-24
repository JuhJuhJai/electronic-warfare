package ew.engine.board;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public interface EffectObject extends ImmutableEffectObject {
    void setInstanceConditions(List<ConditionInstance> conditions);
    void incrementTimesUsed();
    void setTimesUsedThisTurn(int timesUsedThisTurn);
    void setNegation(boolean negated);
    void setUser(LivingObject user);
    void setToOriginal(AtomicInteger nextEffectIDs);
}
