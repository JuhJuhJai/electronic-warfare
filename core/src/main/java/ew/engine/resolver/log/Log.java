package ew.engine.resolver.log;

import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.cards.effects.EffectChangeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class Log {
    List<List<GameEvent>> log = new ArrayList<>();

    /**
     * Adds the given event to the FULL event list.
     * Simultaneous events are in the same list.
     */
    public void addEvent(List<GameEvent> event) {
        log.add(event);
    }

    public void addEvent(GameEvent event) {
        log.add(List.of(event));
    }

    public List<List<GameEvent>> getLog() {
        return log;
    }

    public List<List<GameEvent>> getLog(int turn) {
        return log.stream()
            .filter(e -> e.getFirst().getTurn() == turn)
            .toList();
    }

    /// Returns every event from the most recent phase in {@code this} log.
    public List<List<GameEvent>> currentPhase() {
        int i = log.size() - 1;
        while (i > 0) {
            Optional<ImmutableEffectChangeObject> change = log.get(i).getFirst().getChange();
            if (change.isPresent() && EffectChangeType.isBeginning(log.get(i).getFirst().getChange().get().getTypeInstance())) break;
            i--;
        }
        final List<List<GameEvent>> events = new ArrayList<>();
        while (i < log.size()) {
            events.add(log.get(i));
            i++;
        }
        return events;
    }
}
