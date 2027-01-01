package ew.engine.cards.effects;

/// For {@link ChangeDetail} which just modify an existing {@link EffectChangeType} in choice resolution.
public interface ReplacementChange {
    EffectChangeType getReplacing();
}
