package ew.engine.cards.effects;

/**
 * Enum of target params. Names resolved in match.
 * (Card, Commander, Zone, LivingObject) applies to a type of target based on its instance state.
 */
public enum TargetType {
    // These targets are for Pattern Targets, referential to the lane|col position of the card using it.
    // In choosing available targets, these are INCLUSIVE.
    // ...damn I've gotta get more creative with patterns.
    // f = forward, r = right, b = backwards, l = left.
    Zone3f3l, Zone3f2l, Zone3f1l, Zone3f, Zone3f1r, Zone3f2r, Zone3f3r,
    Zone2f3l, Zone2f2l, Zone2f1l, Zone2f, Zone2f1r, Zone2f2r, Zone2f3r,
    Zone1f3l, Zone1f2l, Zone1f1l, Zone1f, Zone1f1r, Zone1f2r, Zone1f3r,
    Zone3l,   Zone2l,   Zone1l,  ZoneSelf, Zone1r,  Zone2r,   Zone3r,
    Zone1b3l, Zone1b2l, Zone1b1l, Zone1b, Zone1b1r, Zone1b2r, Zone1b3r,
    Zone2b3l, Zone2b2l, Zone2b1l, Zone2b, Zone2b1r, Zone2b2r, Zone2b3r,
    Zone3b3l, Zone3b2l, Zone3b1l, Zone3b, Zone3b1r, Zone3b2r, Zone3b3r,

    // Doesn't target anything.
    None,

    // A Target that mentions Target is used when a TargetField or TargetOffField is explicitly stated before
    Target,
    ExceptUsersTargets,
    OccupyingTargetsZone,
    /// Refers to everything that is being targeted by another thing
    Targeted,
    /// Refers to everything that is currently targeting something
    Targeting,

    TargetingZonesInDeclaredLane, // Basically exclusively for Wind Magician

    // Declared types also are used when a Declaration is made beforehand.
    /// Checks the original name declared, other declarations are instanced
    DeclaredName,
    DeclaredAttribute,
    DeclaredPile,
    InDeclaredDirectionFromSelf, // Doesn't keep targets which are in the same lane/file

    // Targets used when target isn't explicitly stated
    /// Only targets self. Main use is when self has a Condition, like being on the field.
    Self,
    NotSelf,
    /// Appends self to whatever the rest of the target is.
    SelfAnd,

    Commanders,
    OpponentCommander,

    OwningCommander, // Cards the owner put in their deck / tokens they created
    ControllingCommander, // Cards that are on the field
    UsingCommander, // The Commander that pays the cost when the card isn't on the field (before being placed, activated in hand, etc.)

    Gamestate, // Used singularly, for something not owned by anything except the match (the current phase, for example)

    // "only" makes it so that these don't also target the cards on the zones.
    ZonesOnly,
    /// Mainly used for placement effects
    OnlyAttackZonesOnYourSide,
    /// For cards that can also be placed on Open Field
    OnlyAttackZonesOnYourSideAndOpenField,
    /// Mainly used for placement effects
    OnlyProductionZonesOnYourSide,
    // Zone targets below include the cards on the zonePlacedOn.
    FieldZones,
    OccupiedZones,
    OccupyingThisZone, // Targets every card with the same onField position as this card
    UnoccupiedZones,
    ZonesOnYourSide,
    ZonesOnYourOpponentsSide,
    ZonesYouControl,
    ZonesYouDontControl,

    OpenFieldZones,
    AttackZones,
    FrontlineZones,
    BacklineZones,
    ProductionZones,
    CloseProductionZones,
    FarProductionZones,

    ThisZone,
    ExceptThisZone,
    ZonesAdjacentToThis,
    ZonesInThisLane,
    ZonesInThisFile,
    ZonesInFrontOfThis,
    ZonesBehindThis,
    ZonesToTheLeftOfThis,
    ZonesToTheRightOfThis,

    TargetsZone,
    ExceptTargetsZone,
    ZonesAdjacentToTarget,
    ZonesInTargetsLane,
    ZonesInTargetsFile,
    ZonesInFrontOfTarget,
    ZonesBehindTarget,
    ZonesToTheLeftOfTarget,
    ZonesToTheRightOfTarget,

