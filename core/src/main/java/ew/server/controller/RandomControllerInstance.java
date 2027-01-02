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
        final List<T> choices = new ArrayList<>();
        if (choose(availableChoices, choices, new int[] { MAX_ATTEMPTS })) return choices;
        // There's no way to keep the choices unique, so they aren't.
        choices.clear();
        for (List<T> available : availableChoices) choices.add(available.get(random.nextInt(0, available.size())));
        return choices;
    }

    /// How many options are tried before giving up on keeping the choices unique.
    private static final int MAX_ATTEMPTS = 10_000;

    /// Chooses every choice after those in {@code choices}, only from options that keep them unique.
    /// If that leaves nothing for a later choice, then it goes back and chooses something else.
    /// @return whether every choice was chosen
    private <T extends Chooseable> boolean choose(List<List<T>> availableChoices, List<T> choices, int[] attempts) {
        if (choices.size() == availableChoices.size()) return true;
        final List<T> allowed = new ArrayList<>(availableChoices.get(choices.size()).stream().filter(option -> {
            final List<T> test = new ArrayList<>(choices);
            test.add(option);
            return Chooseable.isUnique(test);
        }).toList());
        while (!allowed.isEmpty() && attempts[0]-- > 0) {
            choices.add(allowed.remove(random.nextInt(0, allowed.size())));
            if (choose(availableChoices, choices, attempts)) return true;
            choices.removeLast();
        }
        return false;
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
