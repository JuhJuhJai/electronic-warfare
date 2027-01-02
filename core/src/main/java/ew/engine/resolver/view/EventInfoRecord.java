package ew.engine.resolver.view;

import ew.engine.board.LivingObject;
import ew.engine.board.SideID;
import ew.engine.board.commanderInstance.PileType;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.cards.CardAttribute;
import ew.engine.resolver.info.EventInfo;

import java.util.List;

public sealed interface EventInfoRecord {
    static EventInfoRecord of(EventInfo toView) {
        return switch (toView) {
            // --- Terminal Values Info ---
            case EventInfo.MaxResolutionReached a -> new MaxResolutionReached(a.resolutionNum());
            case EventInfo.StartOfResolution ignored -> new StartOfResolution();
            case EventInfo.Surrendered a -> new Surrendered(a.surrendered().getInstanceID());
            case EventInfo.FailedUse ignored -> new FailedUse();
            case EventInfo.NotUsed ignored -> new NotUsed();
            case EventInfo.Pass ignored -> new Pass();
            case EventInfo.OptionalDeclined ignored -> new OptionalDeclined();

            // --- Used by the state to signify it's by game rules ---
            case EventInfo.ContinuousActive a -> new continuousActive(of(a.continuous()));
            case EventInfo.ShufflePile a -> new shufflePile(a.pile().type, a.pile().owner.toID(),
                a.newPositions().stream().map(LivingObject::getInstanceID).toList());
            case EventInfo.RetryForSetup ignored -> new retryForSetup();
            case EventInfo.collectionGain a -> new collectionGain(a.oldBase(), a.newBase(), a.bonusCollection(),
                a.removedByFirstTurn(), a.gaining().getInstanceID(), a.fromMinimum());
            case EventInfo.setOpportunity a -> new opportunitySet(a.newHolder().getSide());
            case EventInfo.flameHalved a -> new flameHalved(a.target().getInstanceID());
            case EventInfo.etherealDouble a -> new etherealDouble(a.target().getInstanceID());
            case EventInfo.etherealDisplace a -> new etherealDisplace(a.target().getInstanceID());
            case EventInfo.systemDisplace a -> new systemDisplace(a.target().getInstanceID());
            case EventInfo.frozenRemoval a -> new frozenRemoval(a.target().getInstanceID());
            case EventInfo.etherealHalve a -> new etherealHalve(a.target().getInstanceID());
            case EventInfo.aftermathDiscard a -> new aftermathDiscard(a.target().getInstanceID());
            case EventInfo.removedFromGame a -> new removedFromGame(a.target().getInstanceID());
            case EventInfo.dismount a -> new dismount(a.target().getInstanceID());
            case EventInfo.rideDestruction a -> new rideDestruction(a.target().getInstanceID());

            case EventInfo.ClearJustHappened ignored -> new ClearJustHappened();
            case EventInfo.SwapFirstOpportunity a ->
                new SwapFirstOpportunity(a.originalHolder().getSide(), a.newHolder().getSide());
            case EventInfo.SwapOpportunity a ->
                new SwapOpportunity(a.originalHolder().getSide(), a.newHolder().getSide());
            case EventInfo.SetFirstToPass a -> new SetFirstToPass(a.firstToPass().getSide());

            case EventInfo.SetFirstLaneSelector a -> new SetFirstLaneSelector(a.selector().getSide());
            case EventInfo.SetNewLaneSelector a -> new SetNewLaneSelector(a.newHolder().getSide());
            case EventInfo.SetSelectedLane a -> new SetSelectedLane(a.lane());

            // --- Event Info ---
            case EventInfo.None ignored -> new None();
            case EventInfo.AndInfo a ->
                new AndInfo(a.additional().stream().map(EventInfoRecord::of).toList(), of(a.payload()));
            case EventInfo.Strength a -> new Strength(a.strength());
            case EventInfo.OnTarget a -> new OnTarget(a.target().getInstanceID(), of(a.payload()));
            case EventInfo.Target a -> new Targets(a.targets().stream().map(LivingObject::getInstanceID).toList());
            case EventInfo.EffectReference a -> new EffectReference(a.reference().getEffectID());
            case EventInfo.CounterGain a ->
                new CounterGain(a.type(), a.originalNumOfCounter(), a.newNumOfCounter());
            case EventInfo.CounterRemoved a ->
                new CounterRemoved(a.type(), a.originalNumOfCounter(), a.newNumOfCounter(), a.loss());
            case EventInfo.MaterialGain a -> new MaterialGain(a.originalMaterial(), a.materialGain(), a.newMaterial());
            case EventInfo.MaterialPay a ->
                new MaterialPay(a.originalMaterial(), a.materialOriginallyPaid(), a.materialActuallyPaid(), a.remainingMaterial());
            case EventInfo.Damage a ->
                new Damage(a.startingDamage(), a.damage(), a.newHealth(), a.damageReduced());
            case EventInfo.HalveHealth a ->
                new HalveHealth(a.target().getInstanceID(), a.originalHealth(), a.newHealth(), a.roundedUp());
            case EventInfo.SetHealth a -> new SetHealth(a.target().getInstanceID(), a.originalHealth(), a.setHealth());
            case EventInfo.Destroy a -> new Destroy(a.destroyed().getInstanceID(), a.healthRemaining());
            case EventInfo.Restoration a ->
                new Restoration(a.startingRestoration(), a.restoration(), a.newHealth(), a.infectionReduction());
            case EventInfo.SuccessfulPlacement a ->
                new Placement(a.cardPlaced().getInstanceID(), a.zonePlacedOn().getInstanceID(), a.shrouded(),
                    a.usedThings().stream().map(LivingObject::getInstanceID).toList());
            case EventInfo.Shroud a -> new Shroud(a.target().getInstanceID());
            case EventInfo.Unshroud a -> new Unshroud(a.target().getInstanceID());
            case EventInfo.RemoveDuration a -> new RemoveDuration(a.duration().effect().getEffectID());
            case EventInfo.TickDuration a -> new TickDuration(a.duration().effect().getEffectID(), a.oldTickNum(), a.newTickNum());
            case EventInfo.NewMainTiming a -> new NewMainTiming(a.timing());
            case EventInfo.NewSubTiming a -> new NewSubTiming(a.timing());
            case EventInfo.MoveCard a ->
                new MoveCard(a.moved().getInstanceID(), new View.PositionView(a.oldPosition()),
                    new View.PositionView(a.newPosition()), new View.PositionView(a.undisplacementPosition()), a.newPriority());
            case EventInfo.FailedMove a -> new FailedMove(a.moved().getInstanceID(), new View.PositionView(a.attempted()));
            case EventInfo.Swap a -> new Swap(a.oneMoved().getInstanceID(), a.oneRider() == null ? 0 : a.oneRider().getInstanceID(),
                a.twoMoved().getInstanceID(), a.twoRider() == null ? 0 : a.twoRider().getInstanceID(),
                new View.PositionView(a.oneMovedTo()), new View.PositionView(a.twoMovedTo()));
            case EventInfo.FailedSwap a -> new FailedSwap(a.oneNotMoved().getInstanceID(), a.twoNotMoved().getInstanceID());
            case EventInfo.Warp a -> new Warp(a.warped().getInstanceID(), a.warpedRider() == null ? 0 : a.warpedRider().getInstanceID(),
                new View.PositionView(a.from()), new View.PositionView(a.to()));
            case EventInfo.FailedWarp a -> new FailedWarp(a.notWarped().getInstanceID(), new View.PositionView(a.notWarpedTo()));
            case EventInfo.ChangeTarget a -> new ChangeTarget(a.target().getInstanceID(), new View.TargetView(a.changed()),
                new View.PositionView(a.before()), new View.PositionView(a.after()), a.IDBefore(), a.IDAfter());
            case EventInfo.Negate a -> new Negate(a.target().getInstanceID());
            case EventInfo.NegateEffect a -> new NegateEffect(a.target().getEffectID());
            case EventInfo.Ride a -> new Ride(a.rider().getInstanceID(), a.rode().getInstanceID(), a.successful());

            // --- Declarations ---
            case EventInfo.Choice a -> new Choice(a.choice());
            case EventInfo.DeclaredAttribute a -> new DeclaredAttribute(a.attributes());
            case EventInfo.DeclaredDirection a -> new DeclaredDirection(a.directions());
            case EventInfo.DeclaredZones a -> new DeclaredZones(a.zones().stream().map(LivingObject::getInstanceID).toList());
            case EventInfo.DeclaredPile a -> new DeclaredPile(a.piles().stream().map(View.PileView::new).toList());
            case EventInfo.DeclaredName a -> new DeclaredName(a.names());
            case EventInfo.DeclaredNum a -> new DeclaredNum(a.nums());

            // --- Continuous ---
            case EventInfo.AddSiGNLCountersAtEndResolution a ->
                new AddSiGNLCountersAtEndResolution(a.user().getInstanceID(), a.strength());
            case EventInfo.NoShuffleAfterExcavation a -> new NoShuffleAfterExcavation(a.user().getInstanceID());
            case EventInfo.PreventedShuffleByContinuous a -> new PreventedShuffleByContinuous(a.prevented().getInstanceID());
            case EventInfo.IncreaseDamage a -> new IncreaseDamage(a.oldDamage(), a.newDamage(), new EffectReference(a.target().reference().getEffectID()));
            case EventInfo.ReplaceEffect a -> new ReplaceEffect(new Targets(List.of(a.replaced().getUser().getInstanceID())),
                new EffectReference(a.replaced().getEffectID()), new EffectReference(a.newEffect().getEffectID()));

            // --- Display ---
            case EventInfo.EffectInfo a ->
                new EffectInfo(a.costTarget().stream().map(LivingObject::getInstanceID).toList(),
                    a.effectTarget().stream().map(LivingObject::getInstanceID).toList(), of(a.other()));
            case EventInfo.IsSecret a -> new IsSecret(a.secret());
            case EventInfo.IsRandom a -> new IsRandom(a.random());
            case EventInfo.Identifier a -> new Identifier(a.good());
            case EventInfo.Unaffected a -> new Unaffected(a.unaffected());
        };
    }

