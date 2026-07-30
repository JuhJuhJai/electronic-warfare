package ew.server;

import ew.engine.resolver.Match;
import ew.playerData.Commander;

public class Room {
    final Match match;

    public Room(Match match) {
        this.match = match;
    }

    /** Returns a matchID when the commander joins the game. */
    public long joinGame(Commander joiningCommander) {

    }

    /**
     * Given a commander and matchID, get the current choices available for that commander to make.
     * Throws IllegalArgumentException when the matchID doesn't match to a commander.
     */
    public void getNextAction(long matchID, Commander commanderInGame) {

    }
}
