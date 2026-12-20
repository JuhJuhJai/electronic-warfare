package ew.engine.cards.effects;

import ew.engine.cards.CardAttribute;

import static ew.engine.board.effectInstance.CounterType.*;
import static ew.engine.cards.effects.TargetDetail.*;

/**
 * Enum of target params. Names resolved in match.
 * (Card, Commander, Zone, LivingObject) applies to a type of target based on its instance state.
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

    // Doesn't target anything.
    None,

    /// For continuous. Gets the card from the effect that chose the "Added By" for an EffectChangeInstance.
    ReplacementUser,

    // A Target that mentions Target is used when a TargetField or TargetOffField is explicitly stated before
    Target,
    // For a card that makes multiple targets, first target only refers to the first. {@code Target} refers to every target made.
    FirstTarget, SecondTarget,
    ExceptUsersTargets(Reverse(Target)),
    OccupyingTargetsZone,
    /// Refers to everything that is being targeted by another thing
    Targeted,
    /// Refers to everything that is currently targeting something
    Targeting,
    /// True for cards that are currently targeting something and who are able to choose a different target
    HasOtherAvailableTargets,
    /// True for cards that have any target in this card's declared lane(s).
    TargetingZonesInDeclaredLane,

    // Declared types also are used when a Declaration is made beforehand.
    DeclaredName,
    DeclaredAttribute,
    DeclaredPile,
    InDeclaredDirectionFromSelf, // Doesn't keep targets which are in the same lane/file

    WithMoreHealthThanOriginal,
    WithMoreEffectsThanOriginal,

    // Targets used when target isn't explicitly stated
    /// Only targets self. Main use is when self has a Condition, like being on the field.
    Self,
    NotSelf(Reverse(Self)),
    /// Appends self to whatever the rest of the target is.
    SelfAnd,

    Commanders,
    OpponentCommander,
    OwningCommander, // Cards the owner put in their deck / tokens they created
    ControllingCommander, // Cards that are on the field
    UsingCommander, // The Commander that pays the cost when the card isn't on the field (before being placed, activated in hand, etc.)
    PassedCommanders, // Commanders that have used the Pass during build phase
    NotPassedCommanders(Reverse(PassedCommanders)),

    // Specific ones
    /// As excavate targets the commander excavating, conditions on Excavate that depend on excavated cards must be on the commander.
    CommandersWithExcavatedCardsThatCanGainSiGNLCounters,

    Gamestate, // Used singularly, for something not owned by anything except the match (the current phase, for example)

    // Things that could potentially apply to cards as well as zones
    Revealed,
    NotRevealed(Reverse(Revealed)),

    // "only" makes it so that these don't also target the cards on the zones.
    ZonesOnly,
    // Zone targets below include the cards on the zonePlacedOn.
    FieldZones,
    OccupiedZones,
    UnoccupiedZones(Reverse(OccupiedZones)),
    ZonesOnYourSide,
    ZonesOnYourOpponentsSide,
    ZonesYouControl,
    ZonesYouDontControl(Reverse(ZonesYouControl)),

    OpenFieldZones,
    AttackZones,
    FrontlineZones,
    BacklineZones,
    ProductionZones,
    CloseProductionZones,
    FarProductionZones,

    AttackZonesAndOpenField(Compound(AttackZones, OpenFieldZones)),
    /// Mainly used for placement effects
    OnlyAttackZonesOnYourSide(ZonesOnly, ZonesOnYourSide, AttackZones),
    /// For cards that can also be placed on Open Field
    OnlyAttackZonesOnYourSideAndOpenField(ZonesOnly, AttackZonesAndOpenField),
    /// Mainly used for placement effects
    OnlyProductionZonesOnYourSide(ZonesOnly, ZonesOnYourSide, ProductionZones),

    /// Refers to everything on this card's zone, including this card's zone
    ThisZone, ExceptThisZone(Reverse(ThisZone)),
    ZonesAdjacentToThis,
    ZonesInThisLane,
    ZonesInThisFile,
    // Does not include the zone the card is on.
    // Returns every zone in the direction, not in a straight line. More like a block.
    ZonesInFrontOfThis,
    ZonesBehindThis,
    ZonesToTheLeftOfThis,
    ZonesToTheRightOfThis,
    Zones1ZoneInFrontOfThis(ZonesInFrontOfThis, ZonesAdjacentToThis),
    Zones1ZoneBehindThis(ZonesBehindThis, ZonesAdjacentToThis),

    TargetsZone(UserTarget(ThisZone)),
    ExceptTargetsZone(Reverse(TargetsZone)),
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

    // Card targets
    Cards,
    ThisCard,
    CardsExceptThisCard(Reverse(ThisCard)),

    CardsYouOwn,
    CardsYouDontOwn(Reverse(CardsYouOwn)),
    CardsYouControl,
    CardsYouDontControl(Reverse(CardsYouControl)),
    CardsYouUse,
    CardsYouDontUse(Reverse(CardsYouUse)),

    AttackCards,
    ProductionCards,
    NormalCards,
    DecisiveCards,
    TokenCards,

    HumanCards(Attribute(CardAttribute.Human)),	ExceptHumanCards(Reverse(HumanCards)),
    MachineCards(Attribute(CardAttribute.Machine)), ExceptMachineCards(Reverse(MachineCards)),
    RockCards(Attribute(CardAttribute.Rock)),	ExceptRockCards(Reverse(RockCards)),
    PlantCards(Attribute(CardAttribute.Plant)),	ExceptPlantCards(Reverse(PlantCards)),
    WindCards(Attribute(CardAttribute.Wind)),	ExceptWindCards(Reverse(WindCards)),
    WaterCards(Attribute(CardAttribute.Water)),	ExceptWaterCards(Reverse(WaterCards)),
    FlameCards(Attribute(CardAttribute.Flame)),	ExceptFlameCards(Reverse(FlameCards)),
    BeastCards(Attribute(CardAttribute.Beast)),	ExceptBeastCards(Reverse(BeastCards)),
    DivineCards(Attribute(CardAttribute.Divine)), ExceptDivineCards(Reverse(DivineCards)),
    GhoulCards(Attribute(CardAttribute.Ghoul)),	ExceptGhoulCards(Reverse(GhoulCards)),
    EtherCards(Attribute(CardAttribute.Ether)),	ExceptEtherCards(Reverse(EtherCards)),
    RitualCards(Attribute(CardAttribute.Ritual)), ExceptRitualCards(Reverse(RitualCards)),

    CardsWithTheSameAttributeAsTarget,

    FaceUpCards,
    FaceDownCards(Reverse(FaceUpCards)),
    ShroudableCards,
    ShroudedCards,
    CardsShroudedThisTurn,
    CardsNotShroudedThisTurn(Reverse(CardsShroudedThisTurn)),
    RevealedCards(Cards, Revealed),
    NotRevealedCard(Reverse(RevealedCards)),
    /// Refers to isDestroyed state, which is only true for destroyed cards on the field.
    DestroyedCardsOnField,
    NotDestroyedCardsOnField,
    RidingCards,
    RodeCards, CardsWithARider,

    CardsOnTheField,
    CardsInHand,
    CardsInDeck,
    CardsInDecisiveDeck,
    CardsInDestroyedPile,
    CardsInDiscardPile,
    CardsInDisplacedPile,

    CardsNotOnTheField(Reverse(CardsOnTheField)),
    CardsNotInHand(Reverse(CardsInHand)),
    CardsNotInDeck(Reverse(CardsInDeck)),
    CardsNotInDecisiveDeck(Reverse(CardsInDecisiveDeck)),
    CardsNotDestroyed(Reverse(CardsInDestroyedPile)),
    CardsNotDiscarded(Reverse(CardsInDiscardPile)),
    CardsNotDisplaced(Reverse(CardsInDisplacedPile)),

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
    NotSearchedCards(Reverse(SearchedCards)),

    // Specific targets.
    HumanCardsYouControl(CardsYouControl, HumanCards),
    Zones1ZoneInFrontOfHumanCardsYouControl(FromTarget(HumanCardsYouControl, Zones1ZoneInFrontOfThis)),

    // Checks "Just Happened"
    CardsJustDestroyed,
    CardsJustDiscarded,
    CardsJustDisplaced,
    CardsJustPlaced,

    CardsJustDestroyedExceptByAttack,
    CardsJustDestroyedByOpponent,
    CardsJustDestroyedOrDiscarded(Compound(CardsJustDestroyed, CardsJustDiscarded)),
    CardsJustDestroyedExceptByAttackOrDiscarded(Compound(CardsJustDestroyedExceptByAttack, CardsJustDiscarded)),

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

    // Rideability checks
    RideableCards,
    RideableCardsWithoutARider,
    RideableCardsWhoseRideableCostCanBePaidByUser,
    CardsThatCanRideAnAdjacentCard, // CardsAdjacentToARideableCardWithNoRiderANDWhoseRideableCostCanBePaidByUser
    CardsThatCanRideThisTarget,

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

    // Checks for HAVING the type of effect - not whether it's legal.
    HasMaterialCost,
    HasUnshroud(HasEffect(EffectType.Unshroud)),
    HasPlaced(HasEffect(EffectType.Placed)),
    HasContinuous(HasEffect(EffectType.Continuous)),
    HasTrigger(HasEffect(EffectType.Trigger)),
    HasActivate(HasEffect(EffectType.Activatable)),
    HasAction(HasEffect(EffectType.Action)),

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
    PlacementCostCanBeMetByUsersFieldCards, PlacementCostCanBeMetByUsersFieldCardsOrNormally(OrNormal()),
    PlacementCostCanBeMetByUsersCardsInHand, PlacementCostCanBeMetByUsersCardsInHandOrNormally(OrNormal()),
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
    isSearchable,
    canDeclare,
    canChoose,
    canAddToHand,
    canGainMinStrengthDreamCounters,

    // Commander
    canGainMaterial,
    canDraw; // Is true even with an empty deck. Draw effects instead deal damage.

    private final TargetDetail detail;

    TargetType() { this(None()); }
    TargetType(TargetType... from) { this(Abbreviation(from)); }
    TargetType(TargetDetail detail) {
        this.detail = detail;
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
