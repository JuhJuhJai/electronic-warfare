package ew.engine.cards.effects;

import ew.engine.board.LivingObject;
import ew.engine.cards.CardAttribute;

import static ew.engine.board.effectInstance.CounterType.*;
import static ew.engine.cards.effects.TargetClass.*;
import static ew.engine.cards.effects.TargetDetail.*;

/**
 * Enum of target params. Names resolved in match.
 * (Card, Commander, Zone, LivingObject) applies to a type of target based on its instance state.
 * Each has the class it can be (Living by default), which is checked before anything else about it.
 * Zone targets that aren't only zones also include the cards on the zones.
 */
public enum TargetType {
    // These targets are for Pattern Targets, referential to the lane|col position of the card using it.
    // In choosing available targets, these are INCLUSIVE.
    // f = forward, r = right, b = backwards, l = left.
    Zone3f3l, Zone3f2l, Zone3f1l, Zone3f, Zone3f1r, Zone3f2r, Zone3f3r,
    Zone2f3l, Zone2f2l, Zone2f1l, Zone2f, Zone2f1r, Zone2f2r, Zone2f3r,
    Zone1f3l, Zone1f2l, Zone1f1l, Zone1f, Zone1f1r, Zone1f2r, Zone1f3r,
    Zone3l,   Zone2l,   Zone1l,  ZoneSelf, Zone1r,  Zone2r,   Zone3r,
    Zone1b3l, Zone1b2l, Zone1b1l, Zone1b, Zone1b1r, Zone1b2r, Zone1b3r,
    Zone2b3l, Zone2b2l, Zone2b1l, Zone2b, Zone2b1r, Zone2b2r, Zone2b3r,
    Zone3b3l, Zone3b2l, Zone3b1l, Zone3b, Zone3b1r, Zone3b2r, Zone3b3r,

    None,
    All(Living),

    /// For continuous. Gets the card from the effect that chose the "Added By" for an EffectChangeInstance.
    ReplacementUser,

    WithMoreHealthThanOriginal,
    WithMoreEffectsThanOriginal,

    // Targets used when target isn't explicitly stated
    /// Only targets self. Main use is when self has a Condition, like being on the field.
    Self,
    NotSelf(Reverse(Self)),
    YouOwn, YouDontOwn(Reverse(YouOwn)),
    YouControl, YouDontControl(Reverse(YouControl)),
    YouUse, YouDontUse(Reverse(YouUse)),

    /// Only used for recursive targets (that use TargetDetail) which need to reference the original user of the target.
    OriginalSelf,

    Commanders(Commander),
    OpponentCommander(Commander, YouDontOwn),
    OwningCommander(Commander, YouOwn), // Cards the owner put in their deck / tokens they created
    UsingCommander(Commander, YouUse), // The Commander that pays the cost when the card isn't on the field (before being placed, activated in hand, etc.)
    PassedCommanders(Commander), // Commanders that have used the Pass during build phase
    NotPassedCommanders(Commander, Reverse(PassedCommanders)),

    // Specific ones
    /// As excavate targets the commander excavating, conditions on Excavate that depend on excavated cards must be on the commander.
    CommandersWithExcavatedCardsThatCanGainSiGNLCounters(Commander),

    Gamestate, // Used singularly, for something not owned by anything except the match (the current phase, for example)

    // Things that could potentially apply to cards as well as zones
    Revealed,
    NotRevealed(Reverse(Revealed)),

    /// "only" makes it so that these don't also target the cards on the zones.
    ZonesOnly(Zone),
    // Zone targets below include the cards on the zonePlacedOn.
    /// Every zone on the field, including the cards on them.
    FieldZones,
    OccupiedZones,
    UnoccupiedZones(Zone, Reverse(OccupiedZones)),
    ZonesOnYourSide,
    ZonesOnYourOpponentsSide, // Not the reverse since open field exists
    ZonesYouControl,
    ZonesYouDontControl(Zone, Reverse(ZonesYouControl)),

    OpenFieldZones,
    AttackZones,
    FrontlineZones,
    BacklineZones,
    ProductionZones,
    CloseProductionZones,
    FarProductionZones,