    ZonesAdjacentToThisLane, // Excludes the lane "this" is in
    ZonesAdjacentToThisFile, // Excludes the file "this" is in

    // Specific targets.
    Zones1ZoneInFrontOfHumanCardsYouControl,

    // Card targets
    Cards,
    CardsExceptThisCard,

    CardsYouOwn,
    CardsYouDontOwn,
    CardsYouControl,
    CardsYouDontControl,
    CardsYouUse,
    CardsYouDontUse,

    AttackCards,
    ProductionCards,
    DecisiveCards,
    TokenCards,

    HumanCards,	ExceptHumanCards,
    MachineCards, ExceptMachineCards,
    RockCards,	ExceptRockCards,
    PlantCards,	ExceptPlantCards,
    WindCards,	ExceptWindCards,
    WaterCards,	ExceptWaterCards,
    FlameCards,	ExceptFlameCards,
    BeastCards,	ExceptBeastCards,
    DivineCards, ExceptDivineCards,
    GhoulCards,	ExceptGhoulCards,
    EtherCards,	ExceptEtherCards,
    RitualCards, ExceptRitualCards,
    CardsWithTheSameAttributeAsTarget,

    FaceUpCards,
    FaceDownCards,
    ShroudableCards,
    ShroudedCards,
    CardsShroudedThisTurn,
    CardsNotShroudedThisTurn,
    RevealedCards,
    UnrevealedCards,
    DestroyedCards, // refers to destroyed cards on the field, their isDestroyed state.
    NotDestroyedCards, // refers to cards on the field that aren't destroyed
    RidingCards,
    RodeCards, CardsWithARider,

    CardsOnTheField,
    CardsInHand,
    CardsInDeck,
    CardsInDecisiveDeck,
    CardsInDestroyedPile,
    CardsInDiscardPile,
    CardsInDisplacedPile,
    CardsInTheSamePile,

    CardsNotOnTheField,
    CardsNotInHand,
    CardsNotInDeck,
    CardsNotInDecisiveDeck,
    CardsNotDestroyed,
    CardsNotDiscarded,
    CardsNotDisplaced,
    CardsNotInTheSamePile,

    CardsThatCanMoveForwards,
    CardsThatCanMoveBackwards,
    CardsThatCanMoveLeft,
    CardsThatCanMoveRight,
    CardsThatCanMoveForwardsOrBackwards,
    CardsThatCanMoveLeftOrRight,
    /// Orthogonal
    CardsThatCanMoveAnyDirection,

    CardsWithSpaceToBePlaced,
    CardsWithSpaceToBePlacedAfterUse,

    ExcavatedCards,
    SearchedCards,

    // Checks "Just Happened"
    CardsJustDestroyed,
    CardsJustDiscarded,
    CardsJustDisplaced,
    CardsJustDestroyedOrDiscarded,
    CardsJustDestroyedExceptByAttack,
    CardsJustDestroyedExceptByAttackOrDiscarded,
    CardsJustDestroyedExceptByOpponent,
    CardsJustPlaced,
    CardsJustUnshrouded,
    JustActivated,
    JustTriggered,
    JustActed,
    JustUsedEffect,

    CardsJustRestored,
    CardsJustDamaged,
    CardsJustDrawn,


    // Named Targets
    OpenMindTokenName,
    ConscriptName,

    // Things that could potentially apply to cards as well as zones
    Revealed,
    NotRevealed,

    // Rideability checks
    RideableCards,
    RideableCardsWithoutARider,
    RideableCardsWhoseRideableCostCanBePaidByUser,
    CardsThatCanRideAnAdjacentCard, // CardsAdjacentToARideableCardWithNoRiderANDWhoseRideableCostCanBePaidByUser
    CardsThatCanRideThisTarget,

    // Counter checks
    WithCounters,
    WithoutCounters,

    WithFortificationCounters, WithFrozenCounters, WithFlameCounters,
    WithInfectionCounters, WithEtherealCounters, WithEchoCounters,
    WithMomentumCounters,

