package ew.engine.resolver.info;

import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.ImmutableEffectObject;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.board.zoneInstance.ZoneInstance;

import java.util.List;
import java.util.Optional;

/// Class to store the static methods which get {@code ChangeInfo} and {@code EventInfo},
/// since typing new doesn't match with the previous List.of() static method I was using.
/// If the first letter is capital, it's ChangeInfo, and if it's lowercase, it's EventInfo.
public interface Info {
    // --- Change Info ---
    static ChangeInfo.None None() {
        return new ChangeInfo.None(); }
    static ChangeInfo.FailedUse FailedUse() {
        return new ChangeInfo.FailedUse(); }
    static ChangeInfo.NotUsed NotUsed() {
        return new ChangeInfo.NotUsed(); }
    static ChangeInfo.EffectOptional EffectOptional() {
        return new ChangeInfo.EffectOptional(); }
    static ChangeInfo.YesNo YesNo() {
        return new ChangeInfo.YesNo(); }
    static ChangeInfo.KeepPlacing KeepPlacing() {
        return new ChangeInfo.KeepPlacing(); }

    static ChangeInfo.AndInfo AndInfo(List<ChangeInfo> info, ChangeInfo payload) {
        return new ChangeInfo.AndInfo(info, payload); }
    static ChangeInfo.CounterLoss CounterLoss() {
        return new ChangeInfo.CounterLoss(); }

    static ChangeInfo.Strength Strength(int strength) {
        return new ChangeInfo.Strength(strength); }
    static ChangeInfo.OnTarget OnTarget(LivingObject target, ChangeInfo payload) {
        return new ChangeInfo.OnTarget(new ChangeInfo.LivingTarget(target), payload); }
    static ChangeInfo.OnTargets OnTargets(List<LivingObject> targets, ChangeInfo payload) {
        return new ChangeInfo.OnTargets(Targets(targets), payload); }
    static ChangeInfo.ReturnToHandInstead ReturnToHandInstead(CardInstance cardToReturnInstead) {
        return new ChangeInfo.ReturnToHandInstead(cardToReturnInstead); }
    static ChangeInfo.LivingTarget Target(LivingObject object) {
        return new ChangeInfo.LivingTarget(object); }
    static ChangeInfo.LivingTargets Targets(List<LivingObject> objects) {
        return new ChangeInfo.LivingTargets(objects.stream().map(Info::Target).toList());}
    /// This is fine since it's a {@code List}.
    static ChangeInfo.LivingTargets NoLivingObjects() {
        return new ChangeInfo.LivingTargets(List.of()); }
    static ChangeInfo.CardTarget Target(CardInstance object) {
        return new ChangeInfo.CardTarget(object); }
    static ChangeInfo.CommanderTarget Target(CommanderInstance object) {
        return new ChangeInfo.CommanderTarget(object); }
    static ChangeInfo.ZoneTarget Target(ZoneInstance object) {
        return new ChangeInfo.ZoneTarget(object); }
    static ChangeInfo.DualTarget DualTarget(LivingObject target1, LivingObject target2) {
        return new ChangeInfo.DualTarget(target1, target2); }
    static ChangeInfo.CardTargets CardTargets(List<CardInstance> objects) {
        return new ChangeInfo.CardTargets(objects.stream().map(Info::Target).toList());}
    static ChangeInfo.CommanderTargets CommanderTargets(List<CommanderInstance> objects) {
        return new ChangeInfo.CommanderTargets(objects.stream().map(Info::Target).toList());}
    static ChangeInfo.ZoneTargets ZoneTargets(List<ZoneInstance> objects) {
        return new ChangeInfo.ZoneTargets(objects.stream().map(Info::Target).toList());}
    static ChangeInfo.Placement Placement(CardInstance cardToBePlaced, ZoneInstance placeOn, int baseMaterial, int actualMaterial,
                                          int materialIncrease, ChangeInfo.LivingTargets usedCards) {
        return new ChangeInfo.Placement(new ChangeInfo.CardTarget(cardToBePlaced), new ChangeInfo.ZoneTarget(placeOn), baseMaterial, actualMaterial, materialIncrease, usedCards);}
    static ChangeInfo.EffectReference EffectReference(ImmutableEffectObject e) { return new ChangeInfo.EffectReference(e); }
    static ChangeInfo.ContinuousReference ContinuousReference(ContinuousInstance e) {
        return new ChangeInfo.ContinuousReference(e); }
    static ChangeInfo.ContinuousInfo ContinuousInfo(LivingObject target, ChangeInfo additional) {
        if (target == null) return ContinuousInfo((ChangeInfo.LivingTarget) null, additional);
        return ContinuousInfo(new ChangeInfo.LivingTarget(target), additional);}
    static ChangeInfo.ContinuousInfo ContinuousInfo(ChangeInfo.LivingTarget target, ChangeInfo additional) {
        return new ChangeInfo.ContinuousInfo(Optional.ofNullable(target), additional);}
    static ChangeInfo.StrengthInDirection StrengthInDirection(int strength, Direction direction) {
        return new ChangeInfo.StrengthInDirection(new ChangeInfo.Strength(strength), direction);}
    static ChangeInfo.StrengthInDirection StrengthInDirection(ChangeInfo.Strength strength, Direction direction) {
        return new ChangeInfo.StrengthInDirection(strength, direction); }
    static ChangeInfo.Name Name(String name) {
        return new ChangeInfo.Name(name); }
    static ChangeInfo.Position Position(Position position) {
        return new ChangeInfo.Position(position); }

