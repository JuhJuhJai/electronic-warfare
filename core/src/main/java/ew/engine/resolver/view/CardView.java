package ew.engine.resolver.view;

import ew.engine.board.Position;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.cards.CardAttribute;
import ew.playerData.CardModifier;

public record CardView(LivingView l, boolean isDecisive, boolean isToken, CardAttribute attribute, CardModifier modifier,
                       boolean faceUp, boolean shrouded, boolean shroudedThisTurn, boolean isExcavated, boolean isSearched, boolean occupiesZone,
                       Position undisplacementPosition,
                       int thisCardsRider) {
    public CardView(CardInstance card, LivingView l, boolean visible) {
        this(l,
            visible ? card.isDecisiveInstance() : false,
            visible ? card.isTokenInstance() : false,
            visible ? card.getInstanceAttribute() : CardAttribute.None,
            visible ? card.getModifier() : CardModifier.NOT_VISIBLE,
            visible ? card.isFaceUp() : false,
            visible ? card.isShrouded() : false,
            visible ? card.wasShroudedThisTurn() : false,
            visible ? card.isExcavated() : false,
            visible ? card.isSearched() : false,
            visible ? card.isOccupying() : true,
            visible ? card.getUndisplacementLocation() : null,
            visible ? card.getThisCardsRider() == null ? 0 : card.getThisCardsRider().getInstanceID() : 0
        );
    }
}
