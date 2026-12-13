package ew.engine.board.effectInstance;

import ew.engine.board.LivingObject;
import ew.engine.cards.effects.AffectingType;
import ew.engine.cards.effects.Condition;
import ew.engine.cards.effects.hasOriginal;

import java.util.List;

public interface ImmutableEffectObject extends hasOriginal {
    List<AffectingType> affectsThis();
    boolean equals(Object other);
    boolean originalEquals(Object other);
    int hashCode();
    String toString();

    int getAddedBy();
    int getOriginalID();
    EffectInstance getEffectFrom();
    LivingObject getOwner();
    LivingObject getUser();
    List<ConditionInstance> getInstanceConditions();
    /// This is just for convenience. Everything else must use the specific object's {@code original()}.
    List<Condition> getOriginalConditions();
    int getEffectID();
    boolean isNegated();
    boolean isUsableBetweenEffectsInstance();
    boolean isUsableWhileShroudedInstance();
}
