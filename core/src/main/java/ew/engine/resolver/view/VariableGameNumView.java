package ew.engine.resolver.view;

import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;

public record VariableGameNumView(VariableNumType type, int strength) {
    public VariableGameNumView(VariableGameNum check) {
        this (
            check.getType(),
            check.getBaseValue()
        );
    }
}
