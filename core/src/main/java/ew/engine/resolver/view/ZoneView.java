package ew.engine.resolver.view;

import ew.engine.board.Position;
import ew.engine.board.zoneInstance.ZoneInstance;

import java.util.List;

public record ZoneView(int livingID, Position position, int occupants, List<EffectInstanceView> effects) {
    public ZoneView(ZoneInstance zone, boolean visible) {
        this(
            visible ? zone.getInstanceID() : 0,
            zone.getPosition(),
            visible ? zone.getCards().size() : 0,
            visible ? zone.getInstancedEffects().stream().map(EffectInstanceView::new).toList() : List.of()
        );
    }
}
