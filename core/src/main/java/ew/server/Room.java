package ew.server;

import ew.engine.resolver.GameChoiceChange;
import ew.engine.resolver.Match;
import ew.playerData.Commander;

import java.util.List;

/** Stores one match and the commanders who control it, whose details can be read by the server. */
public class Room {
    final Match match;
    final ControllerInstance controller1;
    final ControllerInstance controller2;

    public Room(long roomID, long seed, Commander one, Commander two) {
        controller1 = new ControllerInstance(this, one);
        controller2 = new ControllerInstance(this, two);
        // Match decides which one goes first, but it doesn't matter which controller it is. The names don't mean anything, effects will be the same.
        this.match = new Match(roomID, seed,
            controller1, one, one.getSavedDecks().get(one.getSelectedDeck()),
            controller2, two, two.getSavedDecks().get(two.getSelectedDeck()));
    }

    /** Returns whether a commander was successfully added as a spectator. */
    public boolean addSpectator(Commander joiningCommander) {

    }

    /**
     * Given a commander and matchID, get the current choices available for that commander to make.
     * Throws IllegalArgumentException when the matchID doesn't match to a commander.
     */
    public List<GameChoiceChange> getNextAction(Commander commanderInGame) {

    }
}
