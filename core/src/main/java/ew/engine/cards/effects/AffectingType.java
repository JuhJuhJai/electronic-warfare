package ew.engine.cards.effects;

import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.*;
import ew.engine.board.state.GameState;
import ew.engine.board.zoneInstance.ZoneInstance;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import static ew.engine.cards.effects.EffectChangeType.*;

/**
 * <p>Given to an EffectChangeType, determines which effects affect the given type.
 * <p>Because I didn't want the EffectChangeType page to look incredibly ugly, or to use a function on ordinal,
 * this stores the list of what each change affects themselves.
 * @implNote EffectChangeType which don't ever have a duration don't need to be here. AffectingType checking
 * is only done to determine the specific thing a continuous affects about a LivingObject (or the state), and
 * doesn't affect TargetType.
 */
public enum AffectingType {
    State(GameState.class, () -> Arrays.asList(
        AddDrawPhase, AddBuildPhase, AddCombatPhase, AddAftermathPhase,
        SkipDrawPhase, SkipBuildPhase, SkipCombatPhase, SkipAftermathPhase, SkipCurrentPhase,
        RemoveDrawPhase, RemoveBuildPhase, RemoveCombatPhase, RemoveAftermathPhase, RemoveCurrentPhase,
        GainTriggerOpportunity
    )),
    Commander(CommanderInstance.class, () -> Arrays.asList(
        Production,
        IncreaseHandSize,
        IncreaseDamagePerCardDrawn,
        pass,
        UnaffectedByFlameCounters, UnaffectedByFrozenCounters, UnaffectedByInfectionCounters,
        NotUsable,
        NotTargetable,
        NotDamageable,
        NameCannotChange,
        ChangeToToken,
        GainOverclocked,
        OwnerBecomesThisCardsUser,
        HalveDamageOn,

        ExcavateAddSiGNLtoExcavatedCardBeforeShuffle
    )),
    Card(CardInstance.class, () -> Arrays.asList(
        NotPlaceable,
        NotShroudable,
        MustShroudWhenPlaced,
        Rideable,
        ChangeToToken,
        ChangeAttributeToEther, ChangeAttributeToTarget,
        GainImmobile,
        AddDoomedToName, AddVolcanicToName, RemoveName, CopyTargetsName,
        Displace, DisplaceMaterial,
        Search, Excavate,
        UnaffectedByFlameCounters, UnaffectedByFrozenCounters, UnaffectedByInfectionCounters,
        NotUsable,
        NotTargetable,
        NotDamageable,
        NameCannotChange,
        ChangeToToken,
        GainOverclocked,
        OwnerBecomesThisCardsUser,
        HalveDamageOn,
        // On the card that would be negated. Checked by the negation itself, which they replace.
        YouWouldNegateTargetAddThisCardToHand,
        WouldBeNegatedExceptByContinuousDestroyThisCard
    )),
    Zone(ZoneInstance.class, () -> Arrays.asList(
        CannotMoveOntoZone,
        CannotPlaceOnZone
    )),
    /// Just an abbreviation for affecting card, commander, and zone
    LivingObject(ew.engine.board.LivingObject.class, () -> Arrays.asList(
        Negate, NegateAll, DoubleDamageOf, ChangeToAnotherValidTarget, ThisGainsActionOf,
        DeclareAttribute, DeclareBothPiles, DeclareDirection, DeclareLane, DeclareThisLane, DeclareFile, DeclareThisFile, DeclareName, DeclareNum,
        DeclareOpponentsPile, DeclareOwnPile, DeclareBothPiles,
        // The choice is remembered until the end of the resolution, for the changes that depend on it.
        ChooseFrom2, ChooseFrom3, ChooseFrom4, ChooseFrom5, ChooseFrom6,
        RandomlyChooseFrom2, RandomlyChooseFrom3, RandomlyChooseFrom4, RandomlyChooseFrom5, RandomlyChooseFrom6,
        OpponentChoosesFrom2, OpponentChoosesFrom3, OpponentChoosesFrom4, OpponentChoosesFrom5, OpponentChoosesFrom6
    )),
    EffectObject(ew.engine.board.effectInstance.EffectObject.class, () -> Arrays.asList(
        EditOpenMindTokenToBeForAnyToken
    )),
    EffectInstance(ew.engine.board.effectInstance.EffectInstance.class, () -> Arrays.asList(
        NegateOneEffect,
        TriggerCanBeUsedInHand,
        ActivatableCanBeUsedInHand,
        WhileDestroyedActivatableAlsoUsableWhileDiscarded,
        RemoveNonMaterialPlacementRequirement,
        RemovePlaceCost, RemoveEffect,
        ResetTimesUsed,
        LowerTimesUsed
    )),
    ConditionInstance(ew.engine.board.effectInstance.ConditionInstance.class, () -> Arrays.asList(
        Negate,
        LessRequiredInOpenField,
        DamagingCardRequirementAutoMet
    )),
    EffectChange(ImmutableEffectChangeObject.class, () -> Arrays.asList(
        Negate,
        IncreaseAttackDamage,
        ExcavateMore,
        ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
        HalveDamageOn
    ));

    /// Throws if there's some EffectChangeType that's not included in any AffectingType. Use when
    public static void checkEffectChanges() throws IllegalStateException {
        for (EffectChangeType t : EffectChangeType.values()) {
            boolean found = false;
            for (AffectingType a : values()) {
                if (a.contains(t)) {
                    found = true;
                    break;
                }
            }
            if (!found) throw new IllegalStateException("No affectingType for " + t + " exists.");
        }
    }
    /// Returns the AffectingTypes the given check is included in.
    public static List<AffectingType> getAffectingTypes(EffectChangeType check) {
        List<AffectingType> found = new ArrayList<>();
        for (AffectingType a : values()) {
            if (a.contains(check)) found.add(a);
        }
        return found;
    }
    /// Made the first time it's used.
    private final Supplier<List<EffectChangeType>> makeChanges;
    private List<EffectChangeType> changes;
    public final Class<?> affects;
    AffectingType(Class<?> affects, Supplier<List<EffectChangeType>> changes) {
        this.affects = affects;
        this.makeChanges = changes;
    }
    public boolean contains(EffectChangeType check) {
        if (changes == null) changes = makeChanges.get();
        return changes.contains(check);
    }
}
