
package ew.engine.cards.effects;

import ew.engine.board.effectInstance.*;
import ew.engine.board.state.Phase;
import ew.engine.resolver.info.ChangeInfo;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import static ew.engine.board.effectInstance.CounterType.*;
import static ew.engine.cards.effects.ChangeDetail.*;
import static ew.engine.resolver.Engine.isAttack;

/**
 * <p>Every possible effect change that can affect the GameState.
 *
 * <p>Resolution order (CR13.5.3, as extended for this engine):
 * 1 Pay, 2 Target, 3 Declare, 4 Reveal, 5 Unshroud, 6 Shuffle, 7 Discard, 8 Draw/Return, 9 Place,
 * 10 Search, 11 Excavate, 12 Displace, 13 Undisplace, 14 Ride, 15 Swap, 16 Warp, 17 Move, 18 Gain/Lose Material,
 * 19 Add Counters, 20 Remove Counters, 21 Change Attribute, 22 Restore, 23 Damage, 24 Send to Decisive,
 * 25 Destroy, 26 Change Control, 27 Become / Change User or Owner, 28 Add Effect, 29 Unreveal, 30 Shroud,
 * 31 Add Phase, 32 Skip Phase, 33 Remove Phase, 34 Put, 35 Change Owner, 36 Change/Remove Name, 37 Change Type,
 * 38 Change Target, 39 Change Effect, 40 Remove Effect, 41 Negate.
 */
public enum EffectChangeType {
    // --- 1 Pay ---
    PayMaterial(1, PayMaterial()),
    PayMaterialPer(1, PayMaterial()), // The same as PayMaterial, but gains the condition of MinCardThisCardUses, rather than MinMaterial.
    PayHealth(1),

    // --- 2 Target ---
    // All target effects should come from the Target class, unless the duration isn't until the end of the last resolution.
    MultiTarget(2), RandomMultiTarget(2, Random(MultiTarget)), // May target the same thing twice with 2+ targets. Other targets cannot.
    UniqueTarget(2), RandomUniqueTarget(2, Random(UniqueTarget)),
    TargetAll(2),
    AdjacentTarget(2),           // 2+ targets: each adjacent to a previous target
    AdjacentToOriginalTarget(2), // 2+ targets: each adjacent to the first target
    NonAdjacentTarget(2),        // 2+ targets: not adjacent to a previous target
    SameLaneTarget(2),           // 2+ targets: each in the same lane as the first target
    SameFileTarget(2),           // 2+ targets: each in the same file as the first target

    // --- 3 Declare/Choose ---
    DeclareNum(3),
    /// Declaring a lane declares each zone in that lane
    DeclareLane(3), DeclareThisLane(3), DeclareFile(3), DeclareThisFile(3),
    DeclareName(3), DeclareNonUniqueName(3),
    DeclareAttribute(3),
    DeclareDirection(3),
    DeclareOwnPile(3), DeclareOpponentsPile(3), DeclareBothPiles(3),
    // Refers to the number of choices to select from. Strength is the number of selections you get.
    ChooseFrom2(3, Choice(2)),
    ChooseFrom3(3, Choice(3)), ChooseFrom4(3, Choice(4)),
    ChooseFrom5(3, Choice(5)), ChooseFrom6(3, Choice(6)),
    RandomlyChooseFrom2(3, Random(ChooseFrom2)),
    RandomlyChooseFrom3(3, Random(ChooseFrom3)), RandomlyChooseFrom4(3, Random(ChooseFrom4)),
    RandomlyChooseFrom5(3, Random(ChooseFrom5)), RandomlyChooseFrom6(3, Random(ChooseFrom6)),
    OpponentChoosesFrom2(3, OpponentControls(ChooseFrom2)),
    OpponentChoosesFrom3(3, OpponentControls(ChooseFrom3)), OpponentChoosesFrom4(3, OpponentControls(ChooseFrom4)),
    OpponentChoosesFrom5(3, OpponentControls(ChooseFrom5)), OpponentChoosesFrom6(3, OpponentControls(ChooseFrom6)),