    AttackZonesAndOpenField(Compound(AttackZones, OpenFieldZones)),

    /// Mainly used for placement effects
    OnlyAttackZonesOnYourSide(Zone, ZonesOnYourSide, AttackZones),
    /// Mainly used for placement effects
    OnlyProductionZonesOnYourSide(Zone, ZonesOnYourSide, ProductionZones),
    /// For cards that can also be placed on Open Field
    OnlyAttackZonesOnYourSideAndOpenField(Zone, Compound(OnlyAttackZonesOnYourSide, OpenFieldZones)),

    YourBackline(Zone, OnlyAttackZonesOnYourSide, BacklineZones),
    YourFrontline(Zone, OnlyAttackZonesOnYourSide, FrontlineZones),
    YourFarProduction(Zone, OnlyProductionZonesOnYourSide, FarProductionZones),
    YourCloseProduction(Zone, OnlyProductionZonesOnYourSide, CloseProductionZones),
    TheOpenField(Zone, OpenFieldZones),

    /// Any zone type from production cards, and only attack zones for production cards. True for cards on the zone type as well.
    ThisCouldMoveOnto,

    /// Refers to everything on this card's zone, including this card's zone
    ThisZone, ExceptThisZone(Zone, Reverse(ThisZone)),
    ZonesAdjacentToThis,
    ZonesInThisLane,
    ZonesInThisFile,
    // Returns every zone in the direction, not in a straight line. More like a block. Doesn't include the zone the card is on.
    ZonesInFrontOfThis,
    ZonesBehindThis,
    ZonesToTheLeftOfThis,
    ZonesToTheRightOfThis,

    TargetsZone(UserTarget(ThisZone)),
    ExceptTargetsZone(Zone, Reverse(TargetsZone)),
    ZonesAdjacentToTarget(UserTarget(ZonesAdjacentToThis)),
    ZonesInTargetsLane(UserTarget(ZonesInThisLane)),
    ZonesInTargetsFile(UserTarget(ZonesInThisFile)),
    ZonesInFrontOfTarget(UserTarget(ZonesInFrontOfThis)),
    ZonesBehindTarget(UserTarget(ZonesBehindThis)),
    ZonesToTheLeftOfTarget(UserTarget(ZonesToTheLeftOfThis)),
    ZonesToTheRightOfTarget(UserTarget(ZonesToTheRightOfThis)),

    // Is legal for zones in two lines above and below / left and right, respectively
    ZonesAdjacentToThisLane,
    ZonesAdjacentToThisFile,

    // Specific
    ZonesAdjacentTo2PlusShroudedCards,

    // Card targets
    Cards(Card),
    ThisCard(Card),
    CardsExceptThisCard(Card, Reverse(ThisCard)),

    CardsYouOwn(Card, YouOwn),
    CardsYouDontOwn(Card, Reverse(CardsYouOwn)),
    CardsYouControl(Card, YouControl),
    CardsYouDontControl(Card, Reverse(CardsYouControl)),
    CardsYouUse(Card, YouUse),
    CardsYouDontUse(Card, Reverse(CardsYouUse)),

    AttackCards(Card),
    ProductionCards(Card),
    NormalCards(Card),
    DecisiveCards(Card), NotDecisiveCards(Card, Reverse(DecisiveCards)),
    TokenCards(Card), NotTokenCards(Card, Reverse(TokenCards)),

    HumanCards(Card, Attribute(CardAttribute.Human)),	ExceptHumanCards(Card, Reverse(HumanCards)),
    MachineCards(Card, Attribute(CardAttribute.Machine)), ExceptMachineCards(Card, Reverse(MachineCards)),
    RockCards(Card, Attribute(CardAttribute.Rock)),	ExceptRockCards(Card, Reverse(RockCards)),
    PlantCards(Card, Attribute(CardAttribute.Plant)),	ExceptPlantCards(Card, Reverse(PlantCards)),
    WindCards(Card, Attribute(CardAttribute.Wind)),	ExceptWindCards(Card, Reverse(WindCards)),
    WaterCards(Card, Attribute(CardAttribute.Water)),	ExceptWaterCards(Card, Reverse(WaterCards)),
    FlameCards(Card, Attribute(CardAttribute.Flame)),	ExceptFlameCards(Card, Reverse(FlameCards)),
    BeastCards(Card, Attribute(CardAttribute.Beast)),	ExceptBeastCards(Card, Reverse(BeastCards)),
    DivineCards(Card, Attribute(CardAttribute.Divine)), ExceptDivineCards(Card, Reverse(DivineCards)),
    GhoulCards(Card, Attribute(CardAttribute.Ghoul)),	ExceptGhoulCards(Card, Reverse(GhoulCards)),
    EtherCards(Card, Attribute(CardAttribute.Ether)),	ExceptEtherCards(Card, Reverse(EtherCards)),
    RitualCards(Card, Attribute(CardAttribute.Ritual)), ExceptRitualCards(Card, Reverse(RitualCards)),

