package ew.engine.resolver;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.cards.effects.Target;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Placing a card "only paying its material cost", which skips the rest of its place cost.
public class MaterialCostPlacementTest {
    private RandomMatchTest.RandomRoom room;
    private Engine engine;
    private CommanderInstance one;
    private final List<GameEvent> events = new ArrayList<>();

    public MaterialCostPlacementTest() { setup(1, 20); }

    private void setup(long seed, int material) {
        room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        one = engine.state.getCommander(SideID.ONE);
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        events.clear();
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        engine.state.firstOpportunity = one;
        engine.state.opportunityHolder = one;
        one.setMaterial(material);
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
        card.setZoneOccupation(true);
        card.setFaceUp(onField);
        card.setUser(SideID.ONE);
        card.setController(onField ? SideID.ONE : SideID.NEUTRAL);
        card.setHealthMaxInstance(card.getHealthInstance());
        return card;
    }

    private CardInstance inHand(CardDefinition definition) { return newCard(definition, one.getHand().position); }
    private CardInstance onField(CardDefinition definition, int lane, int file) {
        return newCard(definition, Position.field(lane, file, CardRideState.NORMAL));
    }

    private EffectChangeInstance change(LivingObject user, EffectChangeType type, int strength, TargetType... targets) {
        return new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(type, new ArrayList<>(List.of(targets)), strength)))),
            user, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
    }

    /// @return whether it resolved
    private boolean resolve(EffectChangeInstance change) {
        return engine.resolveChanges(List.of(change), engine.state.getLivingObjects(), events, ChangeInfo.None()).isEmpty();
    }

    private static BoardLocation at(CardInstance card) { return card.getInstancePosition().getBoardLocation(); }

    private CardInstance place(CardInstance card, CardInstance user) {
        user.addTarget(TargetInstance.to(user, card, change(user, EffectChangeType.SwapTarget, 1, TargetType.Cards)));
        resolve(change(user, EffectChangeType.PlaceWithOnlyMaterialCost, 1, TargetType.Target));
        return card;
    }

    /// Costs 6 material and discarding 2 cards.
    @Test
    public void onlyPaysMaterial() {
        final CardInstance user = onField(CardDefinition.Gadget, 3, 1);
        final List<CardInstance> hand = List.of(inHand(CardDefinition.PikeTrooper), inHand(CardDefinition.PikeTrooper));
        final CardInstance placed = place(inHand(CardDefinition.RawAllConsumer), user);

        assertEquals(BoardLocation.FIELD, at(placed));
        assertEquals(14, one.getMaterial());
        for (CardInstance c : hand) assertEquals(one.getHand().position.getBoardLocation(), at(c));
    }

    /// Its other cost can't be paid, which doesn't matter.
    @Test
    public void placedWithoutCardsToDiscard() {
        assertEquals(BoardLocation.FIELD, at(place(inHand(CardDefinition.RawAllConsumer), onField(CardDefinition.Gadget, 3, 1))));
    }

    /// While placing it normally still pays everything.
    @Test
    public void placedNormally_paysEverything() {
        final CardInstance user = onField(CardDefinition.Gadget, 3, 1);
        final CardInstance consumer = inHand(CardDefinition.RawAllConsumer);
        user.addTarget(TargetInstance.to(user, consumer, change(user, EffectChangeType.SwapTarget, 1, TargetType.Cards)));
        assertFalse(resolve(change(user, EffectChangeType.Place, 1, TargetType.Target))); // Nothing to discard

        final List<CardInstance> hand = List.of(inHand(CardDefinition.PikeTrooper), inHand(CardDefinition.PikeTrooper));
        assertTrue(resolve(change(user, EffectChangeType.Place, 1, TargetType.Target)));
        assertEquals(BoardLocation.FIELD, at(consumer));
        assertEquals(14, one.getMaterial());
        for (CardInstance c : hand) assertEquals(one.getDiscardPile().position.getBoardLocation(), at(c));
    }

    @Test
    public void notPlaced_withoutEnoughMaterial() {
        setup(1, 5);
        final CardInstance consumer = place(inHand(CardDefinition.RawAllConsumer), onField(CardDefinition.Gadget, 3, 1));
        assertEquals(one.getHand().position.getBoardLocation(), at(consumer));
        assertEquals(5, one.getMaterial());
    }

    /// An Effect that doesn't use cards can't place a card that must use them (CR12.4.7).
    @Test
    public void notPlaced_ifItMustUseCards() {
        final CardInstance user = onField(CardDefinition.Gadget, 3, 1);
        for (int i = 0; i < 4; i++) inHand(CardDefinition.PikeTrooper);
        final CardInstance ritual = place(inHand(CardDefinition.SacrificialImp), user);
        assertEquals(one.getHand().position.getBoardLocation(), at(ritual));
        assertEquals(20, one.getMaterial());
    }

    /// What Raw All-Consumer does: places itself, after being destroyed on the field.
    @Test
    public void placesItselfAfterBeingDestroyed() {
        final CardInstance consumer = onField(CardDefinition.RawAllConsumer, 3, 1);
        assertTrue(resolve(change(consumer, EffectChangeType.Destroy, 1, TargetType.Self)));
        assertTrue(consumer.isDestroyed());
        consumer.setHealthInstance(0); // As if by damage

        assertTrue(resolve(change(consumer, EffectChangeType.PlaceWithOnlyMaterialCost, 1, TargetType.Self)));
        assertFalse(consumer.isDestroyed());
        assertEquals(BoardLocation.FIELD, at(consumer));
        assertEquals(5, consumer.getHealthInstance());
        assertEquals(14, one.getMaterial());
        // So it isn't sent to the destroyed pile after
        engine.resolveTriggerChains();
        assertEquals(BoardLocation.FIELD, at(consumer));
        // It occupies the zone it was placed on again
        assertTrue(engine.state.getZones().stream().anyMatch(z -> z.isOccupied() && z.getCards().contains(consumer)));
    }
}
