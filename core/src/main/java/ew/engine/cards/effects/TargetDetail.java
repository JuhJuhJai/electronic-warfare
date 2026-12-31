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

    /// Use for targetType that are just abbreviations for other TargetType combined. Functionally the same as putting the targetType together.
    record Abbreviation(TargetType... from) implements TargetDetail { }
    static Abbreviation Abbreviation(TargetType... from) {
        return new Abbreviation(from); }

    /// Use for targetType that refer to the target meeting any of the "or" TargetType.
    record Compound(TargetType... or) implements TargetDetail { }
    static Compound Compound(TargetType... or) {
        return new Compound(or); }

    /// Use for targetType that are just the reverse of another TargetType.
    record Reverse(TargetType reverse) implements TargetDetail { }
    static Reverse Reverse(TargetType reverse) {
        return new Reverse(reverse); }

    /// Use for targetType that find things in reference to cards of some other TargetType.
    record FromTarget(TargetType from, TargetType to) implements TargetDetail { }
    static FromTarget FromTarget(TargetType from, TargetType to) {
        return new FromTarget(from, to); }
    /// Abbreviation for fromTarget that sets {@code from} to {TargetType.Target}.
    static FromTarget UserTarget(TargetType to) {
        return new FromTarget(TargetType.Target, to); }

    /// Keeps targets which have the given number of targets after TargetType resolution from their perspective.
    record TargetHas(int amount, TargetType... mustHave) implements TargetDetail { }
    static TargetHas TargetHas(int amount, TargetType... mustHave) {
        return new TargetHas(amount, mustHave); }
    /// Keeps targets which have at least one target after TargetType resolution from their perspective.
    static TargetHas TargetHas(TargetType... mustHave) {
        return new TargetHas(1, mustHave); }

    record IsTargeting(TargetType target) implements TargetDetail { }
    static IsTargeting IsTargeting(TargetType target) {
        return new IsTargeting(target); }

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

    record HasEffect(EffectType type) implements TargetDetail { }
    static HasEffect HasEffect(EffectType type) {
        return new HasEffect(type); }

    record NameReference(CardDefinition reference) implements TargetDetail { }
    static NameReference NameReference(CardDefinition reference) {
        return new NameReference(reference); }

    /// Used for "uses cards" TargetType to denote that this effect can also be met normally.
    record OrNormal() implements TargetDetail { }
    static OrNormal OrNormal() {
        return new OrNormal(); }

    record Name(String check) implements TargetDetail { }
    static Name Name(String check) {
        return new Name(check); }
}
