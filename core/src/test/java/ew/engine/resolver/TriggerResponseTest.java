package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.cards.effects.ConditionType;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// How often a trigger can be used. Without these limits, a trigger chain never ends.
/// Once per trigger chain (CR13.2.2, CR14.2.1), or once per End Of Last Resolution if it's Strategic (CR13.2.2a),
/// and never more than its uses per turn.
public class TriggerResponseTest {
    private Engine engine;
    private CommanderInstance one;
    private RandomMatchTest.RandomRoom room;

    /// Sets up a match where commander one's deck has the given card, and puts it face up on their side of the field.
    /// @return The card's trigger.
    private EffectInstance triggerOnField(CardDefinition definition) {
        for (long seed = 1; seed < 500; seed++) {
            room = new RandomMatchTest.RandomRoom(seed);
            engine = room.getEngine();
            one = engine.state.getCommander(SideID.ONE);
            for (CardInstance card : List.copyOf(one.getDeck().contents)) {
                if (card.original() != definition) continue;
                final Position position = Position.field(5, 1, CardRideState.NORMAL);
                engine.state.moveCard(card, position, position);
                engine.updateLivingObjects();
                card.setZoneOccupation(true);
                card.setFaceUp(true);
                card.setCommanderOneVis(true);
                card.setCommanderTwoVis(true);
                card.setController(SideID.ONE);
                card.setUser(SideID.ONE);
                engine.state.gameGoing = true;
                engine.state.turn = 1;
                engine.state.isInTriggerChain = true;
                room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state))); // The log is never empty in a match
                return card.getInstancedEffects().stream()
                    .filter(e -> e.getTypeInstance() == EffectType.Trigger).findFirst().orElseThrow();
            }
        }
        throw new AssertionError("No deck had " + definition);
    }

    private void happens(GameEvent event) {
        room.getLog().addEvent(List.of(event));
        engine.state.justHappened.add(List.of(event));
    }

    private void use(EffectInstance effect) {
        happens(GameEvent.ofEffect(engine.state, effect, EventInfo.none(), true, true));
    }

    private void endOfLastResolution() {
        happens(GameEvent.system(engine.state, null, EventInfo.newSubTiming(SubTimingPoint.L0)));
    }

    private void productionCardDestroyed() {
        final CardInstance destroyed = one.getDeck().contents.stream()
            .filter(c -> c.getCardTypeInstance() == CardType.PRODUCTION).findFirst().orElseThrow();
        happens(GameEvent.system(engine.state, new EffectChangeInstance(
            EffectChange.of(EffectChangeType.Destroy, TargetType.CardsYouControl, 1), one, 0, engine.state.nextEffectID, null),
            EventInfo.target(destroyed)));
    }

    /// Just happened is cleared when a trigger chain ends.
    private void newTriggerChain() {
        engine.state.justHappened.clear();
    }

    /// Changes the trigger's uses per turn, so the other limits can be tested on their own.
    private static void setUsesPerTurn(EffectInstance trigger, int uses) {
        trigger.getInstanceConditions().stream()
            .filter(c -> c.getTypeInstance() == ConditionType.MaxEffectPerTurn)
            .forEach(c -> c.setStrengthInstance(VariableGameNum.Num(uses)));
    }

    private boolean isUsable(EffectInstance effect) {
        return engine.getAvailableEffects(List.of()).contains(effect);
    }

    @Test
    public void usesPerTurn_countAcrossTriggerChains() {
        final EffectInstance trigger = triggerOnField(CardDefinition.IronSmelter); // Once per turn
        assertFalse(isUsable(trigger));
        productionCardDestroyed();
        assertTrue(isUsable(trigger));
        use(trigger);
        newTriggerChain();
        productionCardDestroyed();
        assertFalse(isUsable(trigger));
        // The limit is per turn.
        engine.state.turn = 2;
        assertTrue(isUsable(trigger));
    }

    @Test
    public void trigger_oncePerTriggerChainEvenIfItHappensAgain() {
        final EffectInstance trigger = triggerOnField(CardDefinition.IronSmelter);
        setUsesPerTurn(trigger, 5);
        productionCardDestroyed();
        use(trigger);
        assertFalse(isUsable(trigger));
        productionCardDestroyed(); // Met by another event
        endOfLastResolution();
        assertFalse(isUsable(trigger));

        newTriggerChain();
        assertFalse(isUsable(trigger)); // Nothing has happened yet
        productionCardDestroyed();
        assertTrue(isUsable(trigger));
    }

    @Test
    public void strategicTrigger_oncePerEndOfLastResolution() {
        final EffectInstance trigger = triggerOnField(CardDefinition.IronSmelter);
        setUsesPerTurn(trigger, 5);
        trigger.setUsableBetweenEffectsInstance(true); // Strategic
        productionCardDestroyed();
        assertTrue(isUsable(trigger));
        use(trigger);
        productionCardDestroyed();
        assertFalse(isUsable(trigger)); // Still the same resolution
        endOfLastResolution();
        assertTrue(isUsable(trigger));
        use(trigger);
        endOfLastResolution();
        assertFalse(isUsable(trigger)); // Nothing new for it to respond to
    }

    @Test
    public void phaseTiming_oncePerTriggerChain() {
        final EffectInstance trigger = triggerOnField(CardDefinition.SolarCollector);
        assertFalse(isUsable(trigger));
        engine.state.mainTimingPoint = MainTimingPoint.B3;
        assertTrue(isUsable(trigger));
        use(trigger);
        assertFalse(isUsable(trigger));
        newTriggerChain();
        assertTrue(isUsable(trigger));
    }

    /// Puts a new card face up on the commander's side of the field.
    /// @return The card's trigger.
    private EffectInstance newTriggerOnField(CardDefinition definition, SideID side, int lane) {
        final CommanderInstance owner = engine.state.getCommander(side);
        final CardInstance card = CardInstance.of(owner, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        owner.getDeck().contents.add(card);
        final Position position = Position.field(lane, side == SideID.ONE ? 1 : 5, CardRideState.NORMAL);
        engine.state.moveCard(card, position, position);
        engine.updateLivingObjects();
        card.setZoneOccupation(true);
        card.setFaceUp(true);
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setController(side);
        card.setUser(side);
        return card.getInstancedEffects().stream()
            .filter(e -> e.getTypeInstance() == EffectType.Trigger).findFirst().orElseThrow();
    }

    /// The side of the user of each trigger used, in order.
    private List<SideID> triggersUsed() {
        return room.getLog().getLog().stream().flatMap(List::stream)
            .filter(e -> e.getChange().isEmpty())
            .flatMap(e -> e.info().as(EffectInstance.class).stream())
            .filter(e -> e.getTypeInstance() == EffectType.Trigger)
            .map(e -> e.getUser().getUser())
            .toList();
    }

    @Test
    public void triggerChain_commandersAlternate() {
        triggerOnField(CardDefinition.SolarCollector); // Lane 5
        newTriggerOnField(CardDefinition.SolarCollector, SideID.ONE, 1);
        newTriggerOnField(CardDefinition.SolarCollector, SideID.TWO, 1);
        newTriggerOnField(CardDefinition.SolarCollector, SideID.TWO, 5);
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().stream().filter(c -> !c.getInstancePosition().getBoardLocation().isField()).forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
        engine.state.mainTimingPoint = MainTimingPoint.B3;
        engine.resolveTriggerChains();
        assertEquals(List.of(SideID.ONE, SideID.TWO, SideID.ONE, SideID.TWO), triggersUsed());
    }

    // --- Not selecting ---
    @Test
    public void gameChoices_notSelectingOnlyIfAllAreOptional() {
        final EffectInstance mandatory = triggerOnField(CardDefinition.IronSmelter);
        final EffectInstance optional = newTriggerOnField(CardDefinition.IronSmelter, SideID.ONE, 1);
        optional.setIsOptionalInstance(true);
        final Chooseable.GameChoice declined = Chooseable.GameChoice.OPTIONAL_DECLINED(one);

        assertTrue(choices(List.of(optional), declined).contains(declined));
        assertTrue(choices(List.of(), declined).contains(declined));
        assertFalse(choices(List.of(optional, mandatory), declined).contains(declined));
        assertEquals(1, choices(List.of(optional), null).size());
        // An opponent's mandatory trigger doesn't matter.
        final EffectInstance opponents = newTriggerOnField(CardDefinition.IronSmelter, SideID.TWO, 1);
        assertEquals(2, choices(List.of(optional, opponents), declined).size());
    }

    private List<Chooseable.GameChoice> choices(List<EffectInstance> usable, Chooseable.GameChoice notSelecting) {
        return engine.getGameChoices(one, usable, List.of(), List.of(), notSelecting);
    }
}
