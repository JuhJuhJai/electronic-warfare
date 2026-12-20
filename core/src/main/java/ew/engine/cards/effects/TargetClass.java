package ew.engine.cards.effects;

import ew.engine.board.LivingObject;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.zoneInstance.ZoneInstance;

/// Short names for the class each {@link TargetType} filters for, so TargetType still reads like a sentence.
final class TargetClass {
    private TargetClass() { }
    static final Class<LivingObject> Living = LivingObject.class;
    static final Class<CardInstance> Card = CardInstance.class;
    static final Class<CommanderInstance> Commander = CommanderInstance.class;
    static final Class<ZoneInstance> Zone = ZoneInstance.class;
}
