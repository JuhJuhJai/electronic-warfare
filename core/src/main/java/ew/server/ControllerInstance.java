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
    List<Integer> nextNumber;
    List<GameChoice> nextChoice;
    List<List<GameChoiceChange>> nextChangeChoice; // Some choices require sequential choices, which aren't related to previous choices.
    volatile List<Integer> choice;
    double time = 0;
    final Commander commander;
    final Room room;

    public void setTime(double time) { this.time = time; }
    public void setChoice(List<Integer> choice) { this.choice = choice; }

    public Commander getCommander() { return commander; }
    public Room getRoom() { return room; }
    public double getTime() { return time; }
    public List<Integer> getNextNumber() { return nextNumber; }
    public List<GameChoice> getNextChoice() { return nextChoice; }
    public List<List<GameChoiceChange>> getNextChange() { return nextChangeChoice; }

    public ControllerInstance(Room room, Commander controller) {
        this.commander = controller;
        this.room = room;
    }

    /** Adds available choices to this NextChoice list, then waits for the Server to check its nextChoice and set its choice integer. May only choose 1 choice. */
    public GameChoice addChoice(List<GameChoice> availableChoices) {
        this.nextChoice = availableChoices;
        while (choice == null) {
            Thread.onSpinWait();
        }
        final GameChoice chosen = nextChoice.get(choice.get(0));
        nextChoice = null;
        choice = null;
        return chosen;
    }

    /** Adds available choiceChange to this NextChoice list, then waits for the Server to check its nextChangeChoice and set its choice integer. */
    public List<GameChoiceChange> addEffectChoice(List<List<GameChoiceChange>> availableChoices) {
        this.nextChangeChoice = availableChoices;
        while (choice == null) {
            Thread.onSpinWait();
        }
        final List<GameChoiceChange> chosen = new ArrayList<>();
        for (int i = 0; i < availableChoices.size(); i++) {
            chosen.add(nextChangeChoice.get(i).get(choice.get(i)));
        }
        nextChangeChoice = null;
        choice = null;
        return chosen;
    }

    /** Adds available Integer to this nextNumber list, then waits for the Server to check its nextNumber and set its choice integer. May only choose 1 number. */
    public int addNumChoice(List<Integer> numbers) {
        this.nextNumber = numbers;
        while (choice == null) {
            Thread.onSpinWait();
        }
        final int chosen = nextNumber.get(choice.get(0));
        nextNumber = null;
        choice = null;
        return chosen;
    }
}
