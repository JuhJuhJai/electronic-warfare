package ew.engine.resolver;

import ew.engine.board.BoardLocation;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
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

/// Placing "paying its place cost minus x (min 0)": the discount decides both whether the card can be placed and what's paid.
public class PlaceDiscountTest {
    private RandomMatchTest.RandomRoom room;
    private Engine engine;
    private CommanderInstance one;
    private CardInstance gadget;

    public PlaceDiscountTest() { setup(1); }

    private void setup(long seed) {
        room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        one = engine.state.getCommander(SideID.ONE);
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

    /// Puts a Gadget on the field, and gives commander one the given material.
    /// @return A machine card in the hand, which costs 4 material.
    private CardInstance startWithMaterial(int material) {
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        one.setMaterial(material);
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
        gadget = newCard(CardDefinition.Gadget, Position.field(3, 1, CardRideState.NORMAL));
        return newCard(CardDefinition.BombardWagon, one.getHand().position);
    }

    /// Has a Gadget place a machine card from the hand by the given change, with the given material.
    /// @return The card in the hand, which costs 4 material.
    private CardInstance place(EffectChangeType type, int strength, int material) {
        final CardInstance inHand = startWithMaterial(material);
        final EffectChangeInstance change = new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(), new ArrayList<>(List.of(
                EffectChange.of(type, new ArrayList<>(List.of(TargetType.CardsInHand, TargetType.MachineCards)), strength)))),
            gadget, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
        engine.resolveChanges(List.of(change), engine.state.getLivingObjects(), new ArrayList<>(), ChangeInfo.None());
        return inHand;
    }

    private static boolean isPlaced(CardInstance card) {
        return card.getInstancePosition().getBoardLocation() == BoardLocation.FIELD;
    }

    @Test
    public void discount_paysTheLowerCost() {
        assertTrue(isPlaced(place(EffectChangeType.PlaceMinusStrengthMaterialMin0, 2, 3)));
        assertEquals(1, one.getMaterial());
    }

    @Test
    public void discount_placeableWithExactlyTheLowerCost() {
        assertTrue(isPlaced(place(EffectChangeType.PlaceMinusStrengthMaterialMin0, 2, 2)));
        assertEquals(0, one.getMaterial());
    }

    @Test
    public void discount_notPlaceableBelowTheLowerCost() {
        assertFalse(isPlaced(place(EffectChangeType.PlaceMinusStrengthMaterialMin0, 2, 1)));
        assertEquals(1, one.getMaterial());
    }

    @Test
    public void discount_neverBelow0() {
        assertTrue(isPlaced(place(EffectChangeType.PlaceMinusStrengthMaterialMin0, 9, 0)));
        assertEquals(0, one.getMaterial());
    }

    @Test
    public void noDiscount_paysTheWholeCost() {
        assertTrue(isPlaced(place(EffectChangeType.Place, 1, 5)));
        assertEquals(1, one.getMaterial());
    }

    @Test
    public void noDiscount_notPlaceableWithLess() {
        assertFalse(isPlaced(place(EffectChangeType.Place, 1, 3)));
        assertEquals(3, one.getMaterial());
    }

    /// Gadget's whole effect: randomly choose 1 of 5, the last being to return it to the hand and place a machine card for 2 less.
    @Test
    public void gadget_onlyDoesWhatWasChosen() {
        boolean chose5 = false, choseOther = false;
        for (long seed = 1; seed <= 200 && !(chose5 && choseOther); seed++) {
            setup(seed);
            final CardInstance inHand = startWithMaterial(3);
            engine.resolveEffect(new Chooseable.GameChoice(gadget.getInstancedEffects().getFirst(), EventInfo.none()));
            final int choice = room.getLog().getLog().stream().flatMap(List::stream)
                .flatMap(e -> e.info().as(EventInfo.Choice.class).stream()).findFirst().orElseThrow().choice().getFirst();
            if (choice == 5) {
                chose5 = true;
                assertEquals(BoardLocation.HAND_ONE, gadget.getInstancePosition().getBoardLocation());
                assertTrue(isPlaced(inHand));
                assertEquals(1, one.getMaterial());
            } else {
                choseOther = true;
                assertTrue(isPlaced(gadget));
                assertFalse(isPlaced(inHand)); // "And if you do"
                assertEquals(3, one.getMaterial());
            }
        }
        assertTrue(chose5 && choseOther);
    }
}
