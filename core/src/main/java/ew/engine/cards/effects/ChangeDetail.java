package ew.engine.cards.effects;

import ew.engine.board.effectInstance.CounterType;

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

    /// Adds this counter to one target.
    record AddCounters(CounterType counter) implements ChangeDetail { }
    static AddCounters AddCounters(CounterType counter) {
        return new AddCounters(counter); }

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
}