    CardsWithTheSameAttributeAsTarget(Card),
    CardsAdjacentToThisCard(Card, ZonesAdjacentToThis),

    CardsOnTheField(Card, FieldZones),
    CardsInHand(Card),
    CardsInDeck(Card),
    CardsInDecisiveDeck(Card),
    CardsInDestroyedPile(Card),
    CardsInDiscardPile(Card),
    CardsInDisplacedPile(Card),

    CardsNotOnTheField(Card, Reverse(CardsOnTheField)),
    CardsNotInHand(Card, Reverse(CardsInHand)),
    CardsNotInDeck(Card, Reverse(CardsInDeck)),
    CardsNotInDecisiveDeck(Card, Reverse(CardsInDecisiveDeck)),
    CardsNotDestroyed(Card, Reverse(CardsInDestroyedPile)),
    CardsNotDiscarded(Card, Reverse(CardsInDiscardPile)),
    CardsNotDisplaced(Card, Reverse(CardsInDisplacedPile)),

    CardsInYourHand(Card, CardsInHand, CardsYouUse),
    CardsInYourDeck(Card, CardsInDeck, CardsYouUse),
    CardsInYourDecisiveDeck(Card, CardsInDecisiveDeck, CardsYouUse),
    CardsInYourDestroyedPile(Card, CardsInDestroyedPile, CardsYouUse),
    CardsInYourDiscardPile(Card, CardsInDiscardPile, CardsYouUse),
    CardsInYourDisplacedPile(Card, CardsInDisplacedPile, CardsYouUse),

    FaceUpCards(Card),
    FaceDownCards(Card, Reverse(FaceUpCards)),
    ShroudableCards(Card), ShroudableOrZone(Compound(ShroudableCards, ZonesOnly)),
    /// Refers to the Unshroud effect, minus whether the card was just unshrouded.
    CardsWithPossibleLegalUnshroud(Card),
    ShroudableCardsWithPossibleLegalUnshroud(Card, ShroudableCards, CardsWithPossibleLegalUnshroud),
    ShroudedCards(Card),
    CardsShroudedThisTurn(Card),
    CardsNotShroudedThisTurn(Card, Reverse(CardsShroudedThisTurn)),
    RevealedCards(Card, Cards, Revealed),
    NotRevealedCard(Card, Reverse(RevealedCards)),
    /// Refers to isDestroyed state, which is only true for destroyed cards on the field.
    DestroyedCardsOnField(Card),
    NotDestroyedCardsOnField(Card, Reverse(DestroyedCardsOnField)),
    Destroyed(Card, Compound(DestroyedCardsOnField, CardsInDestroyedPile)),
    RidingCards(Card), NotRidingCards(Card, Reverse(RidingCards)),
    /// Refers to cards whose position has RideState RODE
    RodeCards(Card), NotRodeCards(Card, Reverse(RodeCards)),
    /// Refers to cards whose ThisCardsRider isn't null.
    CardsWithARider(Card), CardsWithoutARider(Card, Reverse(CardsWithARider)),

    CardsThatCanMoveForwards(Card),
    CardsThatCanMoveBackwards(Card),
    CardsThatCanMoveLeft(Card),
    CardsThatCanMoveRight(Card),
    CardsThatCanMoveForwardsOrBackwards(Card),
    CardsThatCanMoveLeftOrRight(Card),
    /// Orthogonal
    CardsThatCanMoveAnyDirection(Card),

