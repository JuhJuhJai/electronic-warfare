package ew.engine.cards.effects;

public enum EffectType {
    PlaceCost,
    Unshroud,
    Placed,
    Continuous, // A continuous that ALWAYS applies (e.g. Your attacks gain 1 damage.)
    Trigger,
    Activatable,
    Action
}
