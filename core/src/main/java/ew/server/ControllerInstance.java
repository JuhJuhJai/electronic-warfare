package ew.server;

import ew.engine.resolver.GameChoice;
import ew.engine.resolver.GameChoiceChange;
import ew.playerData.Commander;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;
import java.util.concurrent.CompletableFuture;
import java.util.random.RandomGenerator;

/** Class that saves future actions the commander will make. It is Match's only method of communication to commanders. */
public class ControllerInstance {
    List<GameChoice> nextChoice;
    List<GameChoiceChange> nextChangeChoice;
    volatile Integer choice;
    double time = 0;
    final Commander commander;
    final Room room;

    public void setTime(double time) { this.time = time; }

    public Commander getCommander() { return commander; }
    public Room getRoom() { return room; }
    public double getTime() { return time; }
    public List<GameChoice> getNextChoice() { return nextChoice; }
    public List<GameChoiceChange> getNextChange() { return nextChangeChoice; }

    public ControllerInstance(Room room, Commander controller) {
        this.commander = controller;
        this.room = room;
    }

    /** Adds available choices to this NextChoice list, then waits for the Server to check its nextChoice and set its choice integer. */
    public GameChoice addChoice(List<GameChoice> availableChoices) {
        nextChoice = availableChoices;
        while (choice == null) {
            Thread.onSpinWait();
        }
        final GameChoice chosen = availableChoices.get(choice);
        nextChoice = null;
        choice = null;
        return chosen;
    }

    /** Adds available choiceChange to this NextChoice list, then waits for the Server to check its nextChangeChoice and set its choice integer. */
    public GameChoiceChange addEffectChoice(List<GameChoiceChange> availableChoices) {
        nextChangeChoice = availableChoices;
        while (choice == null) {
            Thread.onSpinWait();
        }
        final GameChoiceChange chosen = availableChoices.get(choice);
        nextChangeChoice = null;
        choice = null;
        return chosen;
    }

    /** Just returns a random num for now. */
    public int getNum(int min, int max) {
        Random random = new Random((int) (Math.random() * 100));
        return random.nextInt(min, max);
    }
}
