package ew.engine.resolver.view;

import ew.engine.board.commanderInstance.CommanderInstance;

import java.util.List;

public record CommanderView(int livingID, int material, int collectionBase, int bonusCollection,
                            List<EffectInstanceView> effects) {
    public CommanderView(CommanderInstance commander, boolean visible) {
        this(
            visible ? commander.getInstanceID() : 0,
            visible ? commander.getMaterial() : 0,
            visible ? commander.getCollectionBase() : 0,
            visible ? commander.getBonusCollection() : 0,
            visible ? commander.getInstancedEffects().stream().map(EffectInstanceView::new).toList() : List.of()
        );
    }
}