    CardsWithSpaceToBePlaced(Card),
    CardsWithSpaceToBePlacedAfterUse(Card),

    ExcavatedCards(Card),
    SearchedCards(Card),
    NotSearchedCards(Card, Reverse(SearchedCards)),

    // Specific targets.
    HumanCardsYouControl(Card, CardsYouControl, HumanCards),
    Zones1ZoneInFrontOfHumanCardsYouControl(Zone, FromTarget(HumanCardsYouControl, Zone1f)),

    // Checks "Just Happened"
    CardsJustDestroyed(Card),
    CardsJustDiscarded(Card),
    CardsJustDisplaced(Card),
    CardsJustPlaced(Card),

    CardsJustDestroyedExceptByAttack(Card),
    CardsJustDestroyedByOpponent(Card),
    CardsJustDestroyedOrDiscarded(Card, Compound(CardsJustDestroyed, CardsJustDiscarded)),
    CardsJustDestroyedExceptByAttackOrDiscarded(Card, Compound(CardsJustDestroyedExceptByAttack, CardsJustDiscarded)),

    CardsJustUnshrouded(Card),
    JustActivated,
    JustTriggered,
    JustActed,
    JustUsedEffect,

    CardsJustRestored(Card),
    CardsJustDamaged(Card),
    CardsJustDrawn(Card),

    /// By a place cost
    JustUsed,

    // Further duration
    CardsUnshroudedThisPhase(Card),
    DamagedThisPhase(Card),
    RestoredThisPhase(Card),

    // Named Targets
    NameOpenMindToken(Card, Name("Open Mind Token")),
    NameConscript(Card, Name("Conscript")),

    // Rideability checks
    RideableCards(Card),
    RideableCardsWithoutARider(Card),
    /// Does NOT check whether the rideable's cost can be paid
    CardsWhoseRideableTargetsThis(Card),
    CardsWhoseRideableCostCanBePaidByThis(Card),
    /// Equivalent to CardsWhoseRideableTargetsThis and CardsWhoseRideableCostCanBePaidByThis
    CardsThisCardCanRide(Card),

    CardsThatCanRideAnAdjacentCard(Card, TargetHas(CardsAdjacentToThisCard, CardsThisCardCanRide)),
    CardsThatCanRideThisCard(Card, TargetHas(OriginalSelf, CardsThisCardCanRide)),

    // Counter checks
    WithCounters,
    WithoutCounters,

    WithFortificationCounters(With(Fortification)), WithFrozenCounters(With(Frozen)), WithFlameCounters(With(Flame)),
    WithInfectionCounters(With(Infection)), WithEtherealCounters(With(Ethereal)),
    WithEchoCounters,
    WithMomentumCounters(With(Momentum)),

    WithEnergyCounters(With(Energy)), WithBountyCounters(With(Bounty)), WithScrapCounters(With(Scrap)),
    WithTideCounters(With(Tide)), WithRageCounters(With(Rage)), WithSturdyCounters(With(Sturdy)),
    WithSiGNLCounters(With(SiGNL)), WithTravelCounters(With(Travel)), WithFervorCounters(With(Fervor)),
    WithStorageCounters(With(Storage)), WithUndeadCounters(With(Undead)), WithVirtueCounters(With(Virtue)),
    WithSinCounters(With(Sin)), WithDreamCounters(With(Dream)), WithInjectionCounters(With(Injection)),
    WithVeilCounters(With(Veil)), WithOverchargeCounters(With(Overcharge)),

    CanGainCounters,
    CanGainFortificationCounters(CanGain(Fortification)), CanGainFrozenCounters(CanGain(Frozen)), CanGainFlameCounters(CanGain(Flame)),
    CanGainInfectionCounters(CanGain(Infection)), CanGainEtherealCounters(CanGain(Ethereal)),
    CanGainEchoCounters,
    CanGainMomentumCounters(CanGain(Momentum)),

