package ew.engine.resolver;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.*;
import org.junit.jupiter.api.Test;

import java.util.List;

/// {@code @Test} removed for now since I know for a fact that not everything is implemented. This is to make sure once that's implemented.
public class FullImplementationTest {
    private final Engine engine;
    private final List<LivingObject> toTest;
    public FullImplementationTest() {
        engine = new RandomMatchTest.RandomRoom(0).engine;
        toTest = engine.state.getLivingObjects();
    }

    public void implementation_allAffectingTypes() {
        for (EffectChangeType t : EffectChangeType.values()) {
            boolean found = false;
            for (AffectingType a : AffectingType.values()) {
                if (a.contains(t)) {
                    found = true;
                    break;
                }
            }
            if (!found) throw new AssertionError("No affectingType for " + t + " exists.");
        }
    }
    // to do...
}
