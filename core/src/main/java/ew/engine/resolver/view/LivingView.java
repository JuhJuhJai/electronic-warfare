package ew.engine.resolver.view;

import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.cards.CardAttribute;

import java.util.List;

/// View that all livingObject share.
public record LivingView(int healthMax, int currentHealth, int instanceID, int priority, String name, Position position, SideID owner, SideID controller,
                         List<EffectInstanceView> effects, List<CounterType> counters, List<TargetInstance> target, List<DurationView> influence,
                         int Xvariable, int Qvariable,
                         int declaredNum, String declaredName, CardAttribute declaredAttribute, int declaredPile, int declaredLane, Direction declaredDirection, List<Integer> declaredChoices,
                         boolean isNegated, boolean isRevealed, boolean isDestroyed) {
    public LivingView(LivingObject check, boolean visible, List<DurationView> influence) {
        this(
            visible ? check.getHealthMaxInstance() : -1,
            visible ? check.getHealthInstance() : -1,
            visible ? check.getInstanceID() : -1,
            visible ? check.getPriority() : -1,
            visible ? check.getNameInstance() : "",
            visible ? check.getPosition() : Position.Pile(check.getPosition().getBoardLocation(), CardRideState.NORMAL, -1),
            visible ? check.getOriginalOwner() : SideID.OMNI,
            visible ? check.getController() : SideID.OMNI,
            visible ? check.getInstancedEffects().stream().map(EffectInstanceView::new).toList() : List.of(),
            visible ? check.getCounters() : List.of(),
            visible ? check.getTarget() : List.of(),
            visible ? influence : List.of(),
            visible ? check.getX() : -1,
            visible ? check.getQ() : -1,
            visible ? check.getDeclaredNum() : -1,
            visible ? check.getDeclaredName() : "",
            visible ? check.getDeclaredAttribute() : CardAttribute.None,
            visible ? check.getDeclaredPile().owner == SideID.ONE ? check.getDeclaredPile().type.toDeclared() : -check.getDeclaredPile().type.toDeclared() : 0,
            visible ? check.getDeclaredLane() : 0,
            visible ? check.getDeclaredDirection() : null,
            visible ? check.getDeclaredChoices() : List.of(),
            visible ? check.isNegated() : false,
            visible ? check.isRevealed() : false,
            visible ? check.isDestroyed() : false
        );
    }
}
