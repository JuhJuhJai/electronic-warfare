package ew.server;

import ew.engine.board.GameEvent;
import ew.engine.resolver.*;
import ew.playerData.Commander;

import java.security.SecureRandom;
import java.security.SecureRandomParameters;
import java.security.SecureRandomSpi;
import java.util.List;
import java.util.Map;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/** Stores one match and the commanders who control it, whose details can be read by the server. */
public class Room {
    final long roomID;
    final long seed;
    final Match match;
    final Log log = new Log();
    final MatchFormat format;
    GameResult result = null;

    final ControllerInstance controller1;
    final ControllerInstance controller2;

    public String toString() { return format + " room with match between " + controller1.getCommander() + " and " + controller2.getCommander(); }
    public long getRoomID() { return roomID; }
    public long getSeed() { return seed; }
    public ControllerInstance getController1() { return controller1; }
    public ControllerInstance getController2() { return controller2; }
    public Log getLog()                             { return log; }
    /** Returns null if the game isn't finished. */
    public GameResult getGameResult() { return result; }

    public void addLogEvent(GameEvent event)        { log.addEvent(List.of(event)); }
    public void addLogEvent(List<GameEvent> events) { log.addEvent(events); }
    public void setResult(GameResult result)        { this.result = result; }

    public Room(MatchFormat format, long roomID, int seed, Commander one, Commander two) {
        this.format = format;
        this.roomID = roomID;
        this.seed = seed;
        RandomGenerator random = new SecureRandom(SecureRandom.getSeed(seed));
        if (random.nextInt(1, 2) == 1) {
            controller1 = new ControllerInstance(this, one);
            controller2 = new ControllerInstance(this, two);
        }
        else {
            controller1 = new ControllerInstance(this, two);
            controller2 = new ControllerInstance(this, one);
        }
        this.match = new Match(this, roomID, random,
            one, one.getSavedDecks().get(one.getSelectedDeck()),
            two, two.getSavedDecks().get(two.getSelectedDeck()));
    }

    /** Returns whether a commander was successfully added as a spectator. */
    public boolean addSpectator(Commander joiningCommander) {

    }

    /**
     * Given a commander and matchID, get the current choices available for that commander to make.
     * Throws IllegalArgumentException when the matchID doesn't match to a commander.
     */
    public List<GameChoice> getNextAction(long commanderID) {
        if (controller1.getCommander().getPlayerID() == commanderID) return controller1.get
    }
}
