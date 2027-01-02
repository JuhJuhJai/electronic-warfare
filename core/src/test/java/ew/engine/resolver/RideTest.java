package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Riding a card, and targets found from another target (like "1 zone in front of a human card you control").
public class RideTest {
    private final RandomMatchTest.RandomRoom room = new RandomMatchTest.RandomRoom(1);
    private final Engine engine = room.getEngine();
    private final CommanderInstance one = engine.state.getCommander(SideID.ONE);

    public RideTest() {
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
    }

    private CardInstance newCard(CardDefinition definition, Position position) {
        final CardInstance card = CardInstance.of(one, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        one.getDeck().contents.add(card);
        engine.state.moveCard(card, position, position);
        engine.updateLivingObjects();
        final boolean onField = position.getBoardLocation().isField();
        card.setZoneOccupation(onField);
        card.setFaceUp(onField);
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setUser(SideID.ONE);
        card.setController(onField ? SideID.ONE : SideID.NEUTRAL);
        return card;
    }

    private static Position zone(int lane, int file) {
        return Position.field(lane, file, CardRideState.NORMAL);
    }

    private void resolve(CardInstance user, EffectChangeType type, TargetType target) {
        final EffectChangeInstance change = new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(type, target, 1)))),
            user, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
        engine.resolveChanges(List.of(change), engine.state.getLivingObjects(), new ArrayList<>(), ChangeInfo.None());
    }

    /// Has a Pike Trooper attempt to ride a Raptor (which costs 2 material to ride) next to it.
    private boolean rides(int material) {
        one.setMaterial(material);
        final CardInstance rider = newCard(CardDefinition.PikeTrooper, zone(3, 2));
        final CardInstance raptor = newCard(CardDefinition.Raptor, zone(4, 2));
        resolve(rider, EffectChangeType.RideAdjacent, TargetType.CardsYouControl);

        final boolean rides = raptor.getThisCardsRider() == rider;
        final Position position = rides ? zone(4, 2) : zone(3, 2);
        assertTrue(rider.getInstancePosition().equalsWithoutRideState(position));
        // Otherwise it would be a displaced card
        assertTrue(rider.getUndisplacementPosition().equalsWithoutRideState(position));
        assertEquals(rides ? 2 : 1, engine.state.field.getZoneAt(zone(4, 2)).getCards().size());
        return rides;
    }

    @Test
    public void ride_paysTheRideableCost() {
        assertTrue(rides(3));
        assertEquals(1, one.getMaterial());
    }

    @Test
    public void ride_cannotBeDoneWithoutTheCost() {
        assertFalse(rides(1));
        assertEquals(1, one.getMaterial());
    }

    /// A rider that leaves the field stays where it went, and the card it rode has no rider.
    @Test
    public void rider_returnsToHand() {
        one.setMaterial(3);
        final CardInstance rider = newCard(CardDefinition.PikeTrooper, zone(3, 2));
        final CardInstance raptor = newCard(CardDefinition.Raptor, zone(4, 2));
        resolve(rider, EffectChangeType.RideAdjacent, TargetType.CardsYouControl);
        assertSame(rider, raptor.getThisCardsRider());

        engine.resolveEffect(new Chooseable.GameChoice(new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(EffectChangeType.AddToHand, TargetType.Self, 1)))),
            rider, 0, engine.state.nextEffectID), EventInfo.none()));

        assertEquals(one.getHand().position.getBoardLocation(), rider.getInstancePosition().getBoardLocation());
        assertNull(raptor.getThisCardsRider());
        assertEquals(CardRideState.NORMAL, raptor.getInstancePosition().getRideState());
    }

    /// The rider stays on the zone when the card it rides is destroyed.
    @Test
    public void rider_dismountsADestroyedCard() {
        one.setMaterial(3);
        final CardInstance rider = newCard(CardDefinition.PikeTrooper, zone(3, 2));
        final CardInstance raptor = newCard(CardDefinition.Raptor, zone(4, 2));
        resolve(rider, EffectChangeType.RideAdjacent, TargetType.CardsYouControl);
        assertSame(rider, raptor.getThisCardsRider());

        engine.resolveEffect(new Chooseable.GameChoice(new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(EffectChangeType.Destroy, TargetType.Self, 1)))),
            raptor, 0, engine.state.nextEffectID), EventInfo.none()));

        assertTrue(raptor.isDestroyed());
        assertNull(raptor.getThisCardsRider());
        assertFalse(rider.isDestroyed());
        assertTrue(rider.getInstancePosition().equalsWithoutRideState(zone(4, 2)));
        assertEquals(CardRideState.NORMAL, rider.getInstancePosition().getRideState());
    }

    /// Continuous Effects aren't used at a timing point, so they're active in every one, including the Unshroud Window.
    @Test
    public void rideable_isActiveAtEveryTimingPoint() {
        one.setMaterial(3);
        newCard(CardDefinition.Raptor, zone(4, 2));
        for (SubTimingPoint timing : SubTimingPoint.values()) {
            engine.state.subTimingPoint = timing;
            assertEquals(1, engine.getActiveContinuous(List.of()).size());
        }
    }

    /// Conscript must be placed 1 zone in front of a human card its commander controls.
    @Test
    public void conscript_isPlacedInFrontOfAHuman() {
        final CardInstance human = newCard(CardDefinition.PikeTrooper, zone(3, 2));
        newCard(CardDefinition.BombardWagon, zone(5, 2)); // Not human
        final CardInstance conscript = newCard(CardDefinition.Conscript, one.getHand().position);
        newCard(CardDefinition.Raptor, one.getHand().position); // Discarded for the cost
        resolve(human, EffectChangeType.Place, TargetType.CardsInHand);

        assertTrue(conscript.getInstancePosition().equalsWithoutRideState(zone(3, 3)));
    }
}
