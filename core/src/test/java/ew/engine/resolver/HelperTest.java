package ew.engine.resolver;

import ew.engine.board.LivingObject;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.resolver.info.ChangeInfo;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import ew.engine.resolver.info.EventInfo;import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HelperTest {
    private static final AtomicInteger nextEffectID = new AtomicInteger(1);
    private static final AtomicInteger nextLivingID = new AtomicInteger(1);
    private static CardInstance card(SideID side, CardDefinition reference) {
        return CardInstance.test(reference, side, nextEffectID, nextLivingID); }
    private static CardInstance attack(SideID side) { return card(side, CardDefinition.BombardWagon); }
    private static CardInstance attack() { return card(SideID.ONE, CardDefinition.BombardWagon); }
    private static CardInstance production(SideID side) { return card(side, CardDefinition.IronSmelter); }
    private static CardInstance production() { return card(SideID.ONE, CardDefinition.IronSmelter); }

    @Test
    public void changeInfoSearching() {
        ChangeInfo info = ChangeInfo.AndInfo(List.of(ChangeInfo.Strength(1),
            ChangeInfo.AndInfo(ChangeInfo.Strength(2), ChangeInfo.System(ChangeInfo.Strength(3)))), ChangeInfo.Strength(4));
        assertEquals(4, info.allAs(ChangeInfo.Strength.class).size());  // Four nested total
        assertEquals(1, info.strengthOr0());                            // first found, list searched before payload
        assertEquals(3, info.allAs(ChangeInfo.Strength.class).get(2).strength()); // Finds info in order written
        assertTrue(info.has(ChangeInfo.System.class)); // Has nested info

        ChangeInfo livingInfo = ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(attack(), ChangeInfo.Strength(3)));
        assertEquals(1, livingInfo.allAs(LivingObject.class).size());
    }

    @Test
    public void eventInfoSearching() {
        EventInfo info = EventInfo.andInfo(List.of(EventInfo.strength(1),
            EventInfo.andInfo(EventInfo.strength(2), EventInfo.continuousActive(EventInfo.strength(3)))), EventInfo.strength(4));
        assertEquals(4, info.allAs(EventInfo.Strength.class).size());  // Four nested total
        assertEquals(1, info.as(EventInfo.Strength.class).orElseThrow().strength()); // first found, list searched before payload
        assertEquals(3, info.allAs(EventInfo.Strength.class).get(2).strength()); // Finds info in order written
        assertTrue(info.has(EventInfo.ContinuousActive.class)); // Has nested info
    }

    @Test
    public void exactSum_findsSubsetsWithoutReuse() {
        assertTrue(Engine.canMakeExactSum(List.of(2, 3, 5), 8));   // 3+5
        assertTrue(Engine.canMakeExactSum(List.of(2, 3, 5), 5));   // 5
        assertFalse(Engine.canMakeExactSum(List.of(2, 4), 5));     // no subset
        assertFalse(Engine.canMakeExactSum(List.of(3, 2), 4));     // doesn't reuse
        assertFalse(Engine.canMakeExactSum(List.of(), 3));         // nothing available
        assertFalse(Engine.canMakeExactSum(List.of(3), 0));    // target 0 → false
    }

    @Test
    public void getNInList_findsNLengthSubsets() {
        assertEquals(List.of(List.of(1, 1), List.of(1, 2), List.of(1, 3),
                List.of(2, 1), List.of(2, 2), List.of(2, 3),
                List.of(3, 1), List.of(3, 2), List.of(3, 3)),
            Engine.getNInList(List.of(1, 2, 3), 2, t -> true));

        assertEquals(List.of(List.of(1, 3), List.of(2, 3),
                List.of(3, 1), List.of(3, 2), List.of(3, 3)),
            Engine.getNInList(List.of(1, 2, 3), 2, t -> t.contains(3)));
    }

}
