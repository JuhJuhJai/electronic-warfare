package ew.engine.cards.effects;

import java.util.Arrays;
import java.util.List;

import static ew.engine.cards.effects.EffectChangeType.*;

/** Given to an EffectChangeType, determines which effects affect the given type. */
public enum AffectingType {
    State(Arrays.asList(

    )),
    Commander(Arrays.asList(
        Production,
        IncreaseHandSize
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
    LivingObject(Arrays.asList(

    )),
    EffectInstance(Arrays.asList(
        ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
        IncreaseAttackDamage, // If it mentions the type that it affects, then it's scope is EffectInstance.
        TriggersCanBeUsedInHand,
        ActivatableCanBeUsedInHand,
        WhileDestroyedActivatableAlsoUsableWhileDiscarded,
        RemoveNonMaterialPlacementRequirement
    )),
    ConditionInstance(Arrays.asList(
        OneLessRequiredInOpenField,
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
    Duration(Arrays.asList(

    ));

    private final List<EffectChangeType> changes;
    AffectingType(List<EffectChangeType> changes) {
        this.changes = changes;
    }
    public boolean contains(EffectChangeType check) {
        return changes.contains(check);
    }
}
