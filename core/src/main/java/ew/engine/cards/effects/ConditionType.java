package ew.engine.cards.effects;

import ew.engine.board.effectInstance.CounterType;

import java.util.Arrays;

import static ew.engine.board.effectInstance.CounterType.*;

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
    MinFortificationCounters(Fortification), MinFrozenCounters(Frozen), MinFlameCounters(Flame),
    MinInfectionCounters(Infection), MinEtherealCounters(Ethereal), MinMomentumCounters(Momentum), MaxMomentumCounters(Momentum),
    MinEchoCounters, MinDamageEcho(DamageEcho), MinRestoreEcho(RestoreEcho),

    MinEnergyCounters(Energy), MinBountyCounters(Bounty), MinScrapCounters(Scrap), MinTideCounters(Tide),
    MinRageCounters(Rage), MinSturdyCounters(Sturdy), MinSiGNLCounters(SiGNL), MinTravelCounters(Travel),
    MinFervorCounters(Fervor), MinStorageCounters(Storage), MinUndeadCounters(Undead), MinVirtueCounters(Virtue),
    MinSinCounters(Sin), MinDreamCounters(Dream), MinInjectionCounters(Injection), MinVeilCounters(Veil),
    MinOverchargeCounters(Overcharge),

    MaxEffectPerTurn,
    MaxEffectPerPhase,
    ExclusivePerTurn,
    IfLastChangeResolved,
    IfSecondLastChangeResolved,

    // Special
    /// Strength = minimum number of other targets
    HasOtherTarget,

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

    /// Only for FOREVER EffectDuration. Always returns false.
    NOT_MET,
    /// Only for INSTANT EffectDuration. Always returns true.
    ALWAYS_MET,

    /// The strength determines which value of choice is needed.
    Choice,
    /// Only use optional for EffectChange Conditions. Mark an Effect as optional in the main constructor instead.
    Optional;

    private final CounterType counter;

    ConditionType() { this(null); }
    ConditionType(CounterType counter) {
        this.counter = counter;
    }

    /** The one counter this condition counts, or null if it isn't about one counter. */
    public CounterType getCounter() {
        return counter;
    }

    /** Returns the "Min" condition of the given counter. (e.g. Flame = MinFlameCounters) */
    public static ConditionType minCounters(CounterType counter) {
        return Arrays.stream(values())
            .filter(c -> c.counter == counter && c != MaxMomentumCounters).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("No Min condition exists for " + counter + "."));
    }

    /** Returns true if the condition is used for cards that must use cards to place. */
    public static boolean isConditionForUse(ConditionType check) {
        return switch(check) {
            case MaterialAvailable, CountersAvailable, HealthAvailable -> true;
            default -> false;
        };
    }
}
