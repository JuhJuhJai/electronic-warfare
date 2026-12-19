package ew.engine.cards.effects;

import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.state.Phase;

import java.util.function.Supplier;

/**
 * The extra information an {@link EffectChangeType} carries when its name alone repeats a pattern
 * (which counter is added, which token is placed...). Everything else has {@link None}.
 *
 * <p>In a switch over EffectChangeType, handle a whole family at once and get its information with:
 * <pre>{@code case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AddCounters(CounterType counter) -> { }}</pre>
 * Since cases are checked from top to bottom, a special case for one member must be written above its family.
 */
public sealed interface ChangeDetail {
    /// For every change whose name already says everything.
    record None() implements ChangeDetail { }
    static None None() {
        return new None(); }

    /// @param counter Added to one target.
    record AddCounters(CounterType counter) implements ChangeDetail { }
    static AddCounters AddCounters(CounterType counter) {
        return new AddCounters(counter); }

    /// @param counter Added to every target.
    record AddAllCounters(CounterType counter) implements ChangeDetail { }
    static AddAllCounters AddAllCounters(CounterType counter) {
        return new AddAllCounters(counter); }

    /// Removes this counter from any combination of targets.
    record RemoveCounters(CounterType counter) implements ChangeDetail { }
    static RemoveCounters RemoveCounters(CounterType counter) {
        return new RemoveCounters(counter); }

    /// @param cardName The name of the token's constant in CardDefinition. It's a name rather than the CardDefinition itself because
    /// CardDefinition uses EffectChangeType while it's still being created, so the constant could still be null here.
    record PlaceToken(String cardName) implements ChangeDetail { }
    static PlaceToken PlaceToken(String cardName) {
        return new PlaceToken(cardName); }

    /// @param costCheck Checks that the placement cost can be met by the things this placement uses.
    record PlaceUsing(TargetType costCheck) implements ChangeDetail { }
    static PlaceUsing PlaceUsing(TargetType costCheck) {
        return new PlaceUsing(costCheck); }

    /// @param phase The referenced phase to add.
    record AddPhase(Phase phase) implements ChangeDetail { }
    static AddPhase AddPhase(Phase phase) {
        return new AddPhase(phase); }

    /// @param phase The referenced phase to skip.
    record SkipPhase(Phase phase) implements ChangeDetail { }
    static SkipPhase SkipPhase(Phase phase) {
        return new SkipPhase(phase); }

    /// @param phase The referenced phase to remove.
    record RemovePhase(Phase phase) implements ChangeDetail { }
    static RemovePhase RemovePhase(Phase phase) {
        return new RemovePhase(phase); }

    /// @param instead Used in continuous to replace an effect.
    /// <p>Made the first time it's used, since EffectChangeType can't make an EffectChange while it's still being created.
    record EffectInstead(Supplier<EffectChange> instead) implements ChangeDetail {
        public EffectInstead {
            final Supplier<EffectChange> make = instead;
            final EffectChange[] made = new EffectChange[1];
            instead = () -> {
                if (made[0] == null) made[0] = make.get();
                return made[0];
            };
        }
    }
    static EffectInstead EffectInstead(Supplier<EffectChange> instead) {
        return new EffectInstead(instead); }
}