    // --- Terminal Values Info ---
    record MaxResolutionReached(int resolutionNum) implements EventInfoRecord { }
    record StartOfResolution() implements EventInfoRecord { }
    record Surrendered(int surrendered) implements EventInfoRecord { }
    record FailedUse() implements EventInfoRecord { }
    record NotUsed() implements EventInfoRecord { }
    record Pass() implements EventInfoRecord { }
    record OptionalDeclined() implements EventInfoRecord { }

    // --- Used by the state to signify it's by game rules ---
    record continuousActive(EventInfoRecord continuous) implements EventInfoRecord { }
    record shufflePile(PileType pile, int commander, List<Integer> newPositions) implements EventInfoRecord { }
    record retryForSetup() implements EventInfoRecord { }
    record collectionGain(int oldBase, int newBase, int bonusCollection, int removedByFirstTurn, int gainingCommander, boolean fromMinimum) implements EventInfoRecord { }
    record opportunitySet(SideID newOpportunityHolder) implements EventInfoRecord { }
    record flameHalved(int target) implements EventInfoRecord { }
    record etherealDouble(int target) implements EventInfoRecord { }
    record etherealDisplace(int target) implements EventInfoRecord { }
    record systemDisplace(int target) implements EventInfoRecord { }
    record frozenRemoval(int target) implements EventInfoRecord { }
    record etherealHalve(int target) implements EventInfoRecord { }
    record aftermathDiscard(int target) implements EventInfoRecord { }
    record removedFromGame(int target) implements EventInfoRecord { }
    record dismount(int target) implements EventInfoRecord { }
    record rideDestruction(int target) implements EventInfoRecord { }

