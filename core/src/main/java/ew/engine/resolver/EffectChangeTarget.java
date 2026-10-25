package ew.engine.resolver;

import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.LivingObject;

import java.util.List;

/** When created, also provides a list of given targets for the effect. Made by getActiveConstantContinuous. */
public interface EffectChangeTarget {
    EffectChangeInstance effect();
    List<LivingObject> targets();
    List<Integer> info();
    EffectChangeTarget getSelf();
}
