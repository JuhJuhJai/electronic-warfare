package ew.server.room;

import ew.engine.board.state.GameResult;
import ew.engine.board.state.Phase;
import ew.engine.resolver.Engine;
import ew.server.controller.Chooseable;
import ew.engine.resolver.log.Log;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;
import ew.server.controller.Controller;

import java.util.List;

public interface Room {
    String toString();
    long getRoomID();
    long getSeed();
    Controller getController1();
    Controller getController2();
    FullGameStateView getSpectatorView();
    void updateSpectatorView(FullGameStateView newView);
    Engine getEngine();

    /// @return whether anything can look at the views of this room's match. If not, they aren't made, which is a large part of
    /// the time it takes to resolve a match. {@code false} should only be for matches that nobody is playing or watching.
    default boolean usesViews() { return true; }

    /// Returns whether GameResult is set.
    boolean isGameGoing();

    void setControllerMaxEffectTime(int seconds);
    void setControllerMaxPhaseTime(int seconds);

    /**
     * @return the controller that the Commander is associated with.
     * @throws IllegalArgumentException if the ID isn't associated with a controller in this room.
     */
    Controller getController(Commander check) throws IllegalArgumentException;

    /**
     * Returns every spectator in this room.
     */
    List<Commander> getSpectators();

    /** Starts the match. Afterward, this will let GameResult be set to something. */
    void start();

    /**
     * Adds a commander to a list of spectators, which lets them receive log events and gamestate updates.
     * @implNote Should not allow commanders already in the game to become spectators.
     * @return Whether the commander was successfully added.
     */
     boolean addSpectator(Commander joiningCommander);

    /**
     * @return Choices available to make for the given commander or null if no choices are available.
     * @throws IllegalArgumentException when the given Commander isn't a controller in the room.
     */
    List<List<? extends Chooseable>> getNextChoice(Commander option);

    /**
     * @param viewer determines which events in the log are visible.
     * @implNote The {@code Admin} commander sees every event.
     * @return The events in the log as Strings.
     */
    List<String> getLog(Commander viewer);

    /**
     * @return The view of the state as the given commander sees it.
     * @implNote The {@code Admin} commander sees the full state.
     */
    FullGameStateView getView(Commander viewer);

    /**
     * @return the Engine's log, as its object.
     * @apiNote Should only be used by the Engine to get the unconverted view.
     */
    Log getLog();

    /** @return the result of the match in this room, null if the game isn't finished. */
    List<GameResult> getGameResult();
}
