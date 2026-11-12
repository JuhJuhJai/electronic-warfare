package ew.engine.cards.effects;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static ew.engine.cards.effects.EffectChangeType.*;

/**
 * <p>Given to an EffectChangeType, determines which effects affect the given type.
 * <p>Because I didn't want the EffectChangeType page to look incredibly ugly, or to use a function on ordinal,
 * this stores the list of what each effect affects themselves. This does mean that the lookup time for finding
 * is the affecting type of something is changed to O(n) rather than O(1).
 */
public enum AffectingType {
    State(Arrays.asList(

    )),
    Commander(Arrays.asList(
        Production,
        IncreaseHandSize,
        IncreaseDamagePerCardDrawn
    )),
    Card(Arrays.asList(
        NotPlaceable,
        Rideable
    )),
    CardOrCommander(Arrays.asList(
        NotUsable,
        NotTargetable,
        NotDamageable
    )),
    Zone(Arrays.asList(
        CannotMoveOntoZone
    )),
    CardOrZone(Arrays.asList(

    )),
    LivingObject(Arrays.asList(

    )),
    EffectInstance(Arrays.asList(
        ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
        IncreaseAttackDamage, // If it mentions the type that it affects, then it's scope is EffectInstance.
        TriggersCanBeUsedInHand, // Since there's no target type for effect (this is the targetType), "Triggers" must be stated.
        ActivatableCanBeUsedInHand,
        WhileDestroyedActivatableAlsoUsableWhileDiscarded,
        RemoveNonMaterialPlacementRequirement
    )),
    ConditionInstance(Arrays.asList(
        LessRequiredInOpenField,
        DamagingCardRequirementAutoMet
    )),
    EffectChange(Arrays.asList(
        EditOpenMindTokenToBeForAnyToken,
        ExcavateMore,
        YouWouldNegateACardAddThisCardToHand,
        CardYouControlWouldBeNegatedDestroyThisCard
    )),
    VariableGameNum(Arrays.asList(
        HalveDamageOnThis
    )),
    /// Work specifically on Duration (You would choose Effect otherwise, for a Continuous that affects other continuous)
    Duration(Arrays.asList(

    ));

    /// Throws if there's some EffectChangeType that's not included in any AffectingType.
    public static void checkEffectChanges() throws IllegalStateException {
        for (EffectChangeType t : EffectChangeType.values()) {
            boolean found = false;
            for (AffectingType a : values()) {
                if (a.changes.contains(t)) {
                    found = true;
                    break;
                }
            }
            if (!found) throw new IllegalStateException("No affectingType for " + t + " exists.");
        }
    }
    /// Returns the AffectingType the given check is included in.
    public static List<AffectingType> getAffectingTypes(EffectChangeType check) {
        List<AffectingType> found = new ArrayList<>();
        for (AffectingType a : values()) {
            if (a.contains(check)) found.add(a);
        }
        return found;
    }
    private final List<EffectChangeType> changes;
    AffectingType(List<EffectChangeType> changes) {
        this.changes = changes;
    }
    public boolean contains(EffectChangeType check) {
        return changes.contains(check);
    }
}
