package ew.server;

import ew.engine.resolver.MatchFormat;
import ew.playerData.Commander;
import ew.engine.resolver.Match;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

public class Server {
    final int MAX_WAITING_TIME = 20; // Seconds
    final Map<Long, Commander> commanderList = new HashMap<>();
    final Map<Long, Room> roomList = new HashMap<>();
    final Queue<Commander> waitingRoom = new ConcurrentLinkedQueue<>();
    final SecureRandom random = new SecureRandom();
    long nextCommanderID = 1;
    long nextMatchID = 1;

    public Server() {
        commanderList.put(0L, new Commander(0L, "Admin"));
    }

    public Commander getCommander(long commanderID) {
        return commanderList.get(commanderID);
    }

    /** Returns the ID of the made commander. */
    public long createCommander(String name) {
        commanderList.put(nextCommanderID, new Commander(nextCommanderID, name));
        return nextCommanderID++;
    }

    /** Returns the ID of a room the commander has joined - 0 if no room was joined within the MAX_WAITING_TIME. */
    public long joinGame(Commander joiningCommander) throws InterruptedException, IllegalStateException {
        if (waitingRoom.contains(joiningCommander)) throw new IllegalStateException("Commander " + joiningCommander + " is already in waiting list.");

        waitingRoom.add(joiningCommander);

        double waitingTime = 0;
        while (waitingTime < MAX_WAITING_TIME) {
            Thread.sleep(20);
            waitingTime += 0.02;
            for (Commander commander : waitingRoom) {
                if (joiningCommander.getPlayerID() != commander.getPlayerID()) {
                    roomList.put(nextMatchID, new Room(MatchFormat.STANDARD, nextMatchID, random.nextInt(), joiningCommander, commander));
                    waitingRoom.remove(joiningCommander);
                    waitingRoom.remove(commander);
                    return nextMatchID++;
                }
            }
        }

        waitingRoom.remove(joiningCommander);
        return 0;
    }
}
