package ew.engine.resolver.log;

import java.util.List;

public sealed interface EventInfo {
    List<Integer> info();

    // --- Terminal Values Info ---
    record FailedUse() implements EventInfo {
        private final static List<Integer> failure = List.of(1);
        public List<Integer> info() { return failure; }
    }

    // --- Event Info ---
    record None() implements EventInfo {
        private static final List<Integer> empty = List.of();
        public List<Integer> info() { return empty; }
    }

    record Anything(List<Integer> list) implements EventInfo {
        public List<Integer> info() { return list; }
    }

    record CounterNums(int originalNumOfCounter, int newNumOfCounter) implements EventInfo {
        public List<Integer> info() { return List.of(originalNumOfCounter, newNumOfCounter); }
    }

    record MaterialGain(int commanderOriginal, int commanderGain, int commanderNew) implements EventInfo {
        public List<Integer> info() { return List.of(commanderOriginal, commanderGain, commanderNew); }
    }
}
