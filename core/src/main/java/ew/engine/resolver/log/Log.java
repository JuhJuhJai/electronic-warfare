package ew.engine.resolver.log;

import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.board.SideID;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.resolver.view.View;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class Log {
    List<List<GameEvent>> log = new ArrayList<>();

    /// The views of the log for each side, made incrementally: each event is only made into a view once.
    private final Map<SideID, List<List<View.GameEventView>>> views = new EnumMap<>(SideID.class);
    /// The size of each list of simultaneous events when its view was made, so a list added to after being logged is made again.
    private final Map<SideID, List<Integer>> viewedSizes = new EnumMap<>(SideID.class);

    /// @return Every event in the log, as seen by {@code sideFor}. Only events not seen before are made into views.
    public synchronized List<List<View.GameEventView>> getViews(SideID sideFor) {
        final List<List<View.GameEventView>> cached = views.computeIfAbsent(sideFor, s -> new ArrayList<>());
        final List<Integer> sizes = viewedSizes.computeIfAbsent(sideFor, s -> new ArrayList<>());
        for (int i = 0; i < log.size(); i++) {
            final List<GameEvent> simultaneous = log.get(i);
            if (i < cached.size()) {
                if (sizes.get(i) == simultaneous.size()) continue;
                cached.set(i, toViews(simultaneous, sideFor));
                sizes.set(i, simultaneous.size());
            } else {
                cached.add(toViews(simultaneous, sideFor));
                sizes.add(simultaneous.size());
            }
        }
        // A copy, since the views given out shouldn't change as the log grows.
        return List.copyOf(cached);
    }

    private static List<View.GameEventView> toViews(List<GameEvent> simultaneous, SideID sideFor) {
        return simultaneous.stream().map(e -> new View.GameEventView(e, View.isEventVisible(sideFor, e))).toList();
    }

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
            i--;
            if (change.isPresent()
                && EffectChangeType.isBeginning(change.get().getTypeInstance())
            ) break;
        }
        final List<List<GameEvent>> events = new ArrayList<>();
        while (i < log.size()) {
            events.add(log.get(i));
            i++;
        }
        return events;
    }
}
