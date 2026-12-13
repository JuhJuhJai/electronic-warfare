package ew.engine.cards.effects;

/**
 * Lists change conditions that are able to be checked on a card.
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
    ExclusivePerTurn,
    IfLastChangeResolved,
    IfSecondLastChangeResolved,

    /// True if the user of the condition is able to ride any available target.
    AbleToRideCard,

    // Trigger Conditions, true when this "Just Happened"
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

    /// Where things such as Excavation and Targeting are reset.
    EndOfResolution,

    // Below are conditions which are used by cards that must be placed by an change
    // Checks for a combination of material available that equals the strength.
    MaterialAvailable,
    CountersAvailable,
    HealthAvailable,

    // True when a commander (or the user ot the Condition's target) has not passed
    NotPassed,

    /// Only for FOREVER EffectDuration. Always returns false.
    NOT_MET,
    /// Only for INSTANT EffectDuration. Always returns true.
    ALWAYS_MET,

    /// The strength determines which value of choice is needed.
    Choice,
    /// Only use optional for EffectChange Conditions. Mark an effect as optional in the constructor instead.
    Optional;

    /** Returns true if the condition is used for cards that must use cards to place. */
    public static boolean isConditionForUse(ConditionType check) {
        return switch(check) {
            case MaterialAvailable, CountersAvailable, HealthAvailable -> true;
            default -> false;
        };
    }
}
