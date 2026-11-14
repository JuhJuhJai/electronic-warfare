package ew.engine.resolver.log;

import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeInstance;
import ew.engine.board.state.GameState;
import ew.engine.board.state.TimingPoint;
import ew.engine.resolver.info.Info;
import ew.engine.resolver.info.EventInfo;

import java.util.Optional;

public class GameEvent {
    final ImmutableEffectChangeInstance change;
    final EventInfo eventInfo; // parsed in string conversion based on EffectChangeType.
    final int turn;
    final TimingPoint timingPoint;
    final boolean player1Vis;
    final boolean player2Vis;
    /* Variables defined by the livingObject target given, as opposed to copying the living object every time. */
    final int targetID;
    final String originalTargetName;
    final String targetName;

    public ImmutableEffectChangeInstance getChange() { return change; }
    public EventInfo getEventInfo() { return eventInfo; }
    public boolean getPlayer1Vis() { return player1Vis; }
    public boolean getPlayer2Vis() { return player2Vis; }
    public int getTarget() { return targetID; }
    public int getTurn() { return turn; }


    private GameEvent(GameState timingCheck, EffectChangeInstance change, EventInfo eventInfo, boolean player1Vis, boolean player2Vis) {
        this.change = new ImmutableEffectChangeInstance(change);
        this.eventInfo = eventInfo;
        this.player1Vis = player1Vis;
        this.player2Vis = player2Vis;
        this.turn = timingCheck.turn;
        this.timingPoint = timingCheck.timingPoint;
        Optional<EventInfo.Target> isTarget = eventInfo.as(EventInfo.Target.class);
        if (isTarget.isPresent()) {
            LivingObject target = isTarget.get().object();
            this.targetID = target.getInstanceID();
            this.originalTargetName = target.original().originalName;
            this.targetName = target.getNameInstance();
        }
        else {
            this.targetID = -1;
            this.originalTargetName = "";
            this.targetName = "";
        }
    }

    public GameEvent of(GameState timingCheck, EffectChangeInstance change, EventInfo eventInfo, boolean player1Vis, boolean player2Vis) {
        return new GameEvent(timingCheck, change, eventInfo, player1Vis, player2Vis);
    }

    /// Sets player1Vis and player2Vis to true.
    public GameEvent system(GameState timingCheck, EffectChangeInstance systemChange, EventInfo eventInfo) {
        return new GameEvent(timingCheck, systemChange, eventInfo, true, true);
    }

    public static GameEvent failed(GameState timingCheck, EffectChangeInstance failedEffect) {
        return new GameEvent(timingCheck, failedEffect, Info.noInfo(),
            failedEffect.getUser().getCommanderOneVis(), failedEffect.getUser().getCommanderTwoVis());
    }

    // If the owner of the effectChangeInstance is null, then the gamestate did the change.
    // If the eventInfo is null, then the effect failed.
    /* Incomplete. Must change format based on the type of the change. */
    /** Returns the formatted information from this change to a player that has full information from the change. */
    public String toVisibleString() {
        StringBuilder builder = new StringBuilder();
        builder.append(change.toString());

        Optional<EventInfo.Target> isTarget = eventInfo.as(EventInfo.Target.class);
        isTarget.ifPresent(target -> builder.append(" targeting ").append(target.object().toString()));

        Optional<EventInfo.Strength> isStrength = eventInfo.as(EventInfo.Strength.class);
        isStrength.ifPresent(strength -> builder.append(" with strength ").append(strength.strength()));

        return builder.toString();
    }

    /* Incomplete. Must know whether to return an empty String or to return whether "something happened you have less information on"
    (e.g. knows opponent drew a card, doesn't know what the card is. Opponent would know what the card is.) */
    /** Returns the formatter information from this change to a player that has the minimal information from the change. May be empty. */
    public String toHiddenString() {
        return "Hidden effect from " + change.getUser();
    }
}