    CanGainEnergyCounters(CanGain(Energy)), CanGainBountyCounters(CanGain(Bounty)), CanGainScrapCounters(CanGain(Scrap)),
    CanGainTideCounters(CanGain(Tide)), CanGainRageCounters(CanGain(Rage)), CanGainSturdyCounters(CanGain(Sturdy)),
    CanGainSiGNLCounters(CanGain(SiGNL)), CanGainTravelCounters(CanGain(Travel)), CanGainFervorCounters(CanGain(Fervor)),
    CanGainStorageCounters(CanGain(Storage)), CanGainUndeadCounters(CanGain(Undead)), CanGainVirtueCounters(CanGain(Virtue)),
    CanGainSinCounters(CanGain(Sin)), CanGainDreamCounters(CanGain(Dream)), CanGainInjectionCounters(CanGain(Injection)),
    CanGainVeilCounters(CanGain(Veil)), CanGainOverchargeCounters(CanGain(Overcharge)),

    CanLoseCounters,
    CanLoseFortificationCounters(CanLose(Fortification)), CanLoseFrozenCounters(CanLose(Frozen)), CanLoseFlameCounters(CanLose(Flame)),
    CanLoseInfectionCounters(CanLose(Infection)), CanLoseEtherealCounters(CanLose(Ethereal)), CanLoseMomentumCounters(CanLose(Momentum)),
    CanLoseEchoCounters,

    CanLoseEnergyCounters(CanLose(Energy)), CanLoseBountyCounters(CanLose(Bounty)), CanLoseScrapCounters(CanLose(Scrap)),
    CanLoseTideCounters(CanLose(Tide)), CanLoseRageCounters(CanLose(Rage)), CanLoseSturdyCounters(CanLose(Sturdy)),
    CanLoseSiGNLCounters(CanLose(SiGNL)), CanLoseTravelCounters(CanLose(Travel)), CanLoseFervorCounters(CanLose(Fervor)),
    CanLoseStorageCounters(CanLose(Storage)), CanLoseUndeadCounters(CanLose(Undead)), CanLoseVirtueCounters(CanLose(Virtue)),
    CanLoseSinCounters(CanLose(Sin)), CanLoseDreamCounters(CanLose(Dream)), CanLoseInjectionCounters(CanLose(Injection)),
    CanLoseVeilCounters(CanLose(Veil)), CanLoseOverchargeCounters(CanLose(Overcharge)),


    AffectedByFlameCounters(AffectedBy(Flame)), AffectedByFrozenCounters(AffectedBy(Frozen)), AffectedByInfectionCounters(AffectedBy(Infection)),

    // Checks for HAVING the type of effect, not whether it's legal.
    HasMaterialCost(Card),
    /// Doesn't count material cost
    HasEffect,
    HasUnshroud(HasEffect(EffectType.Unshroud)),
    HasPlaced(HasEffect(EffectType.Placed)),
    HasContinuous(HasEffect(EffectType.Continuous)),
    HasTrigger(HasEffect(EffectType.Trigger)),
    HasActivate(HasEffect(EffectType.Activatable)),
    HasAction(HasEffect(EffectType.Action)),

    // Placement cost checks
    PlacementCostIsMet(Card), // by the user of the checked card
    CanBePlacedFaceUp(Card),
    CanBePlacedFaceUpOrZone(Compound(CanBePlacedFaceUp, ZonesOnly)),

    /// For cards that are used by an change that places cards.
    /// Cards that can be used are stored in the target of the card that places cards.
    CurrentlyUsable,

    // PlacementCostCanBeMet excludes the card that would be placed from using itself.
    PlacementCostCanBeMetByUsersFieldCards(Card), PlacementCostCanBeMetByUsersFieldCardsOrNormally(Card, OrNormal()),
    PlacementCostCanBeMetByUsersCardsInHand(Card), PlacementCostCanBeMetByUsersCardsInHandOrNormally(Card, OrNormal()),
    PlacementCostCanBeMetByUsersDestroyedCards(Card),
    PlacementCostCanBeMetByUsersDiscardedCards(Card),
    PlacementCostCanBeMetByUsersDisplacedCards(Card),
    PlacementCostCanBeMetByUsersDeck(Card),
    PlacementCostCanBeMetByUsersDecisivePileCards(Card),
    PlacementCostCanBeMetByTargets(Card),
    PlacementCostCanBeMetByAnyFieldCards(Card),
    PlacementCostCanBeMetByOpponentsFieldCards(Card),
    PlacementCostCanBeMetByUsersZones(Card),

