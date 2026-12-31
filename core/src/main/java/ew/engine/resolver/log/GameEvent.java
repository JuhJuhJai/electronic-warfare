package ew.engine.resolver.log;

import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.board.state.GameState;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;

import java.util.List;
import java.util.Optional;

public class GameEvent {
    final ImmutableEffectChangeObject change;
    final EventInfo eventInfo; // parsed in string conversion based on EffectChangeType.
    final int turn;
    final MainTimingPoint mainTimingPoint;
    final boolean player1Vis;
    final boolean player2Vis;

    private record TargetInfo(int id, String originalName, String nameInstance) { }

    public Optional<ImmutableEffectChangeObject> getChange() { return Optional.ofNullable(change); }
    public EventInfo info() { return eventInfo; }
    public boolean getPlayer1Vis() { return player1Vis; }
    public boolean getPlayer2Vis() { return player2Vis; }
    public int getTurn() { return turn; }

    private GameEvent(GameState timingCheck, ImmutableEffectChangeObject change, EventInfo eventInfo, boolean player1Vis, boolean player2Vis) {
        this.change = change;
        this.eventInfo = eventInfo;
        this.player1Vis = player1Vis;
        this.player2Vis = player2Vis;
        this.turn = timingCheck.turn;
        this.mainTimingPoint = timingCheck.mainTimingPoint;
    }

    /// Use to make a GameEvent of any change.
    public static GameEvent of(GameState timingCheck, ImmutableEffectChangeObject change, EventInfo eventInfo, boolean player1Vis, boolean player2Vis) {
        return new GameEvent(timingCheck, change, eventInfo, player1Vis, player2Vis);
    }

    /// Variant for EffectInstance that set the change to nul and adds {@code of} to info.
    public static GameEvent ofEffect(GameState timingCheck, EffectInstance of, EventInfo info, boolean player1Vis, boolean player2Vis) {
        return new GameEvent(timingCheck, null, EventInfo.andInfo(EventInfo.effectReference(of), info), player1Vis, player2Vis);
    }

    /// Sets player1Vis and player2Vis to true.
    public static GameEvent system(GameState timingCheck, ImmutableEffectChangeObject systemChange, EventInfo eventInfo) {
        return new GameEvent(timingCheck, systemChange, eventInfo, true, true);
    }

    /// Sets player1Vis and player2Vis to false, and adds {@code EventInfo.ContinuousActive} to eventInfo.
    public static GameEvent continuous(GameState timingCheck, ImmutableEffectChangeObject continuous, ChangeInfo continuousInfo) {
        return new GameEvent(timingCheck, continuous, EventInfo.continuousActive(
            EventInfo.onTarget(continuousInfo.as(LivingObject.class).orElse(null),
                EventInfo.strength(continuousInfo.strengthOr0()))),
            false, false);
    }

    /// Sets the info to {@code EventInfo.FailedUse()}
    public static GameEvent failed(GameState timingCheck, ImmutableEffectChangeObject failedEffect) {
        return new GameEvent(timingCheck, failedEffect, EventInfo.failedUse(),
            failedEffect.getUser().getCommanderOneVis(), failedEffect.getUser().getCommanderTwoVis());
    }

    public static GameEvent startOfResolution(GameState timingCheck) {
        return new GameEvent(timingCheck, null, EventInfo.startOfResolution(), true, true);
    }

    // If the owner of the effectChangeInstance is null, then the gamestate did the change.
    // If the eventInfo is null, then the change failed.
    /* Incomplete. Must change format based on the type of the change. */
    /** Returns the formatted information from this change to a player that has full information from the change. */
    public String toVisibleString() {
        StringBuilder builder = new StringBuilder();
        builder.append(change == null ? "" : change.toString());

        List<LivingObject> targets = eventInfo.allAs(LivingObject.class);
        if (!targets.isEmpty()) {
            builder.append(" targeting ");
            for (LivingObject target : targets) {
                builder.append(target.toString()).append(" ");
            }
        }

        eventInfo.as(EventInfo.Strength.class).ifPresent(strength -> builder.append(" with strength ").append(strength.strength()));

        return builder.toString();
    }

    /* Incomplete. Must know whether to return an empty String or to return whether "something happened you have less information on"
    (e.g. knows opponent drew a card, doesn't know what the card is. Opponent would know what the card is.) */
    /** Returns the formatter information from this change to a player that has the minimal information from the change. May be empty. */
    public String toHiddenString() {
        // Some events, like a change failing, don't have an object.
        return eventInfo.as(LivingObject.class).map(o -> "Hidden change from " + o).orElse("Hidden change");
    }
}
