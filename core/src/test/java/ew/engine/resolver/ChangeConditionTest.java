package ew.engine.resolver;

import ew.engine.cards.effects.Condition;
import ew.engine.cards.effects.ConditionType;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.TargetType;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/// The conditions each change gets automatically, which decide whether an Effect is legal.
public class ChangeConditionTest {
    private static int strengthOf(EffectChange change, ConditionType type) {
        for (Condition condition : change.getChangeConditions()) {
            if (condition.getType() == type) return condition.getCheck().getBaseValue();
        }
        throw new AssertionError(change + " doesn't have the condition " + type);
    }

    @Test
    public void payMaterial_needsTheWholeCost() {
        assertEquals(6, strengthOf(EffectChange.PayMaterial(6), ConditionType.MinMaterial));
    }

    @Test
    public void discard_needsEveryCard() {
        assertEquals(2, strengthOf(EffectChange.of(EffectChangeType.Discard, TargetType.CardsYouOwn, 2), ConditionType.MinThings));
    }

    @Test
    public void damage_canBeMoreThanHealth() {
        assertEquals(1, strengthOf(EffectChange.of(EffectChangeType.Damage, TargetType.CardsYouControl, 5), ConditionType.MinHealth));
    }

    /// Decks are in the order of this hash, so it has to be the same each time the game is run for seeds to be repeatable.
    @Test
    public void cardStored_hashIsAlwaysTheSame() {
        assertEquals(31 * 7 + CardModifier.NORMAL.ordinal(), new CardStored(7, CardModifier.NORMAL).hashCode());
    }
}
