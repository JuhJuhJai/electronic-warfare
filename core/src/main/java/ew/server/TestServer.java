package ew.server;

import ew.engine.resolver.MatchFormat;
import ew.playerData.Commander;

public class TestServer extends Server {
    final Commander spectator;

    public TestServer(Commander spectator) {
        commanderList.put(1L, Commander.random(1, random));
        commanderList.put(2L, Commander.random(2, random));
        this.spectator = spectator;
        joinGame(Commander.random(1, random));
        joinGame(Commander.random(2, random));
    }

    public long joinGame(Commander joiningCommander) throws IllegalStateException {
        if (waitingRoom.contains(joiningCommander)) throw new IllegalStateException("Commander " + joiningCommander + " is already in waiting list.");
        waitingRoom.add(joiningCommander);
        for (Commander commander : waitingRoom) {
            if (joiningCommander.getPlayerID() != commander.getPlayerID()) {
                TestRoom testRoom = new TestRoom(MatchFormat.STANDARD, nextMatchID, random.nextInt(), joiningCommander, commander);
                roomList.put(nextMatchID, testRoom);
                testRoom.addSpectator(spectator);
                waitingRoom.remove(joiningCommander);
                waitingRoom.remove(commander);
                return nextMatchID++;
            }
        }
        return -1;
    }

    public long createCommander(String name) {
        return -1;
    }
}
