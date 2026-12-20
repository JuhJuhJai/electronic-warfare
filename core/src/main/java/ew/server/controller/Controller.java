package ew.server.controller;

import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;
import ew.server.WaitType;
import ew.server.room.Room;

import java.util.List;

/// Class for any arbitrary controller.
public interface Controller {
    Commander getCommander();
    Room getRoom();
    int getEffectTime();
    int getPhaseTime();
    WaitType getWaitType();
    FullGameStateView getView();

    void updateView(FullGameStateView view);
    void setMaxEffectTime(int effectTime);
    void setMaxPhaseTime(int phaseTime);

    List<List<? extends Chooseable>> getPossibleChoices();

    /// Used by the server to deliver choices to a controller.
    void deliverChoice(List<Integer> choice);

    /// Ends the choice being waited on, if any, as if it timed out. Used when the game ends during a choice.
    void abandonChoice();

    /// Given one type of choice, returns what is chosen.
    ///
    <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices);
}