    // --- 4 Reveal ---
    Reveal(4), RevealAll(4),
    // --- 5 Unshroud ---
    Unshroud(5), UnshroudAll(5),
    /// Only for when a damaging target is put on a shrouded card
    targetUnshroud(5),
    // --- 6 Shuffle ---
    ShuffleCard(6), ShuffleDeck(6), ShuffleMaterial(6),
    // --- 7 Discard ---
    /// Should target the available cards in hand to discard.
    Discard(7), SendToDiscard(7), DiscardMaterial(7),
    // --- 8 Draw / return to hand ---
    /// Should target the commander who is drawing
    Draw(8), DrawFromOpponentsDeck(8), // Every valid commander target draws strength
    AddToHand(8),
    ReturnMaterialToHand(8),

    // --- 9 Place ---
    /// As the change portion of every PlaceCost, this change is what actually places the card.
    /// The target determines what types of zones the card can be placed on. Only targets zones.
    selfPlacementEffect(9),

    Place(9),
    PlaceFaceUp(9, PlaceFaceUp(Place)),
    PlaceShrouded(9, PlaceShrouded(Place)),
    PlaceAsToken(9), PlaceWith1Health(9),
    PlaceWithOnlyMaterialCost(9), PlaceAdjacentToThisCard(9), PlaceOnTarget(9),
    PlaceWithNoCost(9, PlaceNoCost()),
    PlaceWithNoCostShrouded(9, PlaceShrouded(PlaceWithNoCost)),
    PlaceWithNoCostOnTarget(9, PlaceNoCost()),
    /// Places 1 card, subtracting strength material from its placement cost, min 0.
    PlaceMinusStrengthMaterialMin0(9),
    /// Places 1 card, subtracting strength material from its placement cost, no min.
    PlaceMinusStrengthMaterialNoMin(9),
    /// Subtracts strength from material cost paid per card, min 0.
    PlaceAnyAmount(9),

    PlaceConspiracyToken(9, PlaceToken("ConspiracyToken")), PlaceTreeToken(9, PlaceToken("TreeToken")),
    PlaceAirToken(9, PlaceToken("AirToken")), PlaceScrapToken(9, PlaceToken("ScrapToken")),
    PlaceSporeToken(9, PlaceToken("SporeToken")), PlaceShrubToken(9, PlaceToken("ShrubToken")),
    PlaceSpiritToken(9, PlaceToken("SpiritToken")), PlacePilotFishToken(9, PlaceToken("PilotFishToken")),
    PlaceHillToken(9, PlaceToken("HillToken")), PlaceEchoToken(9, PlaceToken("EchoToken")),
    PlaceRatToken(9, PlaceToken("RatToken")), PlaceDemonToken(9, PlaceToken("DemonToken")),
    PlaceImitationToken(9, PlaceToken("ImitationToken")), PlaceLabSubject00Token(9, PlaceToken("LabSubject00Token")),
    PlaceSoulToken(9, PlaceToken("SoulToken")), PlaceOpenMindToken(9, PlaceToken("OpenMindToken")),
    PlacePureEnergyToken(9, PlaceToken("PureEnergyToken")), PlaceTravestyToken(9, PlaceToken("TravestyToken")),
    PlaceTargetNameToken(9), // Doesn't reference as the token is based off of the target.

    PlaceConspiracyTokenShrouded(9, PlaceShrouded(PlaceConspiracyToken)),