    // --- Event Info ---
    static EventInfo.FailedUse failedUse() { return new EventInfo.FailedUse(); }
    static EventInfo.None noInfo() {
        return new EventInfo.None(); }
    static EventInfo.NotUsed notUsed() {
        return new EventInfo.NotUsed(); }
    static EventInfo.Pass pass() {
        return new EventInfo.Pass(); }
    static EventInfo.MaxResolutionReached maxResolutionReached(int maxResolutionNum) {
        return new EventInfo.MaxResolutionReached(maxResolutionNum); }
    static EventInfo.Strength strength(int strength) {
        return new EventInfo.Strength(strength); }
    static EventInfo.OnTarget onTarget(LivingObject target, EventInfo effect) { return new EventInfo.OnTarget(new EventInfo.Target(target), effect); }
    static EventInfo.Target target(LivingObject target) {
        return new EventInfo.Target(target); } // Doesn't need alternatives for LivingObject extension since they're converted to ID anyways.
    static EventInfo.Targets targets(List<LivingObject> targets) { return
        new EventInfo.Targets(targets.stream().map(EventInfo.Target::new).toList()); }
    static EventInfo.CounterGain counterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) {
        return new EventInfo.CounterGain(type, originalNumOfCounter, newNumOfCounter); }
    static EventInfo.CounterRemoved counterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) {
        return new EventInfo.CounterRemoved(type, originalNumOfCounter, newNumOfCounter, loss); }
    static EventInfo.MaterialGain materialGain(int commanderOriginal, int commanderGain, int commanderNew) {
        return new EventInfo.MaterialGain(commanderOriginal, commanderGain, commanderNew); }
    static EventInfo.MaterialPay materialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) {
        return new EventInfo.MaterialPay(originalMaterial, materialOriginallyPaid, materialActuallyPaid, remainingMaterial); }
    static EventInfo.Drawn drawn(CommanderInstance drawnFor, CardInstance drawn, boolean removedFromGame) {
        return new EventInfo.Drawn(drawnFor, drawn, removedFromGame); }
    static EventInfo.Draws draws(List<EventInfo.Drawn> drawn) { return new EventInfo.Draws(drawn); }
    static EventInfo.Damage damage(int startingDamage, int damage, int newHealth, int fortificationReduction) {
        return new EventInfo.Damage(startingDamage, damage, newHealth, fortificationReduction); }
    static EventInfo.Restoration restoration(int startingRestoration, int restoration, int newHealth, int infectionReduction) {
        return new EventInfo.Restoration(startingRestoration, restoration, newHealth, infectionReduction); }
    static EventInfo.SuccessfulPlacement placement(CardInstance cardPlaced, ZoneInstance zonePlacedOn, List<LivingObject> usedCards) {
        return new EventInfo.SuccessfulPlacement(cardPlaced, zonePlacedOn, usedCards); }
    static EventInfo.Unshroud unshroud(CardInstance target, boolean shroudedBefore, boolean shroudedAfter) {
        return new EventInfo.Unshroud(target, shroudedBefore, shroudedAfter); }
    static EventInfo.RemoveDuration removeDuration(ContinuousInstance duration) {
        return new EventInfo.RemoveDuration(duration); }
    static EventInfo.TickDuration tickDuration(ContinuousInstance duration, int oldTickNum, int newTickNum) {
        return new EventInfo.TickDuration(duration, oldTickNum, newTickNum); }
    static EventInfo.NewMainTiming newMainTiming(MainTimingPoint timing, String name) {
        return new EventInfo.NewMainTiming(timing, name); }
    static EventInfo.NewSubTiming newSubTiming(SubTimingPoint timing, String name) {
        return new EventInfo.NewSubTiming(timing, name); }
    static EventInfo.SetOpportunity opportunitySet(SideID newOpportunityHolder) {
        return new EventInfo.SetOpportunity(newOpportunityHolder); }
    /// @param undisplacementPosition Should be the same as newPosition, unless this effect has a duration.
    static EventInfo.MoveCard moveCard(CardInstance moved, Position oldPosition, Position newPosition, Position undisplacementPosition) {
        return new EventInfo.MoveCard(moved, oldPosition, newPosition, undisplacementPosition); }
    static EventInfo.HalveHealth halveHealth(LivingObject target, int originalHealth, int newHealth, boolean roundedUp) {
        return new EventInfo.HalveHealth(target, originalHealth, newHealth, roundedUp); }
}
