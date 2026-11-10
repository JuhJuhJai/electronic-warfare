package ew.engine.resolver.view;

import ew.engine.board.effectInstance.EffectInstance;

import java.util.List;

public record EffectInstanceView(int effectID, String view, List<ConditionView> conditions, List<EffectChangeView> cost, List<EffectChangeView> effect) {
    public EffectInstanceView(EffectInstance check) {
        this(
            check.getEffectID(),
            check.toString(),
            check.getInstanceConditions().stream().map(ConditionView::new).toList(),
            check.getInstanceCost().stream().map(EffectChangeView::new).toList(),
            check.getInstanceEffectChanges().stream().map(EffectChangeView::new).toList()
        );
    }
}
