package ew.engine.cards.effects;

import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

public class EffectChange implements hasOriginal, isOriginal {
    private final static List<AffectingType> affecting = List.of(AffectingType.EffectChange);
    public List<AffectingType> affectsThis() { return affecting; }

    final EffectChangeType type;
    final List<TargetType> targetTypes;
    final VariableGameNum strength;
    final List<Condition> changeCondition;
    final EffectDuration duration;
    final int originalID;

    public List<Condition> getChangeConditions() { return changeCondition; }
    public EffectChangeType getType() { return type; }
    public List<TargetType> getTarget() { return targetTypes; }
    public VariableGameNum getStrength() { return strength; }
    public EffectDuration getDuration() { return duration; }
    public int getOriginalID() { return originalID; }
    public String toString() {
        List<String> conditions = changeCondition.stream().map(Object::toString).toList();
        List<String> targets = targetTypes.stream().map(Object::toString).toList();
        StringBuilder builder = new StringBuilder();
        builder.append(type.toString()).append(" ").append(strength.toString()).append(" "); // Always append type and strength
        if (!conditions.isEmpty()) { // It has conditions
            builder.append("(Conditions: ");
            for (int i = 0; i < conditions.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(", ");
            }
            builder.append(")");
        }
        if (!targets.isEmpty()) { // It has targets
            builder.append(" on ");
            for (int i = 0; i < targets.size(); i++) {
                builder.append(conditions.get(i));
                if (i < conditions.size() - 1) builder.append(" && ");
            }
        }
        else builder.append(" on the GameState");
        if (duration.getTicksOn().getFirst().getType() != ConditionType.ALWAYS_MET) { // Then it has a duration
            builder.append(" for ").append(duration);
        }
        return builder.toString();
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof EffectChange other)) return false;
        return this.type == other.type
            && this.targetTypes == other.targetTypes
            && this.strength == other.strength
            && this.duration == other.duration
            && this.changeCondition == other.changeCondition;
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, targetTypes, targetTypes, duration, changeCondition);
    }

    protected EffectChange(List<Condition> changeCondition, EffectChangeType type, List<TargetType> targetTypes, VariableGameNum strength, EffectDuration duration) {
        this.originalID = CardDefinition.getNextOriginalEffectID();
        this.changeCondition = changeCondition;
        this.type = type;
        this.targetTypes = targetTypes;
        this.strength = strength;
        this.duration = duration;
    }

    /// For system changes. Doesn't increment CardDefinition.getNextID().
    private EffectChange(EffectChangeType type, EffectDuration duration, VariableGameNum strength) {
        this.originalID = 0;
        this.changeCondition = List.of();
        this.type = type;
        this.targetTypes = List.of(TargetType.Gamestate);
        this.strength = strength;
        this.duration = duration;
    }

    public static EffectChange system(EffectChangeType type, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(type, duration, strength);
    }

    public static EffectChange system(EffectChangeType type, int strength, EffectDuration duration) {
        return new EffectChange(type, duration, VariableGameNum.Num(strength));
    }

    /// Sets duration to instant
    public static EffectChange system(EffectChangeType type, int strength) {
        return new EffectChange(type, EffectDuration.INSTANT(), VariableGameNum.Num(strength));
    }

    /// Sets strength to one
    public static EffectChange system(EffectChangeType type, EffectDuration duration) {
        return new EffectChange(type, duration, VariableGameNum.ONE());
    }

    /// Sets duration to instant and strength to one
    public static EffectChange system(EffectChangeType type) {
        return new EffectChange(type, EffectDuration.INSTANT(), VariableGameNum.ONE());
    }

    /// @param selections the number of options they can choose
    /// @param methodOfChoosing min and max must be within range of the corresponding checks of the choice.
    public static EffectChange Choose(int selections, VariableGameNum methodOfChoosing) {
        return switch (selections) {
            case 1 -> of(EffectChangeType.Choose1, TargetType.Self, methodOfChoosing);
            case 2 -> of(EffectChangeType.Choose2, TargetType.Self, methodOfChoosing);
            case 3 -> of(EffectChangeType.Choose3, TargetType.Self, methodOfChoosing);
            default -> throw new IllegalArgumentException("Case " + selections + " not covered in Choose.");
        };
    }

    public static EffectChange Choose(int selections, int maxChoice) {
        return Choose(selections, VariableGameNum.Variable(0, VariableNumType.ChosenNum, 0,
            VariableGameNum.Num(1), VariableGameNum.Num(maxChoice)));
    }

    /// Returns a {@code DamageAll} with the {@code TargetType.Target},
    /// so that if your action has more than 1 target, all of them are damaged.
    public static EffectChange DamageTarget(int damage) {
        return of(EffectChangeType.DamageAll, TargetType.Target, damage);
    }
    /// Using commander pats
    public static EffectChange PayMaterial(int pay) {
        return of(EffectChangeType.PayMaterial, TargetType.UsingCommander, pay);
    }
    /// Excavates the given number of cards from the deck for the using commander
    /// until the end of the last resolution.
    public static EffectChange Excavate(List<Condition> conditions,
                                        TargetType commanderTarget, VariableGameNum excavate) {
        return conditional(conditions, EffectChangeType.Excavate, commanderTarget, excavate,
            EffectDuration.of(
                // Ends early if the target leaves the deck
                List.of(Condition.of(ConditionType.MinThings,
                    List.of(TargetType.ThisDurationTarget, TargetType.CardsInDeck), 1)),
                // Ends at end of resolution
                Condition.of(ConditionType.EndOfResolution, TargetType.Gamestate, 1), 1)
        );
    }
    /// Excavates from using commander and allowing adding conditions to the excavation
    public static EffectChange Excavate(List<Condition> conditions, VariableGameNum excavate) {
        return Excavate(conditions, TargetType.UsingCommander, excavate);
    }
    /// Excavates from the given commander target (Excavation chooses 1 available, to do both commanders, do excavate both)
    public static EffectChange Excavate(TargetType commanderTarget, VariableGameNum excavate) {
        return Excavate(List.of(), commanderTarget, excavate);
    }
    /// Excavates from the given commander target (Excavation chooses 1 available, to do both commanders, do excavate both)
    public static EffectChange Excavate(TargetType commanderTarget, int excavate) {
        return Excavate(List.of(), commanderTarget, VariableGameNum.Num(excavate));
    }
    /// Excavates from using commander
    public static EffectChange Excavate(VariableGameNum excavate) {
        return Excavate(List.of(), TargetType.UsingCommander, excavate);
    }
    /// Excavates from using commander
    public static EffectChange Excavate(int excavate) {
        return Excavate(List.of(), TargetType.UsingCommander, VariableGameNum.Num(excavate));
    }
    /// @return the EffectChange to stop the excavation shuffle until the EndOfLastResolution.
    public static EffectChange NoExcavationShuffling() {
        return EffectChange.duration(EffectChangeType.NoShuffleAfterExcavation, TargetType.UsingCommander,
            1, EffectDuration.END_RESOLUTION());
    }
    /// Searches 1 of the given target until the end of the last resolution.
    /// Adds the targetType to the resolution of the target being in the deck.
    public static EffectChange Search(TargetType... target) {
        return duration(EffectChangeType.Search,
            Stream.of(List.of(TargetType.CardsInDeck, TargetType.CardsYouUse),
            Arrays.asList(target)).flatMap(List::stream).toList(), 1,
            EffectDuration.of(
                // Ends early if the target leaves the deck
                List.of(Condition.of(ConditionType.MinThings,
                    List.of(TargetType.ThisDurationTarget, TargetType.CardsInDeck), 1)),
                // Ends at end of resolution
                Condition.of(ConditionType.EndOfResolution, TargetType.Gamestate, 1), 1));
    }

    public static EffectChange of(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        return new EffectChange(getChangeCondition(type, targets, strength), type, targets, strength, EffectDuration.INSTANT());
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
        return new EffectChange(getChangeCondition(type, targets, strength), type, targets, strength, duration);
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
        return new EffectChange(Stream.concat(getChangeCondition(type, targets, strength).stream(), conditions.stream()).toList(),
            type, targets, strength, EffectDuration.INSTANT());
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

    // Below adds Duration
    public static EffectChange conditional(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(Stream.concat(getChangeCondition(type, targets, strength).stream(), conditions.stream()).toList(),
            type, targets, strength, duration);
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

    /**
     * While every other effectChange factory automatically adds conditions to the given change
     * that must be true for the change to resolve, this constructor does not.
     * You can still get the base condition using the public getChangeCondition.
     */
    public static EffectChange noAutomaticCondition(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(conditions, type, targets, strength, duration);
    }

    /**
     * Returns a List of base condition that an effectChangeType must meet to resolve.
     * Allows card description to be much less verbose, and prevents mistakes in
     * identifying change conditions from its changes, over and over.
     */
    public static List<Condition> getChangeCondition(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        final VariableGameNum strengthCheck = VariableGameNum.MinCopy(strength);
        // Checks min strength for XVar effects. If the min is null, MinCopy just returns strength.
        switch(type) {
            case selfPlacementEffect -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.NotPassed, TargetType.UsingCommander)
                );
            }

            case PayMaterial -> {
                if (strength.getType() == VariableNumType.PerCardThisCardUses)
                    return List.of(
                        Condition.of(ConditionType.MinMaterial, targets,
                            VariableGameNum.Variable(VariableNumType.MinCardThisCardUses, strength.getModifier()))
                    );
                return List.of(
                    Condition.of(ConditionType.MinMaterial, targets, strengthCheck)
                );
            }

            case PayMaterialPer -> {
                return List.of(
                    Condition.of(ConditionType.MinMaterial, targets, VariableGameNum.CopyDifferentType(strengthCheck, VariableNumType.MinCardThisCardUses))
                );
            }

            case PayHealth -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsOnTheField)).toList(), strengthCheck)
                );
            }

            case Damage, DamageAll -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsOnTheField, TargetType.isDamageable)).toList(), strengthCheck)
                );
            }

            case Restore, RestoreAll -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsOnTheField, TargetType.isRestorable)).toList(), 1)
                );
            }

            case HalveHealthRoundedUp, HalveHealthRoundedDown -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, Stream.concat(targets.stream(), Stream.of(TargetType.CardsOnTheField)).toList(), 1)
                );
            }

            case GainMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canGainMaterial)).toList(), 1)
                );
            }

            case DisplaceMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MaterialAvailable, targets, strengthCheck)
                );
            }

            case RemoveCountersFromMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.CountersAvailable, targets, strengthCheck)
                );
            }

            case RemoveHealthFromMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.HealthAvailable, targets, strengthCheck)
                );
            }

            // Add proper condition types for these
            case MultiTarget, RandomMultiTarget, UniqueTarget, RandomUniqueTarget,
                 TargetAll, AdjacentTarget, AdjacentToOriginalTarget, NonAdjacentTarget,
                 SameLaneTarget, SameFileTarget -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.isTargetable)).toList(), strengthCheck)
                );
            }

            case DeclareNum, DeclareName, DeclareAttribute, DeclareOwnPile, DeclareDirection -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.canDeclare)).toList(), 1)
                );
            }

            case Choose1  -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.canChoose)).toList(), 1)
                );
            }

            case MoveForwards, MoveAllForwards -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveForwards, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveBackwards -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveBackwards, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveLeft -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveLeft, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveRight -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveRight, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveLeftOrRight -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveLeftOrRight, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveForwardsOrBackwards -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveForwardsOrBackwards, TargetType.isMoveable)).toList(), 1)
                );
            }

            case MoveAllDeclaredDirection -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.CardsThatCanMoveAnyDirection, TargetType.isMoveable)).toList(), 1)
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
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canGainCounters)).toList(), 1)
                );
            }

            case AddDreamCounters -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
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
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(counterRemovalToRemovalCondition(type), Stream.concat(targets.stream(), Stream.of(TargetType.canLoseCounters)).toList(), strengthCheck)
                );
            }

            case Place, PlaceAdjacentToThisCard, PlaceOnTarget, PlaceWithNoCost, PlaceWithNoCostOnTarget,
                 PlaceConspiracyToken, PlaceTreeToken, PlaceAirToken, PlaceScrapToken, PlaceSporeToken, PlaceShrubToken, PlaceSpiritToken,
                 PlacePilotFishToken, PlaceHillToken, PlaceEchoToken, PlaceRatToken, PlaceDemonToken, PlaceImitationToken,
                 PlaceLabSubject00Token, PlaceSoulToken, PlaceOpenMindToken, PlacePureEnergyToken, PlaceTravestyToken,
                 PlaceTargetNameToken -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced)).toList(), strengthCheck)
                );
            }

            case PlaceAnyAmount, PlaceMinusStrengthMaterialMin0 -> {
                return List.of(
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced)).toList(), 1)
                );
            }

            case PlaceUsingHand, PlaceUsingDestroyed, PlaceUsingDiscard, PlaceUsingDisplaced, PlaceUsingDeck,
                 PlaceUsingDecisivePile, PlaceUsingZonesYouControl, PlaceUsingHandOrWithEffect -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced,
                        usingPlacementToTarget(type))).toList(), strengthCheck)
                );
            }

            case PlaceUsingYourCardsOnField, PlaceUsingCardsOnField, PlaceUsingOpponentsCardsOnField, PlaceUsingTarget -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlacedAfterUse,
                        usingPlacementToTarget(type))).toList(), strengthCheck)
                );
            }

            case SwapSelf, SecretlySwapSelf -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.NotSelf, TargetType.isSwappable)).toList(), 1)
                );
            }

            case Swap2Choices, SecretlySwap2Choices -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isSwappable)).toList(), 2)
                );
            }

            case Destroy -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isDestroyable)).toList(), strengthCheck)
                );
            }

            case Discard -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isDiscardable)).toList(), strengthCheck)
                );
            }

            case Displace -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.isDisplaceable)).toList(), strengthCheck)
                );
            }

            case Draw, DrawFromOpponentsDeck -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canDraw)).toList(), 1)
                );
            }

            case AddToHand -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(), Stream.of(TargetType.canAddToHand)).toList(), 1)
                );
            }

            case Reveal -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.NotRevealed, TargetType.isRevealable)).toList(), strengthCheck)
                );
            }

            case Unreveal -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.Revealed, TargetType.isUnrevealable)).toList(), strengthCheck)
                );
            }

            case Unshroud -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.ShroudedCards, TargetType.isUnshroudable)).toList(), strengthCheck)
                );
            }

            case RideAdjacent -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, Stream.concat(targets.stream(),
                        Stream.of(TargetType.ShroudedCards, TargetType.isUnshroudable)).toList(), strengthCheck)
                );
            }
        }
        throw new IllegalArgumentException("EffectChangeType (" + type + ") conditions not implemented.");
    }

    private static TargetType usingPlacementToTarget(EffectChangeType usingPlacement) {
        return switch(usingPlacement) {
            case PlaceUsingHand ->
                TargetType.PlacementCostCanBeMetByUsersCardsInHand;
            case PlaceUsingYourCardsOnField ->
                TargetType.PlacementCostCanBeMetByUsersFieldCards;
            case PlaceUsingDestroyed ->
                TargetType.PlacementCostCanBeMetByUsersDestroyedCards;
            case PlaceUsingDiscard ->
                TargetType.PlacementCostCanBeMetByUsersDiscardedCards;
            case PlaceUsingDisplaced ->
                TargetType.PlacementCostCanBeMetByUsersDisplacedCards;
            case PlaceUsingDeck ->
                TargetType.PlacementCostCanBeMetByUsersDeck;
            case PlaceUsingDecisivePile ->
                TargetType.PlacementCostCanBeMetByUsersDecisivePileCards;
            case PlaceUsingCardsOnField ->
                TargetType.PlacementCostCanBeMetByAnyFieldCards;
            case PlaceUsingOpponentsCardsOnField ->
                TargetType.PlacementCostCanBeMetByOpponentsFieldCards;
            case PlaceUsingTarget ->
                TargetType.PlacementCostCanBeMetByTargets;
            case PlaceUsingZonesYouControl ->
                TargetType.PlacementCostCanBeMetByUsersZones;
            case PlaceUsingHandOrWithEffect ->
                TargetType.PlacementCostCanBeMetByUsersCardsInHandOrNormally;
            default -> throw new IllegalArgumentException("Illegal placement type for usingPlacement (" + usingPlacement + ")");
        };
    }
    private static ConditionType counterRemovalToRemovalCondition(EffectChangeType counterRemoval) {
        return switch(counterRemoval) {
            case RemoveCounters ->
                ConditionType.MinCounters;
            case RemoveFortificationCounters ->
                ConditionType.MinFortificationCounters;
            case RemoveFrozenCounters ->
                ConditionType.MinFrozenCounters;
            case RemoveFlameCounters ->
                ConditionType.MinFlameCounters;
            case RemoveInfectionCounters ->
                ConditionType.MinInfectionCounters;
            case RemoveEtherealCounters ->
                ConditionType.MinEtherealCounters;
            case RemoveMomentumCounters ->
                ConditionType.MinMomentumCounters;
            case RemoveEnergyCounters ->
                ConditionType.MinEnergyCounters;
            case RemoveBountyCounters ->
                ConditionType.MinBountyCounters;
            case RemoveScrapCounters ->
                ConditionType.MinScrapCounters;
            case RemoveTideCounters ->
                ConditionType.MinTideCounters;
            case RemoveRageCounters ->
                ConditionType.MinRageCounters;
            case RemoveSturdyCounters ->
                ConditionType.MinSturdyCounters;
            case RemoveSiGNLCounters ->
                ConditionType.MinSiGNLCounters;
            case RemoveTravelCounters ->
                ConditionType.MinTravelCounters;
            case RemoveFervorCounters ->
                ConditionType.MinFervorCounters;
            case RemoveStorageCounters ->
                ConditionType.MinStorageCounters;
            case RemoveUndeadCounters ->
                ConditionType.MinUndeadCounters;
            case RemoveVirtueCounters ->
                ConditionType.MinVirtueCounters;
            case RemoveSinCounters ->
                ConditionType.MinSinCounters;
            case RemoveDreamCounters ->
                ConditionType.MinDreamCounters;
            case RemoveInjectionCounters ->
                ConditionType.MinInjectionCounters;
            case RemoveVeilCounters ->
                ConditionType.MinVeilCounters;
            case RemoveOverchargeCounters ->
                ConditionType.MinOverchargeCounters;
            case RemoveEcho ->
                ConditionType.MinEchoCounters;
            case RemoveDamageEcho ->
                ConditionType.MinDamageEcho;
            case RemoveRestoreEcho ->
                ConditionType.MinRestoreEcho;
            default -> throw new IllegalArgumentException("Illegal change type for counterRemoval (" + counterRemoval + ")");
        };
    }
}
