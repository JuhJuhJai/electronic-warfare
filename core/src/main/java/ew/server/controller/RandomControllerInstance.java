package ew.server.controller;

import ew.playerData.Commander;
import ew.server.WaitType;
import ew.server.room.Room;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

public class RandomControllerInstance implements Controller {
    final RandomGenerator random;
    final Commander commander;
    final Room room;

    WaitType waitType = WaitType.None;
    int effectTime = 0; // Set by the match for the length the controller can take on one specific effect
    int phaseTime = 0; // Set by the match for the length the controller can take during one entire phase

    public void setMaxEffectTime(int effectTime) { this.effectTime = effectTime; }
    public void setMaxPhaseTime(int phaseTime)   { this.phaseTime = phaseTime; }

    /// Returns nothing on a RandomControllerInstance.
    public List<List<? extends Chooseable>> getPossibleChoices() { return List.of(); }
    /// Does nothing on a RandomControllerInstance.
    public void deliverChoice(List<Integer> a) { }

    public <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices) {
        List<T> choices = new ArrayList<>();
        for (List<T> available : availableChoices) {
            choices.add(available.get(random.nextInt(0, available.size())));
        }
        return choices;
    }

    public RandomControllerInstance(ControllerInstance from, RandomGenerator random) {
        this.commander = from.getCommander();
        this.room = from.getRoom();
        this.random = random;
    }

    public RandomControllerInstance(Room from, Commander commander, RandomGenerator random) {
        this.commander = commander;
        this.room = from;
        this.random = random;
    }

    /** Cannot set choice of random. */
    public void setChoice(List<Chooseable> choice) { }

    public Commander getCommander() { return commander; }
    public Room getRoom() { return room; }
    public int getEffectTime() { return effectTime; }
    public int getPhaseTime() { return phaseTime; }
    public WaitType getWaitType() { return waitType; }


}
