package ew.engine.resolver.info;

import ew.engine.board.LivingObject;

import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;

/** Class used to denote every bit of information needed to display effects. */
public sealed interface EventInfo {
    /// @return All given which are of type present in {@code this}, including {@code this}.
    default <T> List<T> allAs(Class<T> type) {
        List<T> found = new ArrayList<>();
        search(this, type, found);
        return found;
    }

    /// @param value the object being checked
    /// @param type the class to find
    /// @param found the list to add to when object matches with type
    private static <T> void search(Object value, Class<T> type, List<T> found) {
        if (type.isInstance(value)) {
            found.add(type.cast(value));
        } else if (value instanceof ChangeInfo i) {
            try {
                for (RecordComponent rc : i.getClass().getRecordComponents()) {
                    search(rc.getAccessor().invoke(i), type, found);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("Could not read: " + i.getClass().getSimpleName(), e);
            }
        } else if (value instanceof List<?> i) {
            for (Object o : i) {
                search(o, type, found);
            }
        }
    }

    /// @return The first class which is present in {@code this}, or is {@code this}.
    /// If nothing is found, returns {@code Optional.empty()}.
    default <T extends EventInfo> java.util.Optional<T> as(Class<T> type) {
        return searchFirst(this, type);
    }

    /// @param value the object being checked
    /// @param type the class to find
    private static <T extends EventInfo> java.util.Optional<T> searchFirst(Object value, Class<T> type) {
        if (type.isInstance(value)) {
            return java.util.Optional.of(type.cast(value));
        } else if (value instanceof ChangeInfo i) {
            try {
                for (RecordComponent rc : i.getClass().getRecordComponents()) {
                    java.util.Optional<T> found = searchFirst(rc.getAccessor().invoke(i), type);
                    if (found.isPresent()) return found;
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalArgumentException("Could not read: " + i.getClass().getSimpleName(), e);
            }
        } else if (value instanceof List<?> i) {
            for (Object o : i) {
                java.util.Optional<T> found = searchFirst(o, type);
                if (found.isPresent()) return found;
            }
        }
        return java.util.Optional.empty();
    }

    // --- Terminal Values Info ---
    record FailedUse() implements EventInfo { }

    record Not_Used() implements EventInfo { }

    record Pass() implements EventInfo { }

    // --- Event Info ---
    record None() implements EventInfo { }

    record CounterNums(int originalNumOfCounter, int newNumOfCounter) implements EventInfo { }

    record MaterialGain(int commanderOriginal, int commanderGain, int commanderNew) implements EventInfo { }

    record Target(LivingObject object) implements EventInfo { }

    record Targets(List<Target> targets) implements EventInfo { }

    record Strength(int strength) implements EventInfo { }
}
