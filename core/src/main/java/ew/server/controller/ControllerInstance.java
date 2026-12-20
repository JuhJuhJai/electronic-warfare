package ew.server.controller;

import ew.engine.board.effectInstance.ImmutableEffectChangeInstance;
import ew.engine.cards.effects.SimultType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.Commander;
import ew.server.room.Room;
import ew.server.WaitType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.SynchronousQueue;
import java.util.concurrent.TimeUnit;

/** Class that saves future actions the commander will make. It is Match's only method of communication to commanders. */
public class ControllerInstance implements Controller {
    private final SynchronousQueue<List<Integer>> responses = new SynchronousQueue<>();
    /// Delivered by abandonChoice(). Checked by identity, so no real choice can be mistaken for it.
    private static final List<Integer> ABANDONED = Collections.unmodifiableList(new ArrayList<>());

    // Some choices may be sequential and unrelated, in which case the
    volatile List<List<? extends Chooseable>> nextChoice;
    WaitType waitType = WaitType.None;
    /// Set by the match for the length the controller can take during one effect choice
    int effectTime = 0;
    /// Set by the match for the length the controller can take during one entire phase
    int phaseTime = 0;
    final Commander commander;
    final Room room;
    FullGameStateView currentView = null;

    public ControllerInstance(Room room, Commander controller) {
        this.commander = controller;
        this.room = room;
    }

    public void setMaxEffectTime(int effectTime) { this.effectTime = effectTime; }
    public void setMaxPhaseTime(int phaseTime)   { this.phaseTime = phaseTime; }

    /** Server delivers the player's answer here. */
    public void deliverChoice(List<Integer> choice) {
        try {
            responses.put(choice); // hands off to the parked engine thread
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted delivering choice", e);
        }
    }

    /** Ends the choice the engine is waiting on, if it's waiting, as if it timed out. */
    public void abandonChoice() {
        responses.offer(ABANDONED); // Only succeeds if the engine thread is waiting
    }

    public Commander getCommander() { return commander; }
    public Room getRoom() { return room; }
    public int getEffectTime() { return effectTime; }
    public int getPhaseTime() { return phaseTime; }
    public WaitType getWaitType() { return waitType; }

    public FullGameStateView getView() { return currentView; }
    public void updateView(FullGameStateView view) { this.currentView = view; }

    /** Returns the options for the player's choice. Must only be used by the server and room. **/
    public List<List<? extends Chooseable>> getPossibleChoices() { return nextChoice; }

    public <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices) {
        if (availableChoices == null || availableChoices.isEmpty()) return List.of();
        List<T> changes = new ArrayList<>(Collections.nCopies(availableChoices.size(), null));

        // Add choices that don't need to be selected.
        // For every choice
        for (int i = 0; i < availableChoices.size(); i++) {
            // If there's no choice
            if (availableChoices.get(i).isEmpty()) {
                throw new IllegalArgumentException("Controller cannot choose choice that is empty.");
            }
            if (availableChoices.get(i).size() == 1 // If there's only one choice
            && switch(availableChoices.get(i).getFirst()) {
                case Chooseable.Num a -> true;
                case Chooseable.GameChoice a ->
                    // If it's not a pass change
                    !a.info().has(EventInfo.Pass.class);
                case Chooseable.GameChoiceChange a ->
                    // If it's not a target change
                    a.change().getTypeInstance().getSimultType() != SimultType.Target;
            })
                changes.set(i, availableChoices.get(i).getFirst()); // Save the choice
        }

        // Get choices that need to be selected
        List<List<? extends Chooseable>> neededChoices = new ArrayList<>(2); // Probably not more than 2 sequential choices
        for (int i = 0; i < changes.size(); i++) {
            // Set needed choices for each choice that still needs to be selected
            if (changes.get(i) == null) neededChoices.add(availableChoices.get(i));
        }

        // Set where the server sees the choice
        this.waitType = switch (availableChoices.getFirst().getFirst()) {
            case Chooseable.Num a -> WaitType.Number;
            case Chooseable.GameChoice a -> WaitType.Choice;
            case Chooseable.GameChoiceChange a -> WaitType.ChangeChoice;
        };
        this.nextChoice = neededChoices;
        // Get the response of choices
        final List<Integer> response = awaitResponse();

        // With the selected choices, add them to changes, skipping those that have already been chosen
        int nextChange = 0;
        for (int i = 0; i < changes.size(); i++) {
            if (changes.get(i) == null) {
                if (nextChoice.get(nextChange).size() > response.get(nextChange))
                    throw new RuntimeException("ID " + response.get(nextChange) + " is out of bounds for " + nextChoice.get(nextChange));
                // Add the index of the response.
                if (type.isInstance(nextChoice.get(response.get(nextChange)).get(i))) {
                    changes.set(i, type.cast(nextChoice.get(nextChange).get(response.get(nextChange))));
                }
                else throw new RuntimeException("Cannot cast " + nextChoice.get(response.get(nextChange)).get(i) + " to " + type);
                ++nextChange;
            }
        }
        // Reset back to normal state
        this.nextChoice = null;
        this.waitType = WaitType.None;
        // Return changes
        return changes;
    }

    /** Waits until server delivers a response, which was given to them by the player. */
    private List<Integer> awaitResponse() {
        try {
            List<Integer> r = responses.poll(effectTime * 1000L, TimeUnit.MILLISECONDS);
            return (r != null && r != ABANDONED) ? r : handleTimeout();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted awaiting player choice", e);
        }
    }

    /** If a player times out, they choose "Pass", if available, and if not, then they return a failed choice. */
    private List<Integer> handleTimeout() {
        if (nextChoice.isEmpty() || nextChoice.getFirst().isEmpty()) throw new IllegalArgumentException("Cannot choose from empty choice.");
        switch (nextChoice.getFirst().getFirst()) {
            case Chooseable.Num a -> {
                List<Integer> choices = new ArrayList<>();
                for (List<?> b : nextChoice) {
                    choices.add((int) Math.round((Math.random() * (b.size()-1))));
                }
                return choices;
            }
            case Chooseable.GameChoice a -> {
                List<Integer> choices = new ArrayList<>();
                for (int i = 0; i < nextChoice.size(); i++) {
                    if (!nextChoice.get(i).isEmpty()) {
                        boolean found = false;
                        // Attempt to find a pass choice
                        for (int b = 0; b < nextChoice.get(i).size(); b++) {
                            if (nextChoice.get(i).get(b) instanceof Chooseable.GameChoiceChange c
                            && c.info().has(EventInfo.Pass.class)) {
                                choices.add(b);
                                found = true;
                                break;
                            }
                        }
                        // Otherwise make it a failed use
                        if (!found) {
                            nextChoice.set(i, List.of(Chooseable.GameChoice.FAILED_USE()));
                            choices.add(0);
                        }
                    }
                }
                return choices;
            }
            // Changes cannot be passed.
            case Chooseable.GameChoiceChange a -> {
                nextChoice = List.of(List.of(new Chooseable.GameChoiceChange(new ImmutableEffectChangeInstance(a.change()),
                    ChangeInfo.AndInfo(ChangeInfo.FailedUse(), a.info()))));
                return List.of(0);
            }
            default -> throw new IllegalArgumentException("How did we get here?");
        }
    }
}
