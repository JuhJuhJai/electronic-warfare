package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.EffectType;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Effects that do something to a target, which isn't chosen until they're used.
public class TargetTest {
    private final RandomMatchTest.RandomRoom room = new RandomMatchTest.RandomRoom(1);
    private final Engine engine = room.getEngine();

    public TargetTest() {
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

    private CardInstance newCard(CardDefinition definition, SideID side, int lane, int file) {
        final CommanderInstance owner = engine.state.getCommander(side);
        final Position position = Position.field(lane, file, CardRideState.NORMAL);
        final CardInstance card = CardInstance.of(owner, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        owner.getDeck().contents.add(card);
        engine.state.moveCard(card, position, position);
        card.setZoneOccupation(true);
        card.setFaceUp(true);
        card.setHealthMaxInstance(card.getHealthInstance());
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setUser(side);
        card.setController(side);
        return card;
    }

    /// Pike Trooper's Thrust: target 1 zone in front or behind, 3 damage (+1 on the opponent's side).
    private static EffectInstance action(CardInstance card) {
        return card.getInstancedEffects().stream().filter(e -> e.getTypeInstance() == EffectType.Action).findFirst().orElseThrow();
    }

    private boolean isLegal(CardInstance card) {
        engine.state.selectedLane = card.getInstancePosition().getLane();
        return engine.getAvailableEffects(List.of()).contains(action(card));
    }

    private void use(CardInstance card) {
        engine.resolveEffect(new Chooseable.GameChoice(action(card), EventInfo.none()));
    }

    @Test
    public void action_isLegalOnlyWithSomethingToTarget() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        assertFalse(isLegal(pike));
        newCard(CardDefinition.BombardWagon, SideID.TWO, 3, 4); // Not in the pattern
        assertFalse(isLegal(pike));
        newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        assertTrue(isLegal(pike));
        assertTrue(pike.getTarget().isEmpty()); // Only checked, not targeted
    }

    @Test
    public void action_damagesItsTarget() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        final CardInstance wagon = newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        // The only zones in the pattern are in front and behind, so repeat until the one with the card is chosen
        for (int i = 0; i < 50 && wagon.getHealthInstance() == 5; i++) use(pike);
        assertEquals(2, wagon.getHealthInstance());
    }

    /// Previous targets aren't damaged again by a later use.
    @Test
    public void target_isOnlyForOneUse() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        final CardInstance wagon = newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        pike.addTarget(TargetInstance.to(pike, wagon, null));
        pike.addTarget(TargetInstance.to(pike, wagon, null));
        use(pike);
        assertTrue(wagon.getHealthInstance() == 5 || wagon.getHealthInstance() == 2);
        assertEquals(1, pike.getTarget().size());
    }

    /// Targeting off of the field targets the commander on that side (CR17.3.3).
    @Test
    public void action_targetsTheCommanderPastTheField() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 5);
        final CommanderInstance two = engine.state.getCommander(SideID.TWO);
        final int health = two.getHealthInstance();
        assertTrue(isLegal(pike));
        for (int i = 0; i < 50 && two.getHealthInstance() == health; i++) use(pike);
        assertEquals(health - 4, two.getHealthInstance());
    }

    /// A target is where it is relative to the card that targets it.
    @Test
    public void target_followsTheUser() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        final CardInstance front = newCard(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
        final TargetInstance target = TargetInstance.to(pike, front, null);
        assertTrue(target.isTarget(front));

        final Position left = Position.field(2, 3, CardRideState.NORMAL);
        engine.state.moveCard(pike, left, left);
        assertFalse(target.isTarget(front));
        assertTrue(target.isTarget(engine.state.field.getZoneAt(2, 4)));
        // From the other perspective, the front is the other direction.
        pike.setUser(SideID.TWO);
        assertTrue(target.isTarget(engine.state.field.getZoneAt(2, 2)));
    }

    /// Lanes with a usable action are available, whichever lane was selected before.
    @Test
    public void lanes_areAvailableWithAUsableAction() {
        engine.state.resolvedLanes = new ArrayList<>();
        newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        newCard(CardDefinition.PikeTrooper, SideID.ONE, 4, 3); // Nothing to target
        newCard(CardDefinition.Raptor, SideID.TWO, 2, 4);
        assertEquals(List.of(2), engine.getAvailableLanes());
        assertNull(engine.state.selectedLane);

        engine.state.resolvedLanes.add(2);
        assertTrue(engine.getAvailableLanes().isEmpty());
    }

    /// A commander below 1 health stays destroyed, so they lose when it's checked for.
    @Test
    public void commander_staysDestroyedBelow1Health() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 5);
        final CommanderInstance two = engine.state.getCommander(SideID.TWO);
        two.setHealthInstance(4);
        for (int i = 0; i < 50 && two.getHealthInstance() == 4; i++) use(pike);
        assertEquals(0, two.getHealthInstance());
        assertTrue(two.isDestroyed());
        assertFalse(engine.state.getCommander(SideID.ONE).isDestroyed());
    }
}
