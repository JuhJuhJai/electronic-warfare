package ew.engine.resolver.view;

import ew.engine.board.effectInstance.ConditionInstance;

public record ConditionView(int effectID, String view) {
    public ConditionView(ConditionInstance condition) {
        this(
            condition.getEffectID(),
            condition.toString()
        );
    }
}
