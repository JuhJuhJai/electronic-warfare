package ew.server;

import ew.playerData.Commander;
import ew.engine.resolver.Match;

import java.util.*;
import java.util.concurrent.*;

public class Server {
    final int MAX_WAITING_TIME = 20; // Seconds
    final Map<Long, Commander> commanderList = new HashMap<>();
    final Map<Long, Room> roomList = new HashMap<>();
    final Queue<Commander> waitingRoom = new ConcurrentLinkedQueue<>();
    SplittableRandom random = new SplittableRandom();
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

    /** Returns the ID of a room the commander has joined - 0 if no room has been joined. */
    public long joinGame(Commander joiningCommander) throws InterruptedException, IllegalStateException {
        if (waitingRoom.contains(joiningCommander)) throw new IllegalStateException("Commander " + joiningCommander + " is already in waiting list.");

        waitingRoom.add(joiningCommander);

        double waitingTime = 0;
        while (waitingTime < MAX_WAITING_TIME) {
            for (Commander commander : waitingRoom) {
                if (joiningCommander.getPlayerID() != commander.getPlayerID()) {
                    final long r = random.nextLong();
                    roomList.put(r, new Room(nextMatchID, r, joiningCommander, commander));
                    return nextMatchID++;
                }
            }
            Thread.sleep(20);
            waitingTime += 0.02;
        }

        waitingRoom.remove(joiningCommander);
        return 0;
    }
}