    WithEnergyCounters, WithBountyCounters, WithScrapCounters, WithTideCounters,
    WithRageCounters, WithSturdyCounters, WithSiGNLCounters, WithTravelCounters,
    WithFervorCounters, WithStorageCounters, WithUndeadCounters, WithVirtueCounters,
    WithSinCounters, WithDreamCounters, WithInjectionCounters, WithVeilCounters,
    WithOverchargeCounters,

    canGainCounters,

    CanGainFortificationCounters, CanGainFrozenCounters, CanGainFlameCounters,
    CanGainInfectionCounters, CanGainEtherealCounters, CanGainEchoCounters,
    CanGainMomentumCounters,

    CanGainEnergyCounters, CanGainBountyCounters, CanGainScrapCounters, CanGainTideCounters,
    CanGainRageCounters, CanGainSturdyCounters, CanGainSiGNLCounters, CanGainTravelCounters,
    CanGainFervorCounters, CanGainStorageCounters, CanGainUndeadCounters, CanGainVirtueCounters,
    CanGainSinCounters, CanGainDreamCounters, CanGainInjectionCounters, CanGainVeilCounters,
    CanGainOverchargeCounters, CanGainCounters,

    canLoseCounters,

    CanLoseFortificationCounters, CanLoseFrozenCounters, CanLoseFlameCounters,
    CanLoseInfectionCounters, CanLoseEtherealCounters, CanLoseEchoCounters,
    CanLoseMomentumCounters,

    CanLoseEnergyCounters, CanLoseBountyCounters, CanLoseScrapCounters, CanLoseTideCounters,
    CanLoseRageCounters, CanLoseSturdyCounters, CanLoseSiGNLCounters, CanLoseTravelCounters,
    CanLoseFervorCounters, CanLoseStorageCounters, CanLoseUndeadCounters, CanLoseVirtueCounters,
    CanLoseSinCounters, CanLoseDreamCounters, CanLoseInjectionCounters, CanLoseVeilCounters,
    CanLoseOverchargeCounters, CanLoseCounters,


    AffectedByFlameCounters, AffectedByFrozenCounters, AffectedByInfectionCounters,

    // Placement cost checks
    PlacementCostIsMet, // by the user of the checked card

    /// For cards that are used by an change that places cards.
    /// Cards that can be used are stored in the target of the card that places cards.
    CurrentlyUsable,
    /// For cards that do something to a previous target, refers to a non-implicit target
    LastSuccessfulTarget, // E.g. place a card, and if you do, this card rides that placed card
    /// Checks for which change in the continuous duration this originates from, then finds it's target(s).
    ThisDurationTarget,

    // PlacementCostCanBeMet excludes the card that would be placed from using itself.
    PlacementCostCanBeMetByUsersFieldCards,
    PlacementCostCanBeMetByUsersCardsInHand, PlacementCostCanBeMetByUsersCardsInHandOrNormally,
    PlacementCostCanBeMetByUsersDestroyedCards,
    PlacementCostCanBeMetByUsersDiscardedCards,
    PlacementCostCanBeMetByUsersDisplacedCards,
    PlacementCostCanBeMetByUsersDeck,
    PlacementCostCanBeMetByUsersDecisivePileCards,
    PlacementCostCanBeMetByTargets,
    PlacementCostCanBeMetByAnyFieldCards,
    PlacementCostCanBeMetByOpponentsFieldCards,
    PlacementCostCanBeMetByUsersZones,

    // Continuous checks, all automatically placed on changes.
    // These all have individual functions that take active continuous in Engine.
    // They may also require a state of the object (isUnshroudable only allows shrouded object)
    isTargetable,
    isPlaceable,
    isDamageable,
    isRestorable,
    isShroudable,
    isRevealable,
    isUnrevealable,
    isSwappable,
    isMoveable, // doesn't have immobile
    isDestroyable,
    isDiscardable,
    isDisplaceable,
    isUnshroudable,
    canDeclare,
    canChoose,
    canAddToHand,
    lessThan7DreamCountersORcanGainMoreThan7DreamCounter,

    // Commander
    canGainMaterial,
    canDraw; // Is true even with an empty deck. Draw effects instead deal damage.

    /** Returns true if the target is a pattern target. */
    public static boolean isPatternTarget(TargetType check) {
        return check.ordinal() <= 48; // This is fine because nothing will ever go behind the 48 targetType.
    }
}
