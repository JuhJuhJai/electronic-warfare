package ew.engine.cards.effects;

/**
 * Lists effect conditions that are able to be checked on a card.
 */
public enum ConditionType {
    MinMaterial,
    MinHealth,
    MinPrecision,

    AvailableAttackPlacementSpace,
    AvailableProductionPlacementSpace,

    MinThings,
    MaxThings,

    MinCounters,
    MinFortificationCounters, MinFrozenCounters, MinFlameCounters,
    MinInfectionCounters, MinEtherealCounters, MinEchoCounters,
    MinMomentumCounters, MaxMomentumCounters,

    MinEnergyCounters, MinBountyCounters, MinScrapCounters, MinTideCounters,
    MinRageCounters, MinSturdyCounters, MinSiGNLCounters, MinTravelCounters,
    MinFervorCounters, MinStorageCounters, MinUndeadCounters, MinVirtueCounters,
    MinSinCounters, MinDreamCounters, MinInjectionCounters, MinVeilCounters,
    MinOverchargeCounters,

    MaxEffectPerTurn,
    IfLastEffectResolved,
    Exclusive,

    AbleToRideCard,

    // Trigger Conditions, checks the "Just Happened".
    DrawPhaseBegins,
    DrawPhaseEnds,
    BuildPhaseBegins,
    BuildPhaseEnds,
    CombatPhaseBegins,
    CombatPhaseEnds,
    AftermathPhaseBegins,
    AftermathPhaseEnds,

    PhaseBegins,
    PhaseEnds,

    EffectEnds,

    CardDestroyed,
    CardDiscarded,
    CardDisplaced,

    CardDestroyedOrDiscarded,
    CardDestroyedExceptByAttack,
    CardDestroyedExceptByAttackOrDiscarded,

    CardPlaced,
    CardUnshrouded,
    CardActivated,
    CardTriggered,
    CardActed,

    CardRestored,
    CardDamaged,

    // Below are conditions which are used by cards that must be placed by an effect
    // Checks for a combination of material available that equals the strength.
    // also sets the card's Qvariable to the minimum cards required from the usedCards to place the card.
    MaterialAvailable,
    CountersAvailable,
    HealthAvailable,

    // Only for EffectDuration.
    NONE,

    /** Only use optional for effectChange Conditions. */
    Optional,
    // Below checks the declared choice of the card (Choosing is an effectChange)
    Choice // The strength determines which value of choice is needed.
}
