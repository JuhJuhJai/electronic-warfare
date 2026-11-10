package ew.engine.cards.effects;

/**
 * Lists effect conditions that are able to be checked on a card.
 */
public enum ConditionType {
    MinMaterial,
    MinHealth,
    MinPrecision,
    HigherThan0Strength, // Check the given check variableGameNum has a value that resolves higher than 0.

    AvailableAttackPlacementSpace,
    AvailableProductionPlacementSpace,

    MinThings,
    MaxThings,

    MinCounters,
    MinFortificationCounters, MinFrozenCounters, MinFlameCounters,
    MinInfectionCounters, MinEtherealCounters, MinMomentumCounters, MaxMomentumCounters,
    MinEchoCounters, MinDamageEcho, MinRestoreEcho,

    MinEnergyCounters, MinBountyCounters, MinScrapCounters, MinTideCounters,
    MinRageCounters, MinSturdyCounters, MinSiGNLCounters, MinTravelCounters,
    MinFervorCounters, MinStorageCounters, MinUndeadCounters, MinVirtueCounters,
    MinSinCounters, MinDreamCounters, MinInjectionCounters, MinVeilCounters,
    MinOverchargeCounters,

    MaxEffectPerTurn,
    MaxEffectPerPhase,
    Exclusive,
    IfLastChangeResolved,
    IfSecondLastChangeResolved,

    /// True if the user of the condition is able to ride any available target.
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
    /** Must be the last condition for any effect. */
    Strategic, // The player chose to use it.

    PhaseBegins,
    PhaseEnds,

    EffectEnds,

    CardDestroyed,
    CardDiscarded,
    CardDisplaced,

    CardDestroyedOrDiscarded,
    CardDestroyedExceptByAttack,
    CardDestroyedExceptByAttackOrDiscarded,
    CardDestroyedExceptByOpponent,

    // Below are true for effects that just occurred (on the justHappened or lastSimultaneous depending on what's looking)
    CardPlaced,
    CardUnshrouded,
    CardActivated,
    CardTriggered,
    CardActed,

    CardRestored,
    CardDamaged,

    // Below are conditions which are used by cards that must be placed by an effect
    // Checks for a combination of material available that equals the strength.
    MaterialAvailable,
    CountersAvailable,
    HealthAvailable,

    /// Only for EffectDuration. Always returns false.
    FALSE,
    /// Only for EffectDuration. Always returns true.
    TRUE,

    /// The strength determines which value of choice is needed.
    Choice,
    /// Only use optional for effectChange Conditions.
    Optional;

    /** Returns true if the condition is used for cards that must use cards to place. */
    public static boolean isConditionForUse(ConditionType check) {
        return switch(check) {
            case MaterialAvailable, CountersAvailable, HealthAvailable -> true;
            default -> false;
        };
    }
}