    record ClearJustHappened() implements EventInfoRecord { }
    record SwapFirstOpportunity(SideID originalHolder, SideID newHolder) implements EventInfoRecord { }
    record SwapOpportunity(SideID originalHolder, SideID newHolder) implements EventInfoRecord { }
    record SetFirstToPass(SideID firstToPass) implements EventInfoRecord { }

    record SetFirstLaneSelector(SideID selector) implements EventInfoRecord { }
    record SetNewLaneSelector(SideID newHolder) implements EventInfoRecord { }
    record SetSelectedLane(int lane) implements EventInfoRecord { }

    // --- Event Info ---
    record None() implements EventInfoRecord { }
    record AndInfo(List<EventInfoRecord> additional, EventInfoRecord payload) implements EventInfoRecord { }
    record Strength(int strength) implements EventInfoRecord { }
    record OnTarget(int target, EventInfoRecord payload) implements EventInfoRecord { }
    record Targets(List<Integer> targets) implements EventInfoRecord { }
    record EffectReference(int reference) implements EventInfoRecord { }
    record CounterGain(CounterType type, int originalNumOfCounter, int newNumOfCounter) implements EventInfoRecord { }
    /// @param loss {@code true} if this is a "loss" by a rule, false if this was a willing removal.
    record CounterRemoved(CounterType type, int originalNumOfCounter, int newNumOfCounter, boolean loss) implements EventInfoRecord { }
    record MaterialGain(int originalMaterial, int materialGain, int newMaterial) implements EventInfoRecord { }
    record MaterialPay(int originalMaterial, int materialOriginallyPaid, int materialActuallyPaid, int remainingMaterial) implements EventInfoRecord { }
    record Damage(int startingDamage, int damage, int newHealth, int damageReduced) implements EventInfoRecord { }
    record HalveHealth(int target, int originalHealth, int newHealth, boolean roundedUp) implements EventInfoRecord { }
    record SetHealth(int target, int originalHealth, int setHealth) implements EventInfoRecord { }
    record Destroy(int destroyed, int healthRemaining) implements EventInfoRecord { }
    record Restoration(int startingRestoration, int restoration, int newHealth, int infectionReduction) implements EventInfoRecord { }
    record Placement(int cardPlaced, int zonePlacedOn, boolean shrouded, List<Integer> usedThings) implements EventInfoRecord { }
    record Shroud(int target) implements EventInfoRecord { }
    record Unshroud(int target) implements EventInfoRecord { }
    record RemoveDuration(int duration) implements EventInfoRecord { }
    record TickDuration(int duration, int oldTickNum, int newTickNum) implements EventInfoRecord { }
    record NewMainTiming(MainTimingPoint timing) implements EventInfoRecord { }
    record NewSubTiming(SubTimingPoint timing) implements EventInfoRecord { }
    record MoveCard(int moved, View.PositionView oldPosition, View.PositionView newPosition, View.PositionView undisplacementPosition, int newPriority) implements EventInfoRecord { }
    record FailedMove(int moved, View.PositionView attempted) implements EventInfoRecord { }
    record Swap(int oneMoved, int oneRider, int twoMoved, int twoRider, View.PositionView oneMovedTo, View.PositionView twoMovedTo) implements EventInfoRecord { }
    record FailedSwap(int oneNotMoved, int twoNotMoved) implements EventInfoRecord { }
    record Warp(int warped, int warpedRider, View.PositionView from, View.PositionView to) implements EventInfoRecord { }
    record FailedWarp(int notWarped, View.PositionView notWarpedTo) implements EventInfoRecord { }
    record ChangeTarget(int target, View.TargetView changed, View.PositionView before, View.PositionView after, int IDBefore, int IDAfter) implements EventInfoRecord { }
    record Negate(int target) implements EventInfoRecord { }
    record NegateEffect(int effectID) implements EventInfoRecord { }
    record Ride(int rider, int rode, boolean successful) implements EventInfoRecord { }