    PlaceUsingHand(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersCardsInHand)),
        PlaceUsingHandAndSelf(9, AndUsingSelf(PlaceUsingHand)),
        PlaceUsingHandAndSelfIn(9, AndUsingSelfIn(PlaceUsingHand)),
        PlaceUsingHandAndTarget(9, AndUsingTarget(PlaceUsingHand)),
    PlaceUsingYourCardsOnField(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersFieldCards)),
    PlaceUsingDestroyed(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersDestroyedCards)),
    PlaceUsingDiscard(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersDiscardedCards)),
    PlaceUsingDisplaced(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersDisplacedCards)),
    PlaceUsingDeck(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersDeck)),
    PlaceUsingDecisivePile(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersDecisivePileCards)),
    PlaceUsingCardsOnField(9, PlaceUsing(TargetType.PlacementCostCanBeMetByAnyFieldCards)),
    PlaceUsingOpponentsCardsOnField(9, PlaceUsing(TargetType.PlacementCostCanBeMetByOpponentsFieldCards)),
    PlaceUsingTarget(9, PlaceUsing(TargetType.PlacementCostCanBeMetByTargets)),
    PlaceUsingZonesYouControl(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersZones)),
    PlaceUsingHandOrWithEffect(9, PlaceUsing(TargetType.PlacementCostCanBeMetByUsersCardsInHandOrNormally)),

    // --- 10 Search ---
    /// Do not use of() to make a search effect, it has a duration which must remain consistent given by {@link EffectChange#Search(TargetType...)}.
    Search(10),
    // --- 11 Excavate ---
    /// Do not use of() to make an excavation effect, it has a duration which must remain consistent given by {@link EffectChange#Excavate(int)}.
    Excavate(11),
    /// Must have a duration which is at least EndOfLastResolution to do anything. {@code StopExcavationShuffling()} generates this minimum duration.
    NoShuffleAfterExcavation(11),
    // --- 12 Displace ---
    Displace(12), DisplaceAll(12), DisplaceMaterial(12),
    // --- 13 Undisplace ---
    Undisplace(13),
    // --- 14 Ride ---
    // Rideable effects target the cards that will ride a card.
    ThisCardRides(14),
    ThisCardRidesNoCost(14, RideNoCost(false)),
    ThisCardRidesNoCostWithRestrictions(14, RideNoCost(true)),
    TargetRides(14),
    TargetRidesNoCost(14, RideNoCost(false)),
    TargetRidesNoCostWithRestrictions(14, RideNoCost(true)),
    RideAdjacent(14),
    RideAdjacentNoCost(14, RideNoCost(false)),
    RideAdjacentNoCostWithRestrictions(14, RideNoCost(true)),
    // --- 15 Swap ---
    SwapSelf(15), SecretlySwapSelf(15, Secret(SwapSelf)),
    Swap2From(15), SecretlySwap2From(15, Secret(Swap2From)),
    /// If targeting multiple things, then swaps each target strength number of times.
    SwapTarget(15), SecretlySwapTarget(15, Secret(SwapTarget)),
    // --- 16 Warp ---
    /// Target the zones which can be warped to. Strength doesn't matter.
    WarpSelf(16),
    /// Target the zones which can be warped to. Strength determines the number of targets that can warp.
    WarpTarget(16),
    // --- 17 Move ---
    MoveForwards(17), MoveBackwards(17), MoveLeftOrRight(17), MoveLeft(17), MoveRight(17),
    MoveDeclaredDirection(17), MoveForwardsOrBackwards(17), MoveAnyDirection(17),
    MoveAllForwards(17),
    MoveAllDeclaredDirection(17),
    // --- 18 Gain / lose material ---
    GainMaterial(18), LoseMaterial(18),

    // --- 19 Add counters ---
    // Adds strength counters to one target
    AddEnergyCounters(19, AddCounters(Energy)), AddBountyCounters(19, AddCounters(Bounty)),
    AddScrapCounters(19, AddCounters(Scrap)), AddTideCounters(19, AddCounters(Tide)),
    AddRageCounters(19, AddCounters(Rage)), AddSturdyCounters(19, AddCounters(Sturdy)),
    AddSiGNLCounters(19, AddCounters(SiGNL)), AddTravelCounters(19, AddCounters(Travel)),
    AddFervorCounters(19, AddCounters(Fervor)), AddStorageCounters(19, AddCounters(Storage)),
    AddUndeadCounters(19, AddCounters(Undead)), AddVirtueCounters(19, AddCounters(Virtue)),
    AddSinCounters(19, AddCounters(Sin)), AddDreamCounters(19, AddCounters(Dream)),
    AddInjectionCounters(19, AddCounters(Injection)), AddVeilCounters(19, AddCounters(Veil)),
    AddOverchargeCounters(19, AddCounters(Overcharge)),

    AddFortificationCounters(19, AddCounters(Fortification)), AddFrozenCounters(19, AddCounters(Frozen)),
    AddFlameCounters(19, AddCounters(Flame)), AddInfectionCounters(19, AddCounters(Infection)),
    AddEtherealCounters(19, AddCounters(Ethereal)), AddMomentumCounters(19, AddCounters(Momentum)),
    AddDamageEcho(19, AddCounters(DamageEcho)), AddRestoreEcho(19, AddCounters(RestoreEcho)),
    CopyEcho(19),

    // Adds strength counters to every target
    AddAllEnergyCounters(19, AddAllCounters(Energy)), AddAllBountyCounters(19, AddAllCounters(Bounty)),
    AddAllScrapCounters(19, AddAllCounters(Scrap)), AddAllTideCounters(19, AddAllCounters(Tide)),
    AddAllRageCounters(19, AddAllCounters(Rage)), AddAllSturdyCounters(19, AddAllCounters(Sturdy)),
    AddAllSiGNLCounters(19, AddAllCounters(SiGNL)), AddAllTravelCounters(19, AddAllCounters(Travel)),
    AddAllFervorCounters(19, AddAllCounters(Fervor)), AddAllStorageCounters(19, AddAllCounters(Storage)),
    AddAllUndeadCounters(19, AddAllCounters(Undead)), AddAllVirtueCounters(19, AddAllCounters(Virtue)),
    AddAllSinCounters(19, AddAllCounters(Sin)), AddAllDreamCounters(19, AddAllCounters(Dream)),
    AddAllInjectionCounters(19, AddAllCounters(Injection)), AddAllVeilCounters(19, AddAllCounters(Veil)),
    AddAllOverchargeCounters(19, AddAllCounters(Overcharge)),

    AddAllFortificationCounters(19, AddAllCounters(Fortification)), AddAllFrozenCounters(19, AddAllCounters(Frozen)),
    AddAllFlameCounters(19, AddAllCounters(Flame)), AddAllInfectionCounters(19, AddAllCounters(Infection)),
    AddAllEtherealCounters(19, AddAllCounters(Ethereal)), AddAllMomentumCounters(19, AddAllCounters(Momentum)),
    AddAllDamageEcho(19, AddAllCounters(DamageEcho)), AddAllRestoreEcho(19, AddAllCounters(RestoreEcho)),

    // Adds counters to every used card
    AddRageCountersToMaterial(19),

    // --- 20 Remove counters ---
    RemoveCounters(20),
    RemoveEnergyCounters(20, RemoveCounters(Energy)), RemoveBountyCounters(20, RemoveCounters(Bounty)),
    RemoveScrapCounters(20, RemoveCounters(Scrap)), RemoveTideCounters(20, RemoveCounters(Tide)),
    RemoveRageCounters(20, RemoveCounters(Rage)), RemoveSturdyCounters(20, RemoveCounters(Sturdy)),
    RemoveSiGNLCounters(20, RemoveCounters(SiGNL)), RemoveTravelCounters(20, RemoveCounters(Travel)),
    RemoveFervorCounters(20, RemoveCounters(Fervor)), RemoveStorageCounters(20, RemoveCounters(Storage)),
    RemoveUndeadCounters(20, RemoveCounters(Undead)), RemoveVirtueCounters(20, RemoveCounters(Virtue)),
    RemoveSinCounters(20, RemoveCounters(Sin)), RemoveDreamCounters(20, RemoveCounters(Dream)),
    RemoveInjectionCounters(20, RemoveCounters(Injection)), RemoveVeilCounters(20, RemoveCounters(Veil)),
    RemoveOverchargeCounters(20, RemoveCounters(Overcharge)),

    RemoveFortificationCounters(20, RemoveCounters(Fortification)), RemoveFrozenCounters(20, RemoveCounters(Frozen)),
    RemoveFlameCounters(20, RemoveCounters(Flame)), RemoveInfectionCounters(20, RemoveCounters(Infection)),
    RemoveEtherealCounters(20, RemoveCounters(Ethereal)), RemoveMomentumCounters(20, RemoveCounters(Momentum)),
    RemoveEcho(20),
    RemoveDamageEcho(20, RemoveCounters(DamageEcho)), RemoveRestoreEcho(20, RemoveCounters(RestoreEcho)),

    RemoveCountersFromMaterial(20),
    // --- 21 Change Attribute ---
    ChangeAttributeToEther(21), ChangeAttributeToTarget(21),
    // --- 22 Restore ---
    Restore(22), DoubleHealth(22), RestoreAll(22),
    // --- 23 Damage ---
    Damage(23, DirectDamage()), DamageAll(23, DirectDamage()),
    HalveHealthRoundedUp(23), HalveHealthRoundedDown(23), RemoveHealthFromMaterial(23),
    // --- 24 Send to Decisive ---
    SendToDecisiveDeck(24), SendMaterialToDecisiveDeck(24),
    // --- 25 Destroy ---
    Destroy(25), SendToDestroyed(25), DestroyMaterial(25),
    // --- 26 Change Control ---
    /// Changes control, which allows the card to go back.
    GainControl(26),
    /// Sets control, "stronger" than GainControl
    ControllerBecomesThisCardsUser(26),
    // --- 27 Become / Change User or Owner ---
    UseActionOfCard(27),
    // --- 28 Add Effect ---
    GainOverclocked(28, EffectReference(Effect::OVERCLOCKED)),
    GainImmobile(28, EffectReference(x -> Effect.IMMOBILE())),
    ThisGainsActionOf(28), // of your choice if multiple
    ThisGainsRandomActionOf(28, Random(ThisGainsActionOf)),
    // --- 29 Unreveal ---
    Unreveal(29),
    // --- 30 Shroud ---
    /// Cards which do not have an unshroud effect are shroudable. You have to filter for that yourself.
    Shroud(30), ShroudAll(30),
    // --- 31 Add Phase --- (Phases are added after the current phase, needs a duration)
    AddDrawPhase(31, AddPhase(Phase.DRAW)), AddBuildPhase(31, AddPhase(Phase.BUILD)),
    AddCombatPhase(31, AddPhase(Phase.COMBAT)), AddAftermathPhase(31, AddPhase(Phase.AFTERMATH)),
    // --- 32 Skip Phase ---
    SkipDrawPhase(32, SkipPhase(Phase.DRAW)), SkipBuildPhase(32, SkipPhase(Phase.BUILD)),
    SkipCombatPhase(32, SkipPhase(Phase.COMBAT)), SkipAftermathPhase(32, SkipPhase(Phase.AFTERMATH)),
    SkipCurrentPhase(32),
    // --- 33 Remove Phase ---
    RemoveDrawPhase(33, RemovePhase(Phase.DRAW)), RemoveBuildPhase(33, RemovePhase(Phase.BUILD)),
    RemoveCombatPhase(33, RemovePhase(Phase.COMBAT)), RemoveAftermathPhase(33, RemovePhase(Phase.AFTERMATH)),
    RemoveCurrentPhase(33),
    // --- 34 Put ---
    PutOnTopOfDeck(34), PutOnBottomOfDeck(34),
    // --- 35 Change Owner ---
    OwnerBecomesThisCardsUser(35),
    // --- 36 Change / Remove Name ---
    AddDoomedToName(36), AddVolcanicToName(36), RemoveName(36), CopyTargetsName(36),
    // --- 37 Change Type ---
    ChangeToToken(37),
    // --- 38 Change Target ---
    ChangeToAnotherValidTarget(38),
    // --- 39 Change Effect ---

    // --- 40 Remove Effect ---
    /// Cannot remove place costs. Removes any one Effect of the target.
    RemoveEffect(40),
    // --- 41 Negate ---
    /// Negates every change of the livingObject
    Negate(41), RandomlyNegate(41, Random(Negate)),
    NegateAll(41),
    /// Choose a specific change to negate
    NegateAnyEffect(41), RandomlyNegateAnyEffect(41, Random(NegateAnyEffect)),

    // --- Effects that do things after ---
    // (Must be declared after other changes)
    AddToHandWith1Rage(8, ToDoAfter(EffectChangeType.AddRageCounters,
        target -> ChangeInfo.OnTarget(target, ChangeInfo.Strength(1)))),

    // --- Continuous effects ---

    // -(State)-
    // (Phase change effects in simult list above)
    GainTriggerOpportunity(0),

    // -(CommanderInstance)-
    Production(0),
    IncreaseHandSize(0),
    IncreaseDamagePerCardDrawn(0),

    // -(Card)-
    NotPlaceable(0),
    /// Should never be written, must only be defined using Effect.RIDEABLE
    Rideable(0),
    /// Cannot be selected for aftermath phase movement or move by an effect
    Immobile(0),
    NotShroudable(0),
    MustShroudWhenPlaced(0),

    // -(Zone)-
    CannotMoveOntoZone(0),
    CannotPlaceOnZone(0),

    // -(Card And Commander)-
    HalveDamageOn(0),
    UnaffectedByFlameCounters(0),
    UnaffectedByFrozenCounters(0),
    UnaffectedByInfectionCounters(0),
    /// Refers only to being not usable to place other cards
    NotUsable(0),
    NotTargetable(0),
    NotDamageable(0),
    NotRestoreable(0),
    NameCannotChange(0),
    CannotGainMoreThan7DreamCounters(0),

    // -(Living Object)-
    DoubleDamageOf(0),
    // Adds that it can be used in [position] - doesn't replace the normal activation position
    TriggerCanBeUsedInHand(0, AffectsEffect(EffectInstance.class,
        check -> check.getTypeInstance() == EffectType.Trigger // Is trigger
            && check.getInstanceConditions().stream() // Cannot be used in hand
            .noneMatch(condition ->
                condition.getTargetInstance().contains(TargetType.Self)
                    && condition.getTargetInstance().contains(TargetType.CardsInHand)))),
    ActivatableCanBeUsedInHand(0, AffectsEffect(EffectInstance.class,
        check -> check.getTypeInstance() == EffectType.Activatable // Is activatable
            && check.getInstanceConditions().stream() // Cannot be used in hand
            .noneMatch(condition ->
                condition.getTargetInstance().contains(TargetType.Self)
                    && condition.getTargetInstance().contains(TargetType.CardsInHand)))),
    RemovePlaceCost(0, AffectsEffect(EffectInstance.class,
        check -> check.getTypeInstance() == EffectType.PlaceCost)),
    /// Can be put on anything but the state.
    NotNegateable(0),

    // -(EffectInstance)-
    EffectNotNegateable(0),
    WhileDestroyedActivatableAlsoUsableWhileDiscarded(0, AffectsEffect(EffectInstance.class,
        check -> check.getInstanceConditions().stream() // Effect has condition
            .anyMatch(condition ->
                new HashSet<>(condition.getTargetInstance()) // That makes it look for itself in the destroyed pile
                    .containsAll(List.of(TargetType.Self, TargetType.CardsInDestroyedPile))))),
    RemoveNonMaterialPlacementRequirement(0, AffectsEffect(EffectInstance.class,
        check -> check.getTypeInstance() == EffectType.PlaceCost
            && check.getInstanceCost().stream().anyMatch(e -> !e.getTypeInstance().getDetail().has(PayMaterial.class)))),
    /// Only works on Effect
    ResetTimesUsed(0, AffectsEffect(EffectInstance.class,
        check -> true)),
    LowerTimesUsed(0, AffectsEffect(EffectInstance.class,
        check -> true)),

    // -(ConditionInstance)-
    LessRequiredInOpenField(0, AffectsEffect(ConditionInstance.class,
        cond -> cond.getTypeInstance() == ConditionType.MinThings // is MinThings
            && cond.getTargetInstance().contains(TargetType.OpenFieldZones))),
    DamagingCardRequirementAutoMet(0, AffectsEffect(ConditionInstance.class,
        check -> check.getTargetInstance().contains(TargetType.CardsJustDamaged))), // Has requirement to damage card

    // -(EffectChange)-
    IncreaseAttackDamage(0, AffectsEffect(EffectChangeInstance.class, change -> isAttack(change) // In in an action
        && change.getTypeInstance().getSimultType() == SimultType.Damage)),
    EditOpenMindTokenToBeForAnyToken(0, AffectsEffect(EffectObject.class,
        check -> check.getInstanceConditions().stream() // Object has condition on OpenMindToken
            .anyMatch(condition -> condition.getTargetInstance().contains(TargetType.NameOpenMindToken))
            || (check instanceof EffectStipulationObject obj // Or stipulation has targetType of OpenMindToken.
            && obj.getTargetInstance().contains(TargetType.NameOpenMindToken)))),
    /// Must have a duration of until the End Last Resolution.
    ExcavateAddSiGNLtoExcavatedCardBeforeShuffle(19, AffectsEffect(EffectChangeInstance.class,
        check -> check.getTypeInstance().getSimultType() == SimultType.Excavate)),
    ExcavateMore(11, AffectsEffect(EffectChangeInstance.class,
        check -> check.getTypeInstance().getSimultType() == SimultType.Excavate)),
    YouWouldNegateTargetAddThisCardToHand(8, And(ChangeInstead(() -> EffectChange.of(EffectChangeType.AddToHand, TargetType.ReplacementUser, 1)),
        AffectsEffect(EffectChangeInstance.class, check -> check.getTypeInstance().getSimultType() == SimultType.Negate))),
    WouldBeNegatedExceptByContinuousDestroyThisCard(25, And(ChangeInstead(() -> EffectChange.of(EffectChangeType.Destroy, TargetType.ReplacementUser, 1)),
        AffectsEffect(EffectChangeInstance.class, check -> check.getEffectFrom().getTypeInstance() != EffectType.Continuous
            && check.getTypeInstance().getSimultType() == SimultType.Negate))),


    // --- System Game Flow Changes ---
    matchStart(0), matchEnd(0), surrender(0),
    aftermathDiscard(0), frozenRemoval(0), flameRemoval(0), etherealDouble(0),
    clearJustHappened(0),
    // in turn order //
    setupAddOrDraw(0), setupAdd(0), setupDraw(0),
    draw4AndRetry(0),

    gainCollectionMaterial(0), drawPhaseDraw(8),
    setFirstOpportunity(0), startDrawPhase(0), endDrawPhase(0),

    startBuildPhase(0), beforeOpportunity(0), commanderOpportunity(0),
    pass(0), swapOpportunity(0), endBuildPhase(0),

    startCombatPhase(0), commanderLaneSelection(0), commanderActionListSelection(0),
    doNextAction(0), swapLaneSelector(0), endCombatPhase(0),

    startAftermathPhase(0), checkForWin(0),
    commanderAftermathMovement(0),
    endAftermathPhase(0),

    endOfTurn(0),

    // --- System Resolution Changes ---
    shuffleDeck(0), shuffleHand(0),
    setSubTimingStrategic(0), setSubTimingUnshroud(0), setSubTimingLastResolution(0), resetSubTimingPoint(0),
    /// For when a card would undisplace onto an occupied place
    systemDisplace(0),
    /// For when a card is no longer displaced by a duration
    systemUndisplace(13),
    /// For when a card gains more ethereal than health
    etherealDisplace(12),
    /// For when a commander gains more ethereal than health
    etherealHalve(0),
    removeFromGame(0), tickDuration(0), removeDuration(0),
    setController(0), setUser(0), setOwner(0),
    setName(0),
    /// For when a rider loses its rode card
    dismount(0),
    /// For when a non-rider is on the same zonePlacedOn as a rideable card, but not because they rode normally,
    /// they can immediately ride the card instead of being destroyed.
    forcedRide(0),
    /// For when two+ cards are on the same zonePlacedOn, and one can't ride the other
    rideDestruction(0),
    ///  For when the Max_Continuous_Resolution_Depth is reached
    maxResolutionReached(0),
    ;

    private final SimultType simultaneousType;
    private final ChangeDetail detail;
    private List<AffectingType> affectingType;

    EffectChangeType(int s) { this(s, None()); }
    EffectChangeType(int s, ChangeDetail detail) {
        this.simultaneousType = SimultType.get(s);
        this.detail = detail;
    }

    /** The extra information for changes in a family (which counter, which token...), or {@code ChangeDetail.None}. */
    public ChangeDetail getDetail() {
        return detail;
    }

    /**
     * The simultaneity number of this change in the Simultaneous Resolution Order (CR13.5.3).
     * 0 means the change is not part of the ordered resolution (continuous / system changes).
     */
    public SimultType getSimultType() {
        return simultaneousType;
    }

    /** The AffectingType of the change, used for continuous resolution. */
    public List<AffectingType> getAffectingType() {
        if (affectingType == null) affectingType = AffectingType.getAffectingTypes(this);
        return affectingType;
    }

    /** Returns whether the effectChangeType is a "Beginning" of a phase / the game. */
    public static boolean isBeginning(EffectChangeType typeCheck) {
        if (typeCheck == null) return false;
        return switch (typeCheck) {
            case startDrawPhase, startBuildPhase, startAftermathPhase, startCombatPhase, matchStart -> true;
            default -> false;
        };
    }

    /// @return {@code true} if the given type changes the position of affected cards
    public static boolean isPositionChanging(EffectChangeType typeCheck) {
        return switch (typeCheck.getSimultType()) {
            case Shuffle, Discard, Draw_ReturnToHand, Displace, SendToDecisive, Destroy -> true;
            default -> false;
        };
    }

    /** Returns every EffectChangeType whose SimultType matches with the given SimultType. */
    public static List<EffectChangeType> fromDeclaredSimult(SimultType type) {
        return Arrays.stream(values()).filter(e -> e.getSimultType() == type).toList();
    }

}