    // Declared types are used when a Declaration is made beforehand. Refers to the declared of the user only.
    // Every declaration should have a duation of AT LEAST the end of last resolution.
    DeclaredName,
    DeclaredAttribute,
    DeclaredPile,
    /// Includes the cards on the declared zone
    DeclaredZones,
    CardsOnDeclaredZones(DeclaredZones, Cards),
    OnlyDeclaredZones(DeclaredZones, ZonesOnly),
    /// Doesn't keep targets which are in the same lane/file
    InDeclaredDirectionFromSelf,

    // A Target that mentions Target is used when a TargetField or TargetOffField is explicitly stated before
    Target,
    /// Refers to the first target in the list of something's targets.
    FirstTarget, SecondTarget,
    ExceptUsersTargets(Reverse(Target)),
    CardsExceptUsersTargets(Card, Reverse(Target)),
    /// True for cards that are currently targeting something and who are able to choose a different target
    HasOtherAvailableTargets,
    Targeting(IsTargeting(All)),
    TargetingThis(IsTargeting(Self)),
    TargetingThisDeclaredZones(IsTargeting(DeclaredZones)),
    TargetingThisLane(IsTargeting(ZonesInThisLane)),
    TargetingThisFile(IsTargeting(ZonesInThisFile)),

    /// For cards that do something to a previous target, refers to a non-implicit target
    LastSuccessfulTarget, // E.g. place a card, and if you do, this card rides that placed card
    /// Checks for which change in the continuous duration this originates from, then finds it's target(s).
    ThisDurationTarget,
    /// Refers to everything that is being targeted by another thing
    Targeted(FromTarget(Cards, Target)),

    CardsThisTargetCanRide(Card, FromTarget(Target, CardsThisCardCanRide)),

    // Continuous checks, all automatically placed on changes.
    // These all have individual functions that take active continuous in Engine.
    // They may also require a state of the object (isUnshroudable only allows shrouded object)
    isTargetable,
    isPlaceable(Card),
    isDamageable, // Also commander
    isRestorable,
    /// Cards without an unshroud effect are shroudable.
    isShroudable(Card),
    isUnshroudable(Card),
    isRevealable(Card),
    isUnrevealable(Card),
    /// True for cards on the field that are swappable and whose zones can be swapped from.
    isSwappable(Card),
    /// True for zones that can be warped to and for cards that are warpable.
    isWarpable,
    isMoveable(Card), // doesn't have immobile
    isDestroyable(Card),
    isDiscardable(Card),
    isDisplaceable(Card),
    isSearchable(Card),
    isNegatable, hasNegatableEffect,
    canDeclare,
    canChoose,
    canAddToHand(Card),
    canGainMinStrengthDreamCounters,

    // Commander
    canGainMaterial(Commander),
    canDraw(Commander); // Is true even with an empty deck. Draw effects instead deal damage.

    private final Class<? extends LivingObject> livingType;
    private final TargetDetail detail;

    TargetType() { this(Living, None()); }
    TargetType(Class<? extends LivingObject> livingType) { this(livingType, None()); }
    TargetType(TargetType... from) { this(Living, Abbreviation(from)); }
    TargetType(Class<? extends LivingObject> livingType, TargetType... from) { this(livingType, Abbreviation(from)); }
    TargetType(TargetDetail detail) { this(Living, detail); }
    TargetType(Class<? extends LivingObject> livingType, TargetDetail detail) {
        this.livingType = livingType;
        this.detail = detail;
    }

    /// The class of LivingObject this target type can be. Anything else is removed before the rest of its check.
    /// (e.g. UnoccupiedZones is only zones, so it isn't everything that isn't on an occupied zone)
    public Class<? extends LivingObject> getLivingType() {
        return livingType;
    }

    /** The extra information for targets about one counter, or {@code TargetDetail.None}. */
    public TargetDetail getDetail() {
        return detail;
    }

    /** Returns true if the target is a pattern target. */
    public static boolean isPatternTarget(TargetType check) {
        return check.ordinal() <= 48; // This is fine because nothing will ever go behind the 48 targetType.
    }
}
