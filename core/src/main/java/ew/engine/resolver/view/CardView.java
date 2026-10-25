package ew.engine.resolver.view;

import ew.engine.board.Position;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.cards.CardAttribute;

import java.util.List;

public record CardView(int livingID, String name, Position position, int health, CardAttribute attribute,
                       List<CounterType> counters, List<EffectInstanceView> effects, boolean faceUp, boolean shrouded) {
    public CardView(CardInstance card, boolean visible) {
        this(
            visible ? card.getInstanceID() : 0,
            visible ? card.getNameInstance() : "",
            card.getPosition(),
            visible ? card.getHealth() : 0,
            visible ? card.getInstanceAttribute() : CardAttribute.None,
            visible ? card.getCounters() : List.of(),
            visible ? card.getInstancedEffects().stream().map(EffectInstanceView::new).toList() : List.of(),
            visible ? card.isFaceUp() : false,
            visible ? card.isShrouded() : false
        );
    }
}
