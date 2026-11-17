package ew.server.controller;

import ew.playerData.Commander;
import ew.server.WaitType;
import ew.server.room.Room;

import java.util.List;

/// Class for any arbitrary controller.
public interface Controller {
    public Commander getCommander();
    public Room getRoom();
    public int getEffectTime();
    public int getPhaseTime();
    public WaitType getWaitType();

    void setMaxEffectTime(int effectTime);
    void setMaxPhaseTime(int phaseTime);

    List<List<? extends Chooseable>> getPossibleChoices();

    /// Used by the server to deliver choices to a controller.
    public void deliverChoice(List<Integer> choice);

    /// Given one type of choice, returns what is chosen.
    ///
    <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices);
}
