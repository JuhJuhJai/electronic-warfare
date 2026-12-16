package ew.engine.resolver;

import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.Info;
import org.junit.Test;

import java.util.List;

import static org.testng.AssertJUnit.*;

public class HelperTest {
    @Test
    public void exactSum_findsSubsetsWithoutReuse() {
        assertTrue(Engine.canMakeExactSum(List.of(2, 3, 5), 8));   // 3+5
        assertTrue(Engine.canMakeExactSum(List.of(2, 3, 5), 5));   // 5
        assertFalse(Engine.canMakeExactSum(List.of(2, 4), 5));     // no subset
        assertFalse(Engine.canMakeExactSum(List.of(), 3));         // nothing available
        assertFalse(Engine.canMakeExactSum(List.of(3), 0));    // target 0 → false
    }

    @Test
    public void allAs_findsNestedStrengths() {
        ChangeInfo info = Info.AndInfo(List.of(Info.Strength(3)), Info.Strength(5));
        assertEquals(2, info.allAs(ChangeInfo.Strength.class).size());  // one in the list, one as payload
        assertEquals(3, info.strengthOr0());                            // first found, list searched before payload
    }

    @Test
    public void getNInList_findsNLengthSubsets() {
        assertEquals(Engine.getNInList(List.of(1, 2, 3), 2, t -> true),
            List.of(List.of(1, 1), List.of(1, 2), List.of(1, 3),
                List.of(2, 1), List.of(2, 2), List.of(2, 3),
                List.of(3, 1), List.of(3, 2), List.of(3, 3)));

        assertEquals(Engine.getNInList(List.of(1, 2, 3), 2, t -> t.contains(3)),
            List.of(List.of(1, 3), List.of(2, 3),
                List.of(3, 1), List.of(3, 2), List.of(3, 3)));
    }
}
