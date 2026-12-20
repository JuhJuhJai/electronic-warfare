package ew.server.controller;

import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;
import ew.server.WaitType;
import ew.server.room.Room;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

public class RandomControllerInstance implements Controller {
    final RandomGenerator random;
    final Commander commander;
    final Room room;
    FullGameStateView currentView = null;

    final WaitType waitType = WaitType.None;
    int effectTime = 0; // Set by the match for the length the controller can take on one specific change
    int phaseTime = 0; // Set by the match for the length the controller can take during one entire phase

    public void setMaxEffectTime(int effectTime) { this.effectTime = effectTime; }
    public void setMaxPhaseTime(int phaseTime)   { this.phaseTime = phaseTime; }

    public FullGameStateView getView() { return currentView; }
    public void updateView(FullGameStateView view) { this.currentView = view; }


    /// Returns nothing on a RandomControllerInstance.
    public List<List<? extends Chooseable>> getPossibleChoices() { return List.of(); }
    /// Does nothing on a RandomControllerInstance.
    public void deliverChoice(List<Integer> a) { }
    public void abandonChoice() { }

    public <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices) {
        List<T> choices = new ArrayList<>();
        for (List<T> available : availableChoices) {
            // Only options that keep the choices unique, unless there are none.
            final List<T> allowed = available.stream().filter(option -> {
                final List<T> test = new ArrayList<>(choices);
                test.add(option);
                return Chooseable.isUnique(test);
            }).toList();
            final List<T> from = allowed.isEmpty() ? available : allowed;
            choices.add(from.get(random.nextInt(0, from.size())));
        }
        return choices;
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
