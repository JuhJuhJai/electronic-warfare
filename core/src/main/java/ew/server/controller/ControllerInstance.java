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
    /// Set by the match for the length the controller can take during one entire phase. If this passes, then a commander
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

    /**
     * Each list in {@code availableChoices} is one choice to make, and holds the options for that choice.
     * For GameChoice and GameChoiceChange, the choices can't share an answer (see {@link Chooseable#uniquenessKey()}).
     * A response that breaks that, or is out of bounds, is ignored, and the player can answer again until their time runs out.
     */
    public <T extends Chooseable> List<T> setChoice(Class<T> type, List<List<T>> availableChoices) {
        if (availableChoices == null || availableChoices.isEmpty()) return List.of();
        final List<T> changes = new ArrayList<>(Collections.nCopies(availableChoices.size(), null));

        // Add choices that don't need to be selected.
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
                    a.change() == null || a.change().getTypeInstance().getSimultType() != SimultType.Target;
            })
                changes.set(i, availableChoices.get(i).getFirst()); // Save the choice
        }

        // The choices that still need to be selected
        final List<Integer> needed = new ArrayList<>();
        for (int i = 0; i < changes.size(); i++) if (changes.get(i) == null) needed.add(i);
        if (needed.isEmpty()) return changes;

        // Set where the server sees the choice
        this.waitType = switch (availableChoices.getFirst().getFirst()) {
            case Chooseable.Num a -> WaitType.Number;
            case Chooseable.GameChoice a -> WaitType.Choice;
            case Chooseable.GameChoiceChange a -> WaitType.ChangeChoice;
        };
        this.nextChoice = needed.stream().<List<? extends Chooseable>>map(availableChoices::get).toList();

        final long deadline = System.nanoTime() + effectTime * 1_000_000_000L;
        List<T> selected = null;
        while (selected == null) {
            final List<Integer> response = awaitResponse(deadline);
            // Timed out, or the game ended
            if (response == null) selected = timeoutChoices(type, needed.stream().map(availableChoices::get).toList(), changes);
            // A valid response. Otherwise, it's ignored and the player answers again.
            else selected = toSelection(response, needed.stream().map(availableChoices::get).toList(), changes);
        }
        for (int n = 0; n < needed.size(); n++) changes.set(needed.get(n), selected.get(n));

        // Reset back to normal state
        this.nextChoice = null;
        this.waitType = WaitType.None;
        return changes;
    }

    /// @return what each index in {@code response} selects, or null if the response isn't valid:
    /// the wrong number of answers, an answer out of bounds, or an answer that isn't unique.
    private static <T extends Chooseable> List<T> toSelection(List<Integer> response, List<List<T>> needed, List<T> alreadyChosen) {
        if (response.size() != needed.size()) return null;
        final List<T> selected = new ArrayList<>(needed.size());
        for (int n = 0; n < needed.size(); n++) {
            final int index = response.get(n);
            if (index < 0 || index >= needed.get(n).size()) return null;
            selected.add(needed.get(n).get(index));
        }
        final List<T> all = new ArrayList<>(selected);
        alreadyChosen.stream().filter(java.util.Objects::nonNull).forEach(all::add);
        return Chooseable.isUnique(all) ? selected : null;
    }

    /** Waits until the server delivers a response, which was given to them by the player. Returns null if time runs out. */
    private List<Integer> awaitResponse(long deadline) {
        try {
            final long remaining = deadline - System.nanoTime();
            if (remaining <= 0) return null;
            List<Integer> r = responses.poll(remaining, TimeUnit.NANOSECONDS);
            return (r != null && r != ABANDONED) ? r : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RuntimeException("Interrupted awaiting player choice", e);
        }
    }

    /**
     * When a player times out, each choice they still had to make is chosen for them:
     * a number is random, a GameChoice is "Pass" if available, and otherwise each choice is a failed use.
     */
    private <T extends Chooseable> List<T> timeoutChoices(Class<T> type, List<List<T>> needed, List<T> alreadyChosen) {
        final List<T> chosen = new ArrayList<>(needed.size());
        for (List<T> options : needed) {
            final Chooseable choice = switch (options.getFirst()) {
                // This is Math.random() since a timeout should not affect the random of the engine
                case Chooseable.Num a -> options.get((int) (Math.random() * options.size()));
                case Chooseable.GameChoice a -> options.stream()
                    .filter(o -> o instanceof Chooseable.GameChoice g && g.info().has(EventInfo.Pass.class))
                    .findFirst().map(o -> (Chooseable) o)
                    .orElse(Chooseable.GameChoice.FAILED_USE());
                // Changes cannot be passed.
                case Chooseable.GameChoiceChange a -> new Chooseable.GameChoiceChange(
                    a.change() == null ? null : new ImmutableEffectChangeInstance(a.change()),
                    ChangeInfo.AndInfo(ChangeInfo.FailedUse(), a.info()));
            };
            chosen.add(type.cast(choice));
        }
        return chosen;
    }
}
