package ew.server;

import ew.playerData.Commander;
import ew.engine.resolver.Match;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Server {
    final Map<Long, Commander> commanderList;
    final Map<Long, Match> matchList;
    final List<Commander> waitingRoom;
    long nextCommanderID = 1;

    public Server() {
        commanderList = new HashMap<>();
        matchList = new HashMap<>();
        waitingRoom = new ArrayList<>();
        commanderList.put(0L, new Commander(0L, "Admin"));
    }

    public Commander getCommander(long commanderID) {
        return commanderList.get(commanderID);
    }

    /** Returns the ID of the made commander. */
    public Long createCommander(String name) {
        commanderList.put(nextCommanderID, new Commander(nextCommanderID, name));
        return nextCommanderID++;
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
