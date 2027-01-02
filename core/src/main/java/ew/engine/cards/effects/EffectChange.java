package ew.engine.cards.effects;

import ew.engine.NotImplementedException;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;

import java.util.*;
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
        if (targetTypes.isEmpty()) throw new IllegalArgumentException("Should not create a change with no TargetType. It, likely, should target the Gamestate.");
        this.originalID = CardDefinition.getNextOriginalEffectID();
        this.changeCondition = Collections.unmodifiableList(changeCondition);
        this.type = type;
        this.targetTypes = Collections.unmodifiableList(targetTypes);
        this.strength = strength;
        this.duration = duration;
    }

    /// For system changes. Doesn't increment CardDefinition.getNextID().
    private EffectChange(EffectChangeType type, List<TargetType> targetTypes, EffectDuration duration, VariableGameNum strength) {
        List<TargetType> targets = new ArrayList<>(targetTypes);
        this.originalID = 0;
        List<Condition> conditions = List.of();
        try {
            conditions = getChangeCondition(type, targets, strength);
        } catch (IllegalArgumentException ignored) { }
        this.changeCondition = conditions;
        this.type = type;
        this.targetTypes = targets;
        this.strength = strength;
        this.duration = duration;
    }

    public static EffectChange effectRecursive(EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(type, targets, duration, strength);
    }

    public static EffectChange system(EffectChangeType type, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(type, List.of(TargetType.Gamestate), duration, strength);
    }

    public static EffectChange system(EffectChangeType type, int strength, EffectDuration duration) {
        return system(type, VariableGameNum.Num(strength), duration);
    }

    /// Sets duration to instant
    public static EffectChange system(EffectChangeType type, int strength) {
        return system(type, VariableGameNum.Num(strength), EffectDuration.INSTANT());
    }

    /// Sets strength to one
    public static EffectChange system(EffectChangeType type, EffectDuration duration) {
        return system(type, VariableGameNum.ONE(), duration);
    }

    /// Sets duration to instant and strength to one
    public static EffectChange system(EffectChangeType type) {
        return system(type, VariableGameNum.ONE(), EffectDuration.INSTANT());
    }

    /// @param options the number of options they can choose from
    /// @param numOfSelections the number of selections they can make
    /// @return a Duration of the {@code Choose{options}} and {@code numOfSelections} until the End of Last Resolution.
    /// This may choose multiple of the same choice.
    public static EffectChange Choose(int options, VariableGameNum numOfSelections) {
        return duration(switch (options) {
            case 2 -> EffectChangeType.ChooseFrom2;
            case 3 -> EffectChangeType.ChooseFrom3;
            case 4 -> EffectChangeType.ChooseFrom4;
            case 5 -> EffectChangeType.ChooseFrom5;
            case 6 -> EffectChangeType.ChooseFrom6;
            default -> throw new IllegalArgumentException("Case " + options + " not covered in Choose.");
        }, TargetType.Self, numOfSelections, EffectDuration.END_RESOLUTION());

    }

    /// This may choose multiple of the same choice.
    public static EffectChange Choose(int options, int numOfSelections) {
        return Choose(options, VariableGameNum.Num(numOfSelections));
    }

    /// @param options the number of options they can choose from
    /// @param numOfSelections the number of selections they can make
    /// @return a Duration of the {@code RandomlyChoose{options}} and {@code numOfSelections} until the End of Last Resolution.
    /// This may choose multiple of the same choice.
    public static EffectChange RandomlyChoose(int options, VariableGameNum numOfSelections) {
        return duration(switch (options) {
            case 2 -> EffectChangeType.RandomlyChooseFrom2;
            case 3 -> EffectChangeType.RandomlyChooseFrom3;
            case 4 -> EffectChangeType.RandomlyChooseFrom4;
            case 5 -> EffectChangeType.RandomlyChooseFrom5;
            case 6 -> EffectChangeType.RandomlyChooseFrom6;
            default -> throw new IllegalArgumentException("Case " + options + " not covered in Choose.");
        }, TargetType.Self, numOfSelections, EffectDuration.END_RESOLUTION());
    }

    /// This may choose multiple of the same choice.
    public static EffectChange RandomlyChoose(int options, int numOfSelections) {
        return RandomlyChoose(options, VariableGameNum.Num(numOfSelections));
    }

    /// Returns a {@code DamageAll} with the {@code TargetType.Target},
    /// since targets can be duplicated and each target would be damaged.
    public static EffectChange DamageTarget(int damage) {
        return of(EffectChangeType.DamageAll, TargetType.Target, damage);
    }

    /// Returns a {@code RestoreAll} with the {@code TargetType.Target},
    /// since targets can be duplicated and each target would be restored.
    public static EffectChange RestoreTarget(int restore) {
        return of(EffectChangeType.RestoreAll, TargetType.Target, restore);
    }
    /// Using commander pays
    public static EffectChange PayMaterial(int pay) {
        return of(EffectChangeType.PayMaterial, TargetType.UsingCommander, pay);
    }
    /// Using commander gains
    public static EffectChange GainMaterial(int gain) {
        return of(EffectChangeType.GainMaterial, TargetType.UsingCommander, gain);
    }
    /// Excavates the given number of cards from the deck for the using commander
    /// until the end of the last resolution.
    public static EffectChange Excavate(List<Condition> conditions,
                                        TargetType commanderTarget, VariableGameNum excavate) {
        return conditional(conditions, EffectChangeType.Excavate, commanderTarget, excavate,
            EffectDuration.conditional(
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

    /// Excavates from using commander and allowing adding conditions to the excavation
    public static EffectChange Excavate(List<Condition> conditions, int excavate) {
        return Excavate(conditions, TargetType.UsingCommander, VariableGameNum.Num(excavate));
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
            Stream.concat(Stream.of(TargetType.CardsInDeck, TargetType.CardsYouUse, TargetType.isSearchable), Arrays.stream(target)).toList(), 1,
            EffectDuration.conditional(
                // Ends early if the target leaves the deck
                List.of(Condition.of(ConditionType.MinThings,
                    List.of(TargetType.ThisDurationTarget, TargetType.CardsInDeck), 1)),
                // Ends at end of resolution
                Condition.of(ConditionType.EndOfResolution, TargetType.Gamestate, 1), 1));
    }

    /// Adds the selfPlacementEffect using the given TargetTypes.
    public static EffectChange PlacementZones(TargetType... zones) {
        return of(EffectChangeType.selfPlacementEffect, Arrays.asList(zones), 1);
    }

    public static EffectChange of(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        targets = new ArrayList<>(targets);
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
        targets = new ArrayList<>(targets);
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
        targets = new ArrayList<>(targets);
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
        targets = new ArrayList<>(targets);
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
     * You can still get the base condition using the public getChangeCondition, though you probably
     * should never have to use this function.
     */
    public static EffectChange noAutomaticCondition(List<Condition> conditions, EffectChangeType type, List<TargetType> targets, VariableGameNum strength, EffectDuration duration) {
        return new EffectChange(conditions, type, targets, strength, duration);
    }

    /**
     * Allows card description to be much less verbose, and prevents mistakes in identifying change conditions from its changes, over and over.
     * @param targets Is modified to add the additional constraints in the condition.
     * @return A list of base condition that an effectChangeType must meet to resolve, based on {@code targets}.
     */
    public static List<Condition> getChangeCondition(EffectChangeType type, List<TargetType> targets, VariableGameNum strength) {
        final VariableGameNum strengthCheck = VariableGameNum.MinCopy(strength);
        // Checks min strength for XVar effects. If the min is null, MinCopy just returns strength.
        switch(type) {
            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Random(EffectChangeType toRandom) -> {
                return getChangeCondition(toRandom, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.OpponentControls(EffectChangeType toOpponent) -> {
                return getChangeCondition(toOpponent, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Secretly(EffectChangeType toSecret) -> {
                return getChangeCondition(toSecret, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceShrouded(EffectChangeType fromPlacement) -> {
                targets.add(TargetType.ShroudableOrZone);
                return getChangeCondition(fromPlacement, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceFaceUp(EffectChangeType fromPlacement) -> {
                targets.add(TargetType.CanBePlacedFaceUpOrZone);
                return getChangeCondition(fromPlacement, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AndUsingSelf(EffectChangeType fromUsing) -> {
                return getChangeCondition(fromUsing, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AndUsingSelfIn(EffectChangeType fromUsing) -> {
                return getChangeCondition(fromUsing, targets, strength);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AndUsingTarget(EffectChangeType fromUsing) -> {
                return Stream.concat(Stream.of(Condition.Exists(TargetType.Target)),
                    getChangeCondition(fromUsing, targets, strength).stream()).toList();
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
                targets.add(TargetType.CardsOnTheField);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, targets, strengthCheck)
                );
            }

            case MultiTarget, UniqueTarget,
                 TargetAll, AdjacentTarget, AdjacentToOriginalTarget, NonAdjacentTarget,
                 SameLaneTarget, SameFileTarget -> {
                // Add proper conditions for these (It'd be a new condition type for field having the available target.)
                targets.add(TargetType.isTargetable);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case DeclareNum, DeclareName, DeclareAttribute, DeclareOwnPile, DeclareDirection,
                 DeclareLane, DeclareFile -> {
                targets.add(TargetType.canDeclare);
                return List.of(
                    Condition.Exists(targets)
                );
            }

            case DeclareThisLane, DeclareThisFile -> {
                targets.add(TargetType.canDeclare);
                return List.of(
                    Condition.inPosition(TargetType.FieldZones),
                    Condition.Exists(targets)
                );
            }

            case ChooseFrom2, ChooseFrom3, ChooseFrom4, ChooseFrom5, ChooseFrom6,
                 RandomlyChooseFrom2, RandomlyChooseFrom3, RandomlyChooseFrom4, RandomlyChooseFrom5,
                 RandomlyChooseFrom6 -> {
                targets.add(TargetType.canChoose);
                return List.of(
                    Condition.Exists(targets)
                );
            }

            case Reveal -> {
                targets.addAll(List.of(TargetType.NotRevealed, TargetType.isRevealable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Shroud -> {
                targets.add(TargetType.isShroudable);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Unshroud, UnshroudAll -> {
                targets.addAll(List.of(TargetType.ShroudedCards, TargetType.isUnshroudable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Discard, aftermathDiscard -> {
                // You don't necessarily have to discard a card in hand.
                targets.addAll(List.of(TargetType.isDiscardable, TargetType.CardsNotDiscarded));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Draw, DrawFromOpponentsDeck -> {
                targets.add(TargetType.canDraw);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case AddToHand -> {
                targets.add(TargetType.canAddToHand);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case AddToHandWith1Rage -> {
                targets.addAll(List.of(TargetType.canAddToHand, TargetType.CanGainRageCounters));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case selfPlacementEffect -> {
                targets.add(TargetType.UnoccupiedZones);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(TargetType.UsingCommander, TargetType.NotPassedCommanders),
                    Condition.Exists(targets)
                );
            }

            case Place, PlaceWithOnlyMaterialCost, PlaceAdjacentToThisCard, PlaceOnTarget, PlaceFaceUp, PlaceWith1Health -> {
                targets.addAll(List.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case PlaceWithNoCost, PlaceWithNoCostOnTarget -> {
                targets.add(TargetType.CardsWithSpaceToBePlaced);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case PlaceAsToken -> {
                targets.addAll(List.of(TargetType.NotTokenCards, TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case PlaceAnyAmount, PlaceMinusStrengthMaterialMin0 -> {
                targets.addAll(List.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlaced));
                return List.of(
                    Condition.Exists(targets)
                );
            }


            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceToken(String token) -> {
                targets.add(TargetType.UnoccupiedZones); // The target defines the zones it can be placed
                return List.of(
                    Condition.Exists(targets)
                );
            }

            case PlaceTargetNameToken -> {
                targets.add(TargetType.UnoccupiedZones);
                return List.of(
                    // All LivingObject can be the target.
                    Condition.Exists(TargetType.Target),
                    Condition.Exists(targets)
                );
            }

            case PlaceUsingHand, PlaceUsingDestroyed, PlaceUsingDiscard, PlaceUsingDisplaced, PlaceUsingDeck,
                 PlaceUsingDecisivePile, PlaceUsingZonesYouControl, PlaceUsingHandOrWithEffect,
                 PlaceUsingYourCardsOnField, PlaceUsingCardsOnField, PlaceUsingOpponentsCardsOnField,
                 PlaceUsingTarget -> {
                targets.addAll(List.of(TargetType.isPlaceable, TargetType.CardsWithSpaceToBePlacedAfterUse, usingPlacementToTarget(type)));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Search -> {
                targets.addAll(List.of(TargetType.CardsInDeck, TargetType.isSearchable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case Excavate -> {
                targets.addAll(List.of(TargetType.CardsInDeck, TargetType.CardsYouUse));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            // Just markers.
            case Production, Rideable, NoShuffleAfterExcavation -> {
                return List.of();
            }

            case Displace, DisplaceAll -> {
                targets.addAll(List.of(TargetType.isDisplaceable, TargetType.CardsNotDisplaced));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case DisplaceMaterial -> {
                targets.addAll(List.of(TargetType.isDisplaceable, TargetType.CardsNotDisplaced));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MaterialAvailable, targets, strengthCheck)
                );
            }

            case RideAdjacent -> {
                targets.add(TargetType.CardsThatCanRideAnAdjacentCard);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case ThisCardRides -> {
                targets.addAll(List.of(TargetType.RideableCardsWithoutARider, TargetType.CardsWhoseRideableCostCanBePaidByThis));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case SwapSelf, SecretlySwapSelf -> {
                targets.addAll(List.of(TargetType.isSwappable, TargetType.CardsExceptUsersTargets, TargetType.NotSelf, TargetType.CardsOnTheField, TargetType.ThisCouldMoveOnto));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.inPosition(TargetType.CardsOnTheField),
                    Condition.Exists(targets)
                );
            }

            case Swap2From, SecretlySwap2From -> {
                targets.addAll(List.of(TargetType.isSwappable, TargetType.CardsOnTheField));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(2, targets)
                );
            }

            case SwapTarget, SecretlySwapTarget -> {
                targets.addAll(List.of(TargetType.isSwappable, TargetType.CardsExceptUsersTargets, TargetType.CardsOnTheField));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(TargetType.Target, TargetType.CardsOnTheField, TargetType.isSwappable),
                    Condition.Exists(targets)
                );
            }

            case WarpSelf -> {
                targets.addAll(List.of(TargetType.ZonesOnly, TargetType.isWarpable, TargetType.ThisCouldMoveOnto));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.inPosition(TargetType.CardsOnTheField, TargetType.isWarpable),
                    Condition.Exists(targets)
                );
            }

            case WarpTarget -> {
                targets.addAll(List.of(TargetType.ZonesOnly, TargetType.isWarpable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(TargetType.Target, TargetType.CardsOnTheField, TargetType.isWarpable),
                    Condition.Exists(targets)
                );
            }

            case MoveForwards, MoveAllForwards -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveForwards, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveBackwards -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveBackwards, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveLeftOrRight -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveLeftOrRight, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveLeft -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveLeft, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveRight -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveRight, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveForwardsOrBackwards -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveForwardsOrBackwards, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case MoveAllDeclaredDirection, MoveAnyDirection -> {
                targets.addAll(List.of(TargetType.CardsThatCanMoveAnyDirection, TargetType.isMoveable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case GainMaterial -> {
                targets.add(TargetType.canGainMaterial);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case EffectChangeType addCounter when addCounter.getDetail() instanceof ChangeDetail.AddCounters(CounterType counter) -> {
                targets.add(targetWith(TargetDetail.CanGain(counter)));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case EffectChangeType addAllCounter when addAllCounter.getDetail() instanceof ChangeDetail.AddAllCounters(CounterType counter) -> {
                targets.add(targetWith(TargetDetail.CanGain(counter)));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case EffectChangeType removeCounter when removeCounter.getDetail() instanceof ChangeDetail.RemoveCounters(CounterType counter) -> {
                targets.add(targetWith(TargetDetail.CanLose(counter)));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(counterRemovalToRemovalCondition(type), targets, strengthCheck)
                );
            }

            case RemoveCountersFromMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.CountersAvailable, targets, strengthCheck)
                );
            }

            case Restore, RestoreAll -> {
                targets.add(TargetType.isRestorable); // Only commanders and cards on the field
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case Damage, DamageAll -> {
                targets.add(TargetType.isDamageable); // Only commanders and cards on the field
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, targets, 1) // Damage may be more than the target's health
                );
            }

            case HalveHealthRoundedUp, HalveHealthRoundedDown -> {
                targets.add(TargetType.CardsOnTheField);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinHealth, targets, 1)
                );
            }

            case RemoveHealthFromMaterial -> {
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.HealthAvailable, targets, strengthCheck)
                );
            }

            case Destroy -> {
                targets.addAll(List.of(TargetType.isDestroyable, TargetType.CardsNotDestroyed));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case ThisGainsActionOf -> {
                targets.add(TargetType.HasAction);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case Unreveal -> {
                targets.addAll(List.of(TargetType.Revealed, TargetType.isUnrevealable));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.of(ConditionType.MinThings, targets, strengthCheck)
                );
            }

            case ChangeToAnotherValidTarget -> {
                targets.add(TargetType.HasOtherAvailableTargets);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            // Continuous
            case Negate -> {
                targets.addAll(List.of(TargetType.isNegatable, TargetType.HasEffect));
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case NegateAll -> {
                targets.add(TargetType.isNegatable);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case NegateAnyEffect -> {
                targets.add(TargetType.hasNegatableEffect);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case ExcavateAddSiGNLtoExcavatedCardBeforeShuffle -> {
                targets.add(TargetType.CommandersWithExcavatedCardsThatCanGainSiGNLCounters);
                return List.of(
                    Condition.of(ConditionType.HigherThan0Strength, List.of(), strengthCheck),
                    Condition.Exists(targets)
                );
            }

            case WouldBeNegatedExceptByContinuousDestroyThisCard -> {
                return List.of(
                    Condition.inPosition(TargetType.isDestroyable),
                    Condition.Exists(targets)
                );
            }

            case YouWouldNegateTargetAddThisCardToHand -> {
                return List.of(
                    Condition.inPosition(TargetType.canAddToHand),
                    Condition.Exists(targets)
                );
            }

            // Pass should never be illegal.
            case pass -> {
                return List.of();
            }

            default -> throw new NotImplementedException(type, "EffectChangeType (" + type + ") conditions not implemented.");
        }
    }

    /// @return The TargetType with the given detail. (e.g. TargetDetail.CanGain(Flame) = CanGainFlameCounters)
    private static TargetType targetWith(TargetDetail detail) {
        return Arrays.stream(TargetType.values()).filter(t -> t.getDetail().equals(detail)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("No TargetType has the detail " + detail + "."));
    }

    /// @return The TargetType referenced by the given EffectChangeType with PlaceUsing detail.
    private static TargetType usingPlacementToTarget(EffectChangeType usingPlacement) {
        if (usingPlacement.getDetail() instanceof ChangeDetail.PlaceUsing(TargetType costCheck)) return costCheck;
        throw new IllegalArgumentException("Illegal placement type for usingPlacement (" + usingPlacement + ")");
    }
    private static ConditionType counterRemovalToRemovalCondition(EffectChangeType counterRemoval) {
        return switch(counterRemoval) {
            case RemoveCounters -> ConditionType.MinCounters;
            case RemoveEcho -> ConditionType.MinEchoCounters;
            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.RemoveCounters(CounterType counter) -> ConditionType.minCounters(counter);
            default -> throw new IllegalArgumentException("Illegal change type for counterRemoval (" + counterRemoval + ")");
        };
    }
}
