package ew.engine.resolver;

import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Which cards can be placed shrouded or face up (CR15.1).
public class ShroudedPlacementTest {
    /// Places a card from the hand, by choosing from what's available.
    /// @return {@code null} if it wasn't placed, otherwise whether it's shrouded.
    private static Boolean place(long seed, CardDefinition definition, EffectChangeType type) {
        final Engine engine = new RandomMatchTest.RandomRoom(seed).getEngine();
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        engine.room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        one.setMaterial(20);
        engine.state.firstOpportunity = one;
        engine.state.opportunityHolder = one;
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
        final CardInstance card = CardInstance.of(one, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        one.getDeck().contents.add(card);
        engine.state.moveCard(card, one.getHand().position, one.getHand().position);
        engine.updateLivingObjects();
        card.setUser(SideID.ONE);
        final EffectChangeInstance change = new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(type, new ArrayList<>(List.of(TargetType.CardsInHand)), 1)))),
            one, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
        engine.resolveChanges(List.of(change), engine.state.getLivingObjects(), new ArrayList<>(), ChangeInfo.None());
        return card.getInstancePosition().getBoardLocation().isField() ? card.isShrouded() : null;
    }

    /// Its Unshroud needs it to be on the field, which it will be.
    @Test
    public void withAnUnshroud_eitherWay() {
        int shrouded = 0;
        for (long seed = 1; seed <= 30; seed++) if (Boolean.TRUE.equals(place(seed, CardDefinition.PikeTrooper, EffectChangeType.Place))) shrouded++;
        assertTrue(shrouded > 0 && shrouded < 30, "Shrouded " + shrouded);
    }

    @Test
    public void withoutAnUnshroud_onlyFaceUp() {
        for (long seed = 1; seed <= 10; seed++) assertEquals(false, place(seed, CardDefinition.SolarCollector, EffectChangeType.Place));
    }

    @Test
    public void placeShrouded_andPlaceFaceUp() {
        for (long seed = 1; seed <= 10; seed++) {
            assertEquals(true, place(seed, CardDefinition.PikeTrooper, EffectChangeType.PlaceShrouded));
            assertEquals(false, place(seed, CardDefinition.PikeTrooper, EffectChangeType.PlaceFaceUp));
            assertNull(place(seed, CardDefinition.SolarCollector, EffectChangeType.PlaceShrouded));
        }
    }
}
