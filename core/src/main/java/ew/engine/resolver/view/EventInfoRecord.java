package ew.engine.resolver.view;

import ew.engine.board.LivingObject;
import ew.engine.board.SideID;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.resolver.info.EventInfo;

import java.util.List;

public sealed interface EventInfoRecord {
    static EventInfoRecord of(EventInfo toView) {
        return switch (toView) {
            case EventInfo.FailedUse a -> new FailedUse();
            case EventInfo.NotUsed a -> new NotUsed();
            case EventInfo.Pass a -> new Pass();

            case EventInfo.collectionGain a -> new collectionGain(a.target().getInstanceID());
            case EventInfo.opportunitySet a -> new opportunitySet(a.newOpportunityHolder());
            case EventInfo.flameHalved a -> new flameHalved(a.target().getInstanceID());
            case EventInfo.etherealDouble a -> new etherealDouble(a.target().getInstanceID());
            case EventInfo.frozenRemoval a -> new frozenRemoval(a.target().getInstanceID());

            case EventInfo.None a -> new None();
            case EventInfo.Strength a -> new Strength(a.strength());
            case EventInfo.OnTarget a -> new OnTarget(a.target().object().getInstanceID(), of(a.payload()));
            case EventInfo.Target a -> new Target(a.object().getInstanceID());
            case EventInfo.Targets a -> new Targets(a.targets().stream()
                .map(e -> e.object().getInstanceID()).toList());
            case EventInfo.CounterGain a ->
                new CounterGain(a.type(), a.originalNumOfCounter(), a.newNumOfCounter());
            case EventInfo.CounterRemoved a ->
                new CounterRemoved(a.type(), a.originalNumOfCounter(), a.newNumOfCounter(), a.loss());
            case EventInfo.MaterialGain a -> new MaterialGain(a.originalMaterial(), a.materialGain(), a.newMaterial());
            case EventInfo.MaterialPay a ->
                new MaterialPay(a.originalMaterial(), a.materialOriginallyPaid(), a.materialActuallyPaid(), a.remainingMaterial());
            case EventInfo.Drawn a -> new Drawn(a.drawnFor().getInstanceID(), a.cardDrawn().getInstanceID(), a.removedFromGame());
            case EventInfo.Draws a -> new Draws(a.drawn().stream().map(EventInfoRecord::toDrawn).toList());
            case EventInfo.Damage a ->
                new Damage(a.startingDamage(), a.damage(), a.newHealth(), a.damageReduced(),
                    a.oldFortification(), a.newFortification());
            case EventInfo.Restoration a ->
                new Restoration(a.startingRestoration(), a.restoration(), a.newHealth(), a.restorationReduced(),
                    a.oldInfection(), a.newInfection());
            case EventInfo.SuccessfulPlacement a ->
                new SuccessfulPlacement(a.cardPlaced().getInstanceID(), a.zonePlacedOn().getInstanceID(),
                    a.usedThings().stream().map(LivingObject::getInstanceID).toList());
            case EventInfo.Unshroud a ->
                new Unshroud(a.target().getInstanceID(), a.shroudedBefore(), a.shroudedAfter());
            case EventInfo.RemoveDuration a -> new RemoveDuration(a.duration().effect().getEffectID());
            case EventInfo.TickDuration a -> new TickDuration(a.duration().effect().getEffectID(), a.oldTickNum(), a.newTickNum());
            case EventInfo.NewMainTiming a -> new NewMainTiming(a.timing(), a.name());
            case EventInfo.NewSubTiming a -> new NewSubTiming(a.timing(), a.name());
        };
    }
    /// So that Draws can properly map to Drawn for it to hold.
    static EventInfoRecord.Drawn toDrawn(EventInfo toView) {
        return toView.as(EventInfo.Drawn.class).map(a ->
            new Drawn(a.drawnFor().getInstanceID(), a.cardDrawn().getInstanceID(), a.removedFromGame())).orElseThrow();
    }

    // --- Terminal Values Info ---
    record FailedUse() implements EventInfoRecord { }
    record NotUsed() implements EventInfoRecord { }
    record Pass() implements EventInfoRecord { }

    // --- Used by the state to signify it's by the state ---
    record collectionGain(int target) implements EventInfoRecord { }
    record opportunitySet(SideID newOpportunityHolder) implements EventInfoRecord { }
    record flameHalved(int target) implements EventInfoRecord { }
    record etherealDouble(int target) implements EventInfoRecord { }
    record frozenRemoval(int target) implements EventInfoRecord { }

    // --- Event Info ---
    record None() implements EventInfoRecord { }
    record Strength(int strength) implements EventInfoRecord { }
    record OnTarget(int target, EventInfoRecord payload) implements EventInfoRecord { }
    record Target(int object) implements EventInfoRecord { }
    record Targets(List<Integer> targets) implements EventInfoRecord { }
    record CounterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) implements EventInfoRecord { }
    /// @param loss true if this is a "loss" by a rule, false if this was a willing removal.
    record CounterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) implements EventInfoRecord { }
    record MaterialGain(int originalMaterial, int materialGain, int newMaterial) implements EventInfoRecord { }
    record MaterialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) implements EventInfoRecord { }
    record Drawn(int drawnFor, int cardDrawn, boolean removedFromGame) implements EventInfoRecord { }
    record Draws(List<Drawn> drawn) implements EventInfoRecord { }
    record Damage(int startingDamage, int damage, int newHealth, int damageReduced, int oldFortification, int newFortification) implements EventInfoRecord { }
    record Restoration(int startingRestoration, int restoration, int newHealth, int restorationReduced, int oldInfection, int newInfection) implements EventInfoRecord { }
    record SuccessfulPlacement(int cardPlaced, int zonePlacedOn, List<Integer> usedThings) implements EventInfoRecord { }
    record Unshroud(int target, boolean shroudedBefore, boolean shroudedAfter) implements EventInfoRecord { }
    record RemoveDuration(int duration) implements EventInfoRecord { }
    record TickDuration(int duration, int oldTickNum, int newTickNum) implements EventInfoRecord { }
    record NewMainTiming(MainTimingPoint timing, String name) implements EventInfoRecord { }
    record NewSubTiming(SubTimingPoint timing, String name) implements EventInfoRecord { }
}
