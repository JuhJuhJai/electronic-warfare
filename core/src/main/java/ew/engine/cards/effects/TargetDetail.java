package ew.engine.cards.effects;

import ew.engine.board.effectInstance.CounterType;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;

/** The extra information a {@link TargetType} carries when it's about one counter. Works the same way as {@link ChangeDetail}. */
public sealed interface TargetDetail {
    /// For every target that isn't about one counter.
    record None() implements TargetDetail { }
    static None None() {
        return new None(); }

    record With(CounterType counter) implements TargetDetail { }
    static With With(CounterType counter) {
        return new With(counter); }

    record CanGain(CounterType counter) implements TargetDetail { }
    static CanGain CanGain(CounterType counter) {
        return new CanGain(counter); }

    record CanLose(CounterType counter) implements TargetDetail { }
    static CanLose CanLose(CounterType counter) {
        return new CanLose(counter); }

    record AffectedBy(CounterType counter) implements TargetDetail { }
    static AffectedBy AffectedBy(CounterType counter) {
        return new AffectedBy(counter); }

    record Attribute(CardAttribute attribute) implements TargetDetail { }
    static Attribute Attribute(CardAttribute attribute) {
        return new Attribute(attribute); }

    record ExceptAttribute(CardAttribute attribute) implements TargetDetail { }
    static ExceptAttribute ExceptAttribute(CardAttribute attribute) {
        return new ExceptAttribute(attribute); }

    record HasEffect(EffectType type) implements TargetDetail { }
    static HasEffect HasEffect(EffectType type) {
        return new HasEffect(type); }

    record NameReference(CardDefinition reference) implements TargetDetail { }
    static NameReference NameReference(CardDefinition reference) {
        return new NameReference(reference); }
}