    // --- Declarations ---
    record Choice(List<Integer> choices) implements EventInfoRecord { }
    record DeclaredAttribute(List<CardAttribute> attributes) implements EventInfoRecord { }
    record DeclaredDirection(List<Direction> directions) implements EventInfoRecord { }
    record DeclaredZones(List<Integer> zones) implements EventInfoRecord { }
    record DeclaredPile(List<View.PileView> piles) implements EventInfoRecord { }
    record DeclaredName(List<String> names) implements EventInfoRecord { }
    record DeclaredNum(List<Integer> nums) implements EventInfoRecord { }

    // --- Continuous ---
    record AddSiGNLCountersAtEndResolution(int user, int strength) implements EventInfoRecord { }
    record NoShuffleAfterExcavation(int user) implements EventInfoRecord { }
    record PreventedShuffleByContinuous(int prevented) implements EventInfoRecord { }
    record IncreaseDamage(int oldDamage, int newDamage, EffectReference target) implements EventInfoRecord { }
    record ReplaceEffect(Targets target, EffectReference replaced, EffectReference newEffect) implements EventInfoRecord { }

    // --- Display ---
    /// Used for GameChoice selection to give the player what the cost target and effect target are,
    /// as well as additional information of the EffectInstance.
    record EffectInfo(List<Integer> costTarget, List<Integer> effectTarget, EventInfoRecord other) implements EventInfoRecord { }
    /// @param random being {@code true} means that the effect was secret.
    record IsSecret(boolean random) implements EventInfoRecord { }
    /// @param random being {@code true} means that the effect was chosen randomly.
    record IsRandom(boolean random) implements EventInfoRecord { }
    /// @param good being {@code true} causes the effect to display as green to the user, while {@code false} causes it to display as red.
    record Identifier(boolean good) implements EventInfoRecord { }
    /// @param unaffected being true Causes the effect to display as nothing happening or being "blocked".
    record Unaffected(boolean unaffected) implements EventInfoRecord { }
}
