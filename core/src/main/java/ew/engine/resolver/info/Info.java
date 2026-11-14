package ew.engine.resolver.info;

import ew.engine.board.LivingObject;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.EffectObject;
import ew.engine.board.zoneInstance.ZoneInstance;

import java.util.List;
import java.util.Optional;

/// Class to store the static methods which get {@code ChangeInfo} and {@code EventInfo},
/// since typing new doesn't match with the previous List.of() static method I was using.
/// It also just looks cleaner.
public interface Info {
    // --- Change Info ---
    static ChangeInfo.None None() { return new ChangeInfo.None(); }

    static ChangeInfo.Strength Strength(int strength) { return new ChangeInfo.Strength(strength); }

    static ChangeInfo.OnTarget OnTarget(LivingObject target, ChangeInfo payload) {
        return new ChangeInfo.OnTarget(new ChangeInfo.LivingTarget(target), payload);
    }
    static ChangeInfo.OnTargets OnTargets(List<LivingObject> targets, ChangeInfo payload) {
        return new ChangeInfo.OnTargets(Targets(targets), payload);
    }

    static ChangeInfo.ReturnToHandInstead ReturnToHandInstead(CardInstance cardToReturnInstead) { return new ChangeInfo.ReturnToHandInstead(cardToReturnInstead); }

    static ChangeInfo.LivingTarget Target(LivingObject object) { return new ChangeInfo.LivingTarget(object); }
    static ChangeInfo.LivingTargets Targets(List<LivingObject> objects) {
        return new ChangeInfo.LivingTargets(objects.stream().map(Info::Target).toList());
    }
    /// This is fine since it's a {@code List}.
    static ChangeInfo.LivingTargets NoLivingObjects() { return new ChangeInfo.LivingTargets(List.of()); }

    static ChangeInfo.CardTarget Target(CardInstance object) { return new ChangeInfo.CardTarget(object); }
    static ChangeInfo.CardTargets CardTargets(List<CardInstance> objects) {
        return new ChangeInfo.CardTargets(objects.stream().map(Info::Target).toList());
    }

    static ChangeInfo.CommanderTarget Target(CommanderInstance object) { return new ChangeInfo.CommanderTarget(object); }
    static ChangeInfo.CommanderTargets CommanderTargets(List<CommanderInstance> objects) {
        return new ChangeInfo.CommanderTargets(objects.stream().map(Info::Target).toList());
    }

    static ChangeInfo.ZoneTarget Target(ZoneInstance object) { return new ChangeInfo.ZoneTarget(object); }
    static ChangeInfo.ZoneTargets ZoneTargets(List<ZoneInstance> objects) {
        return new ChangeInfo.ZoneTargets(objects.stream().map(Info::Target).toList());
    }

    static ChangeInfo.Placement Placement(LivingObject cardToBePlaced, int zoneID, int baseMaterial, int actualMaterial,
                                          int materialIncrease, ChangeInfo.LivingTargets usedCards) {
        return new ChangeInfo.Placement(new ChangeInfo.LivingTarget(cardToBePlaced), zoneID, baseMaterial, actualMaterial, materialIncrease, usedCards);
    }

    static ChangeInfo.EffectReference EffectReference(EffectObject e) { return new ChangeInfo.EffectReference(e); }

    static ChangeInfo.ContinuousInfo ContinuousInfo(LivingObject target, ChangeInfo additional) {
        if (target == null) return ContinuousInfo((ChangeInfo.LivingTarget) null, additional);
        return ContinuousInfo(new ChangeInfo.LivingTarget(target), additional);
    }
    static ChangeInfo.ContinuousInfo ContinuousInfo(ChangeInfo.LivingTarget target, ChangeInfo additional) {
        return new ChangeInfo.ContinuousInfo(Optional.ofNullable(target), additional);
    }

    static ChangeInfo.StrengthInDirection StrengthInDirection(int strength, Direction direction) {
        return new ChangeInfo.StrengthInDirection(new ChangeInfo.Strength(strength), direction);
    }
    static ChangeInfo.StrengthInDirection StrengthInDirection(ChangeInfo.Strength strength, Direction direction) {
        return new ChangeInfo.StrengthInDirection(strength, direction);
    }

    static ChangeInfo.Name Name(String name) { return new ChangeInfo.Name(name); }

    // --- Event Info ---
    static EventInfo.None noInfo() { return new EventInfo.None(); }

    static EventInfo.Not_Used notUsed() { return new EventInfo.Not_Used(); }

    static EventInfo.Pass pass() { return new EventInfo.Pass(); }

    static EventInfo.CounterNums counterNums(int originalNumOfCounter, int newNumOfCounter) { return new EventInfo.CounterNums(originalNumOfCounter, newNumOfCounter); }

    static EventInfo.MaterialGain materialGain(int commanderOriginal, int commanderGain, int commanderNew) { return new EventInfo.MaterialGain(commanderOriginal, commanderGain, commanderNew); }

    static EventInfo.Target target(LivingObject target) { return new EventInfo.Target(target); }
    static EventInfo.Targets targets(List<LivingObject> targets) { return new EventInfo.Targets(targets.stream().map(EventInfo.Target::new).toList()); }

    static EventInfo.Strength EventStrength(int strength) { return new EventInfo.Strength(strength); }
}
