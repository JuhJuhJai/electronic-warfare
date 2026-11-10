package ew.engine.resolver.view;

import ew.engine.board.effectInstance.ConditionInstance;
import ew.engine.cards.effects.ConditionType;

public record ConditionView(String view, ConditionType type, VariableGameNumView strength) {
    public ConditionView(ConditionInstance condition) {
        this(
            condition.toString(),
            condition.getType(),
            new VariableGameNumView(condition.getStrengthInstance())
        );
    }
}
