package ew.engine.resolver.view;

import ew.engine.board.Position;
import ew.engine.board.zoneInstance.ZoneInstance;

import java.util.List;

public record ZoneView(LivingView l, int occupants) {
    public ZoneView(ZoneInstance zone, LivingView l, boolean visible) {
        this(l,
            visible ? zone.getInstanceID() : -1
        );
    }
}
