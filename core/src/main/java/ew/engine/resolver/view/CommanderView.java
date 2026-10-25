package ew.engine.resolver.view;

import ew.engine.board.SideID;
import ew.engine.board.commanderInstance.CommanderInstance;

import java.util.List;

public record CommanderView(LivingView l, SideID sideID, int material, int collectionBase, int bonusCollection,
                            boolean passed) {
    public CommanderView(CommanderInstance commander, LivingView l, boolean visible) {
        this(l,
            commander.getSide(),
            visible ? commander.getMaterial() : 0,
            visible ? commander.getCollectionBase() : 0,
            visible ? commander.getBonusCollection() : 0,
            visible ? commander.isPassed() : false
        );
    }
}
