package ew.server.server;

import ew.engine.resolver.MatchFormat;
import ew.playerData.Commander;
import ew.server.controller.Chooseable;
import ew.server.controller.Controller;
import ew.server.room.PlayerRoom;
import ew.server.room.Room;
import tools.jackson.databind.ObjectMapper;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.*;

public class Server {
    final int MAX_WAITING_TIME = 20; // Seconds
    final Map<Long, Commander> commanderList = new HashMap<>();
    final Map<Long, Room> roomList = new HashMap<>();
    final Queue<Commander> waitingRoom = new ConcurrentLinkedQueue<>(); // Implement elo later
    final SecureRandom random = new SecureRandom();
    long nextCommanderID = 1;
    long nextMatchID = 1;
    static ObjectMapper mapper = new ObjectMapper();

    public Server() { }

    /**
     * Returns a List(GameChoice), a List(List(GameChoiceChange)), List(Integer), or null,
     * which denotes whether there's a change waiting for the given commanderID
     * in the given roomID.
     */
    public List<List<? extends Chooseable>> getNextChange(long roomID, Commander commander) throws IllegalArgumentException {
        final Controller controller = roomList.get(roomID).getController(commander);
        // Pretend these return pure information rather than java objects. I'll make a function later.
        if (controller.getPossibleChoices() != null) return controller.getPossibleChoices();
        return null;
    }

    /**
     * Sets the given room's controllerInstance connected to the commanderID's choice value
     * with the given List(Integer).
     */
    public void submitChoice(long roomID, Commander commander, List<Integer> choice) throws IllegalArgumentException {
        roomList.get(roomID).getController(commander).deliverChoice(choice);
    }

    public Commander getCommander(long commanderID) {
        return commanderList.get(commanderID);
    }

    public void addCommander(Commander commander) { commanderList.put(commander.getPlayerID(), commander); }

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
                    roomList.put(nextMatchID, new PlayerRoom(MatchFormat.STANDARD, nextMatchID, random.nextInt(), joiningCommander, commander));
                    waitingRoom.remove(joiningCommander);
                    waitingRoom.remove(commander);
                    return nextMatchID++;
                }
                else if (!waitingRoom.contains(joiningCommander)) {
                    for (Room room : roomList.values()) {
                        try {
                            room.getController(joiningCommander);
                            return room.getRoomID();
                        } catch (IllegalArgumentException ignored) {

                        }
                    }
                    return 0;
                }
            }
        }

        waitingRoom.remove(joiningCommander);
        return 0;
    }
}
