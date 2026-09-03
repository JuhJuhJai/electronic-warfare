package ew.engine.cards.effects;

import ew.engine.resolver.VariableGameNum;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public class EffectChange {
    final EffectChangeType type;
    final List<TargetType> stipulations;
    final VariableGameNum strength;
    final List<Condition> changeCondition;
    final EffectDuration duration;

    public List<Condition> getChangeConditions() { return changeCondition; }
    public EffectChangeType getType() { return type; }
    public List<TargetType> getTargetRequirements() { return stipulations; }
    public VariableGameNum getStrength() { return strength; }
    public EffectDuration getDuration() { return duration; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EffectChange other)) return false;
        return this.type == other.type
            && this.stipulations == other.stipulations
            && this.strength == other.strength
            && this.duration == other.duration
            && this.changeCondition == other.changeCondition;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, stipulations, stipulations, duration, changeCondition);
    }

    protected EffectChange(List<Condition> changeCondition, EffectChangeType type, List<TargetType> stipulations, VariableGameNum strength, EffectDuration duration) {
        this.changeCondition = changeCondition;
        this.type = type;
        this.stipulations = stipulations;
        this.strength = strength;
        this.duration = duration;
    }

    public static EffectChange system(EffectChangeType type) {
        return new EffectChange(List.of(), type, List.of(TargetType.Gamestate), VariableGameNum.ZERO(), EffectDuration.INSTANT());
    }

    public static EffectChange choose(int choices) {
        return new EffectChange(List.of(), EffectChangeType.Choose, List.of(), VariableGameNum.Num(choices), EffectDuration.INSTANT());
    }

    public static EffectChange chooseRandom(int choices) {
        return new EffectChange(List.of(), EffectChangeType.RandomChoose, List.of(), VariableGameNum.Num(choices), EffectDuration.INSTANT());
    }

    public static EffectChange of(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        return new EffectChange(List.of(), type, targets, strength, EffectDuration.INSTANT());
    }

    public static EffectChange of(EffectChangeType type, List<TargetType> targets, int strength) {
        return of(type, targets, VariableGameNum.Num(strength));
    }

    public static EffectChange of(EffectChangeType type, TargetType target, VariableGameNum strength) {
        return of(type, List.of(target), strength);
    }

    public static EffectChange of(EffectChangeType type, TargetType target, int strength) {
        return of(type, List.of(target), VariableGameNum.Num(strength));
    }

    /** Abbreviation that sets strength to 1. */
    public static EffectChange of(EffectChangeType type, List<TargetType> targets) {
        return of(type, targets, VariableGameNum.Num(1));
    }

    /** Abbreviation that sets strength to 1. */
    public static EffectChange of(EffectChangeType type, TargetType target) {
        return of(type, List.of(target), 1);
    }

    public static EffectChange duration(EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(List.of(), type, targets, strength, duration);
    }

    public static EffectChange duration(EffectChangeType type, List<TargetType> targets, int strength, EffectDuration duration) {
        return duration(type, targets, VariableGameNum.Num(strength), duration);
    }

    public static EffectChange duration(EffectChangeType type, TargetType target, VariableGameNum strength, EffectDuration duration) {
        return duration(type, List.of(target), strength, duration);
    }

    public static EffectChange duration(EffectChangeType type, TargetType target, int strength, EffectDuration duration) {
        return duration(type, List.of(target), VariableGameNum.Num(strength), duration);
    }


    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        return new EffectChange(conditions, type, targets, strength, EffectDuration.INSTANT());
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, int strength) {
        return conditional(conditions, type, targets, VariableGameNum.Num(strength));
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, TargetType target, VariableGameNum strength) {
        return conditional(conditions, type, List.of(target), strength);
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, TargetType target, int strength) {
        return conditional(conditions, type, List.of(target), VariableGameNum.Num(strength));
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(conditions, type, targets, strength, duration);
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, int strength, EffectDuration duration) {
        return conditional(conditions, type, targets, VariableGameNum.Num(strength), duration);
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, TargetType target, VariableGameNum strength, EffectDuration duration) {
        return conditional(conditions, type, List.of(target), strength, duration);
    }

    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, TargetType target, int strength, EffectDuration duration) {
        return conditional(conditions, type, List.of(target), VariableGameNum.Num(strength), duration);
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        return new EffectChange(List.of(condition), type, targets, strength, EffectDuration.INSTANT());
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, List<TargetType> targets, int strength) {
        return conditional(condition, type, targets, VariableGameNum.Num(strength));
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, TargetType target, VariableGameNum strength) {
        return conditional(condition, type, List.of(target), strength);
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, TargetType target, int strength) {
        return conditional(condition, type, List.of(target), VariableGameNum.Num(strength));
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(List.of(condition), type, targets, strength, duration);
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, List<TargetType> targets, int strength, EffectDuration duration) {
        return conditional(condition, type, targets, VariableGameNum.Num(strength), duration);
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, TargetType target, VariableGameNum strength, EffectDuration duration) {
        return conditional(condition, type, List.of(target), strength, duration);
    }

    public static EffectChange conditional(Condition condition, EffectChangeType type, TargetType target, int strength, EffectDuration duration) {
        return conditional(condition, type, List.of(target), VariableGameNum.Num(strength), duration);
    }



    /** Returns a List of base condition that an effect must meet to resolve.
     * Assumes the effect is being used as a cost, thus, it must have something to resolve on.
     */
    private static List<Condition> getChangeCondition(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        switch(type) {
            case PayMaterial -> {
                return List.of(
                    Condition.of(ConditionType.MinMaterial, targets, strength)
                );
            }

            case PayHealth, Damage -> {
                return List.of(
                    Condition.of(ConditionType.MinHealth, targets, strength)
                );
            }

            case GainMaterial -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canGainMaterial)).toList(), 1)
                );
            }

            // Add proper condition types for these
            case MultiTarget, RandomMultiTarget, UniqueTarget, RandomUniqueTarget,
                 TargetAll, AdjacentTarget, AdjacentToOriginalTarget, NonAdjacentTarget,
                 SameLaneTarget, SameFileTarget -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, targets, strength)
                );
            }

            case DeclareNum, DeclareName, DeclareAttribute, DeclarePile, DeclareDirection,
                 DeclareRandomDirection -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canDeclare)).toList(), 1)
                );
            }

            case Choose, RandomChoose -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canChoose)).toList(), 1)
                );
            }

            case MoveForwards -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveForwards)).toList(), 1)
                );
            }

            case MoveBackwards -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveBackwards)).toList(), 1)
                );
            }

            case MoveLeft -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveLeft)).toList(), 1)
                );
            }

            case MoveRight -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveRight)).toList(), 1)
                );
            }

            case MoveLeftOrRight -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveLeftOrRight)).toList(), 1)
                );
            }

            case MoveForwardsOrBackwards -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsThatCanMoveForwardsOrBackwards)).toList(), 1)
                );
            }

            case Restore -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canRestore)).toList(), 1)
                );
            }

            case AddEnergyCounters, AddBountyCounters, AddScrapCounters, AddTideCounters, AddRageCounters, AddSturdyCounters,
                 AddSiGNLCounters, AddTravelCounters, AddFervorCounters, AddStorageCounters, AddUndeadCounters,
                 AddVirtueCounters, AddSinCounters, AddInjectionCounters, AddVeilCounters,
                 AddOverchargeCounters, AddFortificationCounters, AddFrozenCounters, AddFlameCounters, AddInfectionCounters,
                 AddEtherealCounters, AddMomentumCounters,
                 AddDamageEcho, AddRestoreEcho, CopyEcho,
                 AddRageCountersToMaterial -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canGainCounters)).toList(), 1)
                );
            }

            case AddDreamCounters -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canGainCounters,
                        TargetType.lessThan7DreamCountersORcanGainMoreThan7DreamCounter)).toList(), 1)
                );
            }

            case RemoveCounters, RemoveEnergyCounters, RemoveBountyCounters, RemoveScrapCounters, RemoveTideCounters,
                 RemoveRageCounters, RemoveSturdyCounters, RemoveSiGNLCounters, RemoveTravelCounters, RemoveFervorCounters,
                 RemoveStorageCounters, RemoveUndeadCounters, RemoveVirtueCounters, RemoveSinCounters, RemoveDreamCounters,
                 RemoveInjectionCounters, RemoveVeilCounters, RemoveOverchargeCounters, RemoveFortificationCounters,
                 RemoveFrozenCounters, RemoveFlameCounters, RemoveInfectionCounters, RemoveEtherealCounters,
                 RemoveMomentumCounters,
                 RemoveEcho, RemoveDamageEcho, RemoveRestoreEcho -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canLoseCounters)).toList(), 1)
                );
            }

            case Place, PlaceAdjacentToThisCard, PlaceOnTarget, PlaceWithNoCost, PlaceWithNoCostOnTarget,
                 PlaceConspiracyToken, PlaceTreeToken, PlaceAirToken, PlaceScrapToken, PlaceSporeToken, PlaceShrubToken, PlaceSpiritToken,
                 PlacePilotFishToken, PlaceHillToken, PlaceEchoToken, PlaceRatToken, PlaceDemonToken, PlaceImitationToken,
                 PlaceLabSubject00Token, PlaceSoulToken, PlaceOpenMindToken, PlacePureEnergyToken, PlaceTravestyToken,
                 PlaceTargetNameToken -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canBePlaced, TargetType.CardsWithSpaceToBePlaced)).toList(), strength)
                );
            }

            case PlaceAnyAmount -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.CardsWithSpaceToBePlaced)).toList(), 1)
                );
            }

            case SwapSelf, SecretlySwapSelf -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.NotSelf, TargetType.canSwap)).toList(), 1)
                );
            }

            case Swap2Choices, SecretlySwap2Choices -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canSwap)).toList(), 2)
                );
            }

            case Destroy -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canBeDestroyed)).toList(), strength)
                );
            }

            case Discard -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canBeDiscarded)).toList(), strength)
                );
            }

            case Displace -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canBeDisplaced)).toList(), strength)
                );
            }

            case Draw, DrawFromOpponentsDeck -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canDraw)).toList(), 1)
                );
            }

            case ReturnToHand -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canAddToHand)).toList(), 1)
                );
            }
        }
        throw new IllegalArgumentException("EffectChangeType (" + type + ") conditions not implemented.");
    }
}
