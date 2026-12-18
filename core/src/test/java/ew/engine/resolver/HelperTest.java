package ew.engine.resolver;

import ew.engine.cards.effects.Condition;import ew.engine.cards.effects.EffectChange;import ew.engine.resolver.info.ChangeInfo;

import java.util.List;
import ew.engine.resolver.info.EventInfo;import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

public class HelperTest {
    @Test
    public void changeInfoSearching() {
        ChangeInfo info = ChangeInfo.AndInfo(List.of(ChangeInfo.Strength(1),
            ChangeInfo.AndInfo(ChangeInfo.Strength(2), ChangeInfo.System(ChangeInfo.Strength(3)))), ChangeInfo.Strength(4));
        assertEquals(4, info.allAs(ChangeInfo.Strength.class).size());  // Four nested total
        assertEquals(1, info.strengthOr0());                            // first found, list searched before payload
        assertEquals(3, info.allAs(ChangeInfo.Strength.class).get(2).strength()); // Finds info in order written
        assertTrue(info.has(ChangeInfo.System.class)); // Has nested info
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
