package ew.server.room;

import ew.engine.board.SideID;
import ew.engine.board.state.GameResult;
import ew.engine.resolver.Engine;
import ew.engine.resolver.MatchFormat;
import ew.server.controller.Chooseable;
import ew.engine.resolver.log.Log;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;
import ew.server.controller.Controller;
import ew.server.controller.ControllerInstance;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

/** Stores one match and the commanders who control it, whose details can be read by the server. */
public final class PlayerRoom implements Room {
    final long roomID;
    final long seed;
    public final Engine engine;
    final Log log = new Log();
    final MatchFormat format;
    boolean gameGoing = false;
    volatile List<GameResult> result = null;
    FullGameStateView spectatorView = null;

    final Controller controller1;
    final Controller controller2;
    final List<Commander> spectators = new ArrayList<>();

    public String toString() { return format + " room with match between " + controller1.getCommander() + " and " + controller2.getCommander(); }

    public PlayerRoom(MatchFormat format, long roomID, int seed, Commander one, Commander two) {
        this.format = format;
        this.roomID = roomID;
        this.seed = seed;
        RandomGenerator random = new Random(seed);
        if (random.nextInt(1, 2) == 1) {
            controller1 = new ControllerInstance(this, one);
            controller2 = new ControllerInstance(this, two);
        }
        else {
            controller1 = new ControllerInstance(this, two);
            controller2 = new ControllerInstance(this, one);
        }
        this.engine = new Engine(this, roomID, format, random,
            one, one.getSavedDecks().get(one.getSelectedDeck()),
            two, two.getSavedDecks().get(two.getSelectedDeck()));
    }

    public void start() {
        gameGoing = true;
        result = engine.start();

        // After the game concludes and result is set
        gameGoing = false;
        spectatorView = engine.getGameView(SideID.OMNI);
    }
    public boolean isGameGoing() { return gameGoing; }
    public long getRoomID() { return roomID; }
    public long getSeed() { return seed; }
    public Controller getController1() { return controller1; }
    public Controller getController2() { return controller2; }
    public Controller getController(Commander commander) {
        final long commanderID = commander.getPlayerID();
        if (controller1.getCommander().getPlayerID() == commanderID) return controller1;
        if (controller2.getCommander().getPlayerID() == commanderID) return controller2;
        throw new IllegalArgumentException("No available controller in " + this + " has an ID of " + commanderID);
    }
    public FullGameStateView getSpectatorView() { return spectatorView; }
    public void updateSpectatorView(FullGameStateView newView) { this.spectatorView = newView; }
    public Engine getEngine() { return engine; }
    public List<Commander> getSpectators() { return spectators; }
    public Log getLog() { return log; }
    public List<GameResult> getGameResult() { return result; }
    public void setControllerMaxEffectTime(int seconds) { controller1.setMaxEffectTime(seconds); controller2.setMaxEffectTime(seconds); }
    public void setControllerMaxPhaseTime(int seconds) { controller1.setMaxPhaseTime(seconds); controller2.setMaxPhaseTime(seconds); }

    public boolean addSpectator(Commander joiningCommander) {
        if (Stream.of(controller1, controller2).map(Controller::getCommander).anyMatch(c -> c == joiningCommander)) return false;
        spectators.add(joiningCommander);
        return true;
    }

    public List<List<? extends Chooseable>> getNextChoice(Commander commander) {
        final long commanderID = commander.getPlayerID();
        if (controller1.getCommander().getPlayerID() == commanderID) return controller1.getPossibleChoices();
        if (controller2.getCommander().getPlayerID() == commanderID) return controller2.getPossibleChoices();
        throw new IllegalArgumentException(commanderID + " isn't a controller in " + this);
    }

    public List<String> getLog(Commander commander) {
        final long commanderID = commander.getPlayerID();
        if (controller1.getCommander().getPlayerID() == commanderID) {
            return log.getLog().stream()
                .flatMap(List::stream)
                .map(g -> {
                    if (g.getPlayer1Vis()) return g.toVisibleString();
                    else return g.toHiddenString();
                })
                .toList();
        }
        if (controller2.getCommander().getPlayerID() == commanderID) {
            return log.getLog().stream()
                .flatMap(List::stream)
                .map(g -> {
                    if (g.getPlayer2Vis()) return g.toVisibleString();
                    else return g.toHiddenString();
                })
                .toList();
        }
        if (spectators.stream().map(Commander::getPlayerID).anyMatch(c -> c == commanderID)) {
            return log.getLog().stream()
                .flatMap(List::stream)
                .map(g -> {
                    if (g.getPlayer1Vis() || g.getPlayer2Vis())
                        return g.toVisibleString();
                    return g.toHiddenString();
                })
                .toList();
        }
        throw new IllegalArgumentException("Given commanderID (" + commanderID + ") isn't in this room.");
    }
    public FullGameStateView getView(Commander commander) {
        final long commanderID = commander.getPlayerID();
        if (controller1.getCommander().getPlayerID() == commanderID) return engine.getGameView(SideID.ONE);
        if (controller2.getCommander().getPlayerID() == commanderID) return engine.getGameView(SideID.TWO);
        if (spectators.stream().map(Commander::getPlayerID).anyMatch(c -> c == commanderID))
            return engine.getGameView(SideID.NEUTRAL);
        throw new IllegalArgumentException("Given commanderID (" + commanderID + ") isn't in this room.");
    }
}
