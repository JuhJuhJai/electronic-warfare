package ew.server;

import ew.playerData.Commander;
import ew.engine.resolver.Match;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

public class Server {
    final int WAITING_TIME = 20; // Seconds
    final Map<Long, Commander> commanderList = new HashMap<>();
    final Map<Long, Room> roomList = new HashMap<>();
    final List<Commander> waitingRoom = new ArrayList<>();
    SplittableRandom random = new SplittableRandom();
    long nextCommanderID = 1;
    long nextMatchID = 1;
    long nextControllerID = 1;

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

    // Okay just redo all of this

    /** Returns the ID of a room the commander has joined - 0 if no room has been joined. */
    public long joinGame(Commander joiningCommander) throws ExecutionException, InterruptedException {
        waitingRoom.add(joiningCommander);

        CompletableFuture<Long> joined = CompletableFuture.supplyAsync(
            () -> {
                try {
                    double x = 0;
                    while (x < WAITING_TIME) {
                        final long room = addToRoom(joiningCommander);
                        if (room != 0) {
                            return room;
                        }
                        Thread.sleep(10);
                        x += 0.01;
                    }
                } catch (InterruptedException ex) {
                    throw new RuntimeException(ex);
                }
                return 0L;
            }
        );

        final long room = joined.get();
        waitingRoom.remove(joiningCommander);
        if (room != 0) {
            return room;
        }
        return 0;
    }

    private long addToRoom(Commander toAdd) {
        for (Commander commander : waitingRoom) {
            if (toAdd.getPlayerID() != commander.getPlayerID()) {
                final long r = random.nextLong();
                roomList.put(r, new Room(new Match(nextMatchID, r,
                    nextControllerID++, toAdd, toAdd.getSavedDecks().get(toAdd.getSelectedDeck()),
                    nextControllerID++, commander, commander.getSavedDecks().get(commander.getSelectedDeck()))));
                return nextMatchID++;
            }
        }
        return 0;
    }
}
