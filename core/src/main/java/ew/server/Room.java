package ew.server;

import ew.engine.board.state.GameResult;
import ew.engine.resolver.Engine;
import ew.engine.resolver.log.Log;
import ew.engine.resolver.log.GameChoice;
import ew.engine.resolver.log.GameChoiceChange;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;

import java.util.List;

public interface Room {
    String toString();
    long getRoomID();
    long getSeed();
    ControllerInstance getController1();
    ControllerInstance getController2();

    /**
     * @return the controller that the ID is associated with.
     * @throws IllegalArgumentException if the ID isn't associated with a controller in this room.
     */
    ControllerInstance getController(long ID) throws IllegalArgumentException;

    /**
     * Returns every spectator in this room.
     */
    List<Commander> getSpectators();

    /** Starts the match. Will eventually set GameResult to something. */
    void start();

    /** Adds a commander to a list of spectators, who can receive log events and gamestate updates. Returns whether a commander was successfully added. */
    boolean addSpectator(Commander joiningCommander);

    /**
     * Given a commander, get the current choices available for that commander to make.
     * Throws IllegalArgumentException when the commanderID doesn't match to a commander.
     * @return null if no choices are available.
     */
    List<GameChoice> getNextEffect(long commanderID);

    /**
     * Given a commander, get the current choices available for that commander to make.
     * Throws IllegalArgumentException when the commanderID doesn't match to a commander.
     * @return null if no choices are available.
     */
    List<List<GameChoiceChange>> getNextChange(long commanderID);

    /**
     * Given a commander, get the current numbers available for that commander to choose.
     * Throws IllegalArgumentException when the commanderID doesn't match to a commander.
     * @return null if no choices are available.
     */
    List<Integer> getNextNumber(long commanderID);

    /**
     *
     * @param commanderID the ID of the log side to get
     * @return
     */
    List<String> getLog(long commanderID);

    FullGameStateView getView(long commanderID);

    /**
     * @return the Engine's log.
     */
    Log getLog();

    /** @return the result of the match in this room, null if the game isn't finished. */
    List<GameResult> getGameResult();
}
