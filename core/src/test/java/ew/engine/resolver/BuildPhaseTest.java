package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.state.Phase;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Opportunities to play, passing, and the end of the Build Phase (CR8 and CR9).
public class BuildPhaseTest {
    private final RandomMatchTest.RandomRoom room = new RandomMatchTest.RandomRoom(1);
    private final Engine engine = room.getEngine();
    private final CommanderInstance one = engine.state.getCommander(SideID.ONE);
    private final CommanderInstance two = engine.state.getCommander(SideID.TWO);

    public BuildPhaseTest() {
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
        // Nothing can be placed, so commanders can only pass
        one.setMaterial(0);
        two.setMaterial(0);
        engine.state.firstOpportunity = one;
        engine.state.opportunityHolder = one;
    }

    private CardInstance newCard(CardDefinition definition, SideID side, int lane, int file) {
        final CommanderInstance owner = engine.state.getCommander(side);
        final Position position = Position.field(lane, file, CardRideState.NORMAL);
        final CardInstance card = CardInstance.of(owner, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        owner.getDeck().contents.add(card);
        engine.state.moveCard(card, position, position);
        engine.updateLivingObjects();
        card.setZoneOccupation(true);
        card.setFaceUp(true);
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setUser(side);
        card.setController(side);
        card.setHealthMaxInstance(card.getHealthInstance());
        return card;
    }

    private long count(EffectChangeType type, Class<? extends EventInfo> info) {
        return room.getLog().getLog().stream().flatMap(List::stream)
            .filter(e -> info.isInstance(e.info()) && e.getChange().map(c -> c.getTypeInstance() == type).orElse(false)).count();
    }

    /// If both commanders pass their first opportunity, then that's the only one each of them gets.
    @Test
    @Timeout(30)
    public void twoPassesEndThePhase() {
        engine.resolvePhase(Phase.BUILD);
        assertEquals(2, count(EffectChangeType.pass, EventInfo.Pass.class));
        assertEquals(2, count(EffectChangeType.commanderOpportunity, EventInfo.NewMainTiming.class));
        assertEquals(1, count(EffectChangeType.endBuildPhase, EventInfo.NewMainTiming.class));
    }

    /// "If the build phase ends" is once, at the end, and not after every opportunity.
    @Test
    @Timeout(30)
    public void solarCollector_triggersOnceAtTheEnd() {
        final CardInstance collector = newCard(CardDefinition.SolarCollector, SideID.TWO, 2, 5);
        engine.resolvePhase(Phase.BUILD);
        assertEquals(1, collector.getCounterNum(CounterType.Energy));
        assertEquals(1, count(EffectChangeType.endBuildPhase, EventInfo.NewMainTiming.class));
    }

    /// After a commander passes, they can't place until the end of the phase (CR8.2.3), even if the other one doesn't pass.
    @Test
    @Timeout(30)
    public void passLastsUntilTheEndOfThePhase() {
        engine.systemChange(EffectChangeType.startBuildPhase);
        engine.systemChange(EffectChangeType.beforeOpportunity);
        engine.systemChange(EffectChangeType.commanderOpportunity);
        assertTrue(one.isPassed());
        engine.systemChange(EffectChangeType.swapOpportunity);
        engine.systemChange(EffectChangeType.beforeOpportunity);
        assertTrue(one.isPassed());
        assertFalse(two.isPassed());
        engine.systemChange(EffectChangeType.commanderOpportunity);
        assertTrue(one.isPassed());
        assertTrue(two.isPassed());
        engine.systemChange(EffectChangeType.swapOpportunity);
        engine.systemChange(EffectChangeType.endBuildPhase);
        assertFalse(one.isPassed());
        assertFalse(two.isPassed());
    }

    /// A continuous that's always active is logged before the start of the phase, which still has to be found.
    /// Otherwise, the passes of the last Build Phase would end this one before any opportunity.
    @Test
    @Timeout(30)
    public void everyBuildPhaseHasOpportunities() {
        newCard(CardDefinition.SolarCollector, SideID.ONE, 2, 1); // Production
        engine.resolvePhase(Phase.BUILD);
        engine.resolvePhase(Phase.BUILD);
        assertEquals(4, count(EffectChangeType.pass, EventInfo.Pass.class));
        assertEquals(4, count(EffectChangeType.commanderOpportunity, EventInfo.NewMainTiming.class));
    }
}
