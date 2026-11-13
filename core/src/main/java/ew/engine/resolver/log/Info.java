package ew.engine.resolver.log;

import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.Direction;

import java.util.List;

/// Class to store the static methods which get {@code ChangeInfo} and {@code EventInfo}.
public interface Info {
    // --- Change Info ---
    static ChangeInfo.None None() { return new ChangeInfo.None(); }

    static ChangeInfo.Arbitrary Arbitrary(List<Integer> nums) { return new ChangeInfo.Arbitrary(nums); }

    static ChangeInfo.Strength Strength(int strength) { return new ChangeInfo.Strength(strength); }

    static ChangeInfo.NegateEffect NegateEffect(int effectID, int originalID) { return new ChangeInfo.NegateEffect(effectID, originalID); }

    static ChangeInfo.ReturnToHandInstead ReturnToHandInstead(int cardToReturnInstead) { return new ChangeInfo.ReturnToHandInstead(cardToReturnInstead); }

    static ChangeInfo.LivingObjects NoLivingObjects() { return new ChangeInfo.LivingObjects(List.of()); }
    static ChangeInfo.LivingObjects LivingObject(LivingObject object) { return new ChangeInfo.LivingObjects(List.of(object)); }
    static ChangeInfo.LivingObjects LivingObjects(List<LivingObject> objects) { return new ChangeInfo.LivingObjects(objects); }

    static ChangeInfo.Placement Placement(int zoneID, int baseMaterial, int actualMaterial,
                                          int materialIncrease, ChangeInfo.LivingObjects usedCards) {
        return new ChangeInfo.Placement(zoneID, baseMaterial, actualMaterial, materialIncrease, usedCards);
    }

    static ChangeInfo.ContinuousInfo ContinuousInfo(ChangeInfo additional) {
        // Terminal values are -1 since a normal effect not created by another effect is zero.
        return new ChangeInfo.ContinuousInfo(-1, -1, additional);
    }
    static ChangeInfo.ContinuousInfo ContinuousInfo(int effectID, int originalID, ChangeInfo additional) {
        return new ChangeInfo.ContinuousInfo(effectID, originalID, additional);
    }

    static ChangeInfo.StrengthInDirection StrengthInDirection(int strength, Direction direction) {
        return new ChangeInfo.StrengthInDirection(strength, direction);
    }

    // --- Event Info ---
    static EventInfo.None NoInfo() { return new EventInfo.None(); }

    static EventInfo.Anything Anything(List<Integer> nums) { return new EventInfo.Anything(nums); }

    static EventInfo.CounterNums CounterNums(int originalNumOfCounter, int newNumOfCounter) { return new EventInfo.CounterNums(originalNumOfCounter, newNumOfCounter); }

    static EventInfo.MaterialGain MaterialGain(int commanderOriginal, int commanderGain, int commanderNew) { return new EventInfo.MaterialGain(commanderOriginal, commanderGain, commanderNew); }
}
