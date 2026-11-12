package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.AffectingType;

import java.util.List;

public interface ImmutableEffectObject {
    List<AffectingType> affectsThis();
    boolean equals(Object other);
    int hashCode();
    String toString();

    int getAddedBy();
    int getOriginalID();
    EffectInstance getEffectFrom();
    LivingObject getOwner();
    LivingObject getUser();
    List<ConditionInstance> getInstanceConditions();
    int getEffectID();
    int getTimesUsedThisTurn();
    boolean isNegated();
    boolean isUsableBetweenEffectsInstance();
    boolean isUsableWhileShroudedInstance();
}
