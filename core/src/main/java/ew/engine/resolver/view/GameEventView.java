package ew.engine.resolver.view;

import ew.engine.resolver.log.GameEvent;

/// To store the log without looping
public record GameEventView(String gameEvent) {
    public GameEventView(GameEvent check, boolean visible) {
        this(
            visible ? check.toVisibleString() : check.toHiddenString()
        );
    }
}
