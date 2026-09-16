package ew.server;

import ew.engine.resolver.GameChoice;
import ew.engine.resolver.GameChoiceChange;
import ew.playerData.Commander;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** Class that saves future actions the commander will make. It is Match's only method of communication to commanders. */
public class ControllerInstance {
    private final SynchronousQueue<List<Integer>> responses = new SynchronousQueue<>();

    volatile List<Integer> nextNumber;
    volatile List<GameChoice> nextChoice;
    volatile List<List<GameChoiceChange>> nextChangeChoice; // Some individual changes require multiple choices, which aren't related to previous choices.
    WaitType waitType = WaitType.None;
    int maxTime = 0;
    final Commander commander;
    final Room room;

    public void setMaxTime(int maxTime) { this.maxTime = maxTime; }
    /** Server delivers the player's answer here. */
    public void setChoice(List<Integer> choice) {
        try {
            responses.put(choice); // hands off to the parked engine thread
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted delivering choice", e);
        }
    }

    public Commander getCommander() { return commander; }
    public Room getRoom() { return room; }
    public int getMaxTime() { return maxTime; }
    public WaitType getWaitType() { return waitType; }
    public List<Integer> getNextNumber() { return nextNumber; }
    public List<GameChoice> getNextChoice() { return nextChoice; }
    public List<List<GameChoiceChange>> getNextChange() { return nextChangeChoice; }

    public ControllerInstance(Room room, Commander controller) {
        this.commander = controller;
        this.room = room;
    }

    public GameChoice addChoice(List<GameChoice> availableChoices) {
        this.nextChoice = availableChoices;
        this.waitType = WaitType.Choice;
        final List<Integer> response = awaitResponse();

        this.nextChoice = null;
        this.waitType = WaitType.None;
        return availableChoices.get(response.get(0));
    }

    public int addNumChoice(List<Integer> numbers) {
        this.nextNumber = numbers;
        this.waitType = WaitType.Number;
        final List<Integer> response = awaitResponse();

        this.nextNumber = null;
        this.waitType = WaitType.None;
        return numbers.get(response.get(0));
    }

    /** From a given List(List(GameChoiceChange)), where the first list is
     * the number of choices to be made, and the second list is the different
     * available choices, returns a List of every choice made.
     */
    public List<GameChoiceChange> addChangeChoice(List<List<GameChoiceChange>> availableChoices) {
        this.waitType = WaitType.ChangeChoice;
        GameChoiceChange[] changes = new GameChoiceChange[availableChoices.size()];
        // Add choices that don't need to be selected.
        for (int i = 0; i < availableChoices.size(); i++) {
            if (availableChoices.get(i).size() == 1
                && availableChoices.get(i).get(0).getChange().getType().getSimultNum() != 2) // Target
                changes[i] = availableChoices.get(i).get(0);
        }

        // Get choices that need to be selected
        List<List<GameChoiceChange>> neededChoices = new ArrayList<>();
        for (int i = 0; i < changes.length; i++) {
            if (changes[i] == null) neededChoices.add(availableChoices.get(i));
        }

        this.nextChangeChoice = neededChoices;
        final List<Integer> response = awaitResponse();

        // With the selected choices, add them back to changes
        int nextChange = 0;
        for (int i = 0; i < changes.length; i++) {
            if (changes[i] == null) {
                changes[i] = nextChangeChoice.get(nextChange).get(response.get(nextChange));
                ++nextChange;
            }
        }

        this.nextChangeChoice = null;
        this.waitType = WaitType.None;
        return List.of(changes);
    }

    /** Waits until server delivers a response. */
    private List<Integer> awaitResponse() {
        try {
            List<Integer> r = responses.poll(maxTime * 1000L, TimeUnit.MILLISECONDS);
            return (r != null) ? r : handleTimeout();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted awaiting player choice", e);
        }
    }

    /** If a player times out, they choose "Pass", if available, and if not, then they choose a random choice. */
    private List<Integer> handleTimeout() {
        switch (this.waitType) {
            case None -> throw new IllegalArgumentException("How did we get here?");
            case Number -> {
                return List.of(Math.toIntExact((Math.round(Math.random() * (nextNumber.size()-1)))));
            }
            case Choice -> {
                for (GameChoice choice : nextChoice) {

                }
            }
            case ChangeChoice -> {

            }
        }
    }
}
