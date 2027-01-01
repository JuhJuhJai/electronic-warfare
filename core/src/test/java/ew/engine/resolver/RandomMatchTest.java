package ew.engine.resolver;

import ew.engine.board.state.GameResult;
import ew.engine.resolver.log.Log;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.*;
import ew.server.controller.Chooseable;
import ew.server.controller.Controller;
import ew.server.controller.RandomControllerInstance;
import ew.server.room.Room;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/// Whole matches between two random controllers, which only pass if the engine never throws.
public class RandomMatchTest {
    /// A room with two random controllers and nothing else.
    public static final class RandomRoom implements Room {
        final long seed;
        final Commander one, two;
        final Controller controller1, controller2;
        final Engine engine;
        final Log log = new Log();
        List<GameResult> result;

        /// Whether to make the views, which takes longer. Nothing looks at them, but making them could still throw.
        final boolean usesViews;

        public RandomRoom(long seed) { this(seed, false); }

        public RandomRoom(long seed, boolean usesViews) {
            this.seed = seed;
            this.usesViews = usesViews;
            final Random random = new Random(seed);
            one = Commander.random("One", random);
            two = Commander.random("Two", random);
            controller1 = new RandomControllerInstance(this, one, new Random(seed + 1));
            controller2 = new RandomControllerInstance(this, two, new Random(seed + 2));
            engine = new Engine(this, seed, MatchFormat.STANDARD, random,
                one, one.getCurrentDeck(),
                two, two.getCurrentDeck());
        }

        public long getRoomID() { return seed; }
        public long getSeed() { return seed; }
        public Controller getController1() { return controller1; }
        public Controller getController2() { return controller2; }
        public FullGameStateView getSpectatorView() { return null; }
        public void updateSpectatorView(FullGameStateView newView) { }
        public Engine getEngine() { return engine; }
        public boolean usesViews() { return usesViews; }
        public boolean isGameGoing() { return result == null; }
        public void setControllerMaxEffectTime(int seconds) { }
        public void setControllerMaxPhaseTime(int seconds) { }
        public Controller getController(Commander check) {
            if (check.equals(one)) return controller1;
            if (check.equals(two)) return controller2;
            throw new IllegalArgumentException(check + " isn't in this room.");
        }
        public List<Commander> getSpectators() { return List.of(); }
        public void start() { result = engine.start(); }
        public boolean addSpectator(Commander joiningCommander) { return false; }
        public List<List<? extends Chooseable>> getNextChoice(Commander option) { return null; }
        public List<String> getLog(Commander viewer) { return List.of(); }
        public FullGameStateView getView(Commander viewer) { return null; }
        public Log getLog() { return log; }
        public List<GameResult> getGameResult() { return result; }
    }

    @Test
    public void randomMatches_finish() {
        final int minSeed = 1;
        final int maxSeed = 6;
        final int maxThreads = 4;

        try (ExecutorService executor = Executors.newFixedThreadPool(maxThreads)) {
            System.out.print("Testing seeds...\n");

            List<Future<String>> matches = new ArrayList<>(maxSeed);

            for (int i = minSeed; i <= maxSeed; i++) {
                final int seed = i;
                Callable<String> seedResolve = () -> {
                    final RandomRoom room = new RandomRoom(seed);

                    try {
                        room.start();
                        assertFalse(room.isGameGoing());
                    } catch (RuntimeException e) {
                        return "Fail: Seed " + seed + " threw on turn " +
                            room.engine.state.turn + " " +
                            room.engine.state.mainTimingPoint + " " +
                            room.engine.state.subTimingPoint +
                            " (" + e + ")\n";
                    }
                    return "Pass: Seed " + seed + " finished on " + room.engine.state.turn + " " +
                        room.engine.state.mainTimingPoint + " with " + room.result + "\n";
                };

                matches.add(executor.submit(seedResolve));
            }

            List<Integer> fails = new ArrayList<Integer>();
            for (int i = 0; i < matches.size(); i++) {
                String result = matches.get(i).get();
                if (result.startsWith("Fail")) fails.add(i + minSeed);
                System.out.print(" " + result);
            }
            if (!fails.isEmpty()) throw new AssertionError("Seeds failed: " + fails);
        } catch (ExecutionException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    @Test
    /// Has the same result as {@link RandomMatchTest#randomMatches_finish()} for the given seed.
    public void specificMatch_finish() {
        final int seed = 9;
        final RandomRoom room = new RandomRoom(seed, true);
        try {
            System.out.print(seed + ": ");
            room.start();
            assertFalse(room.isGameGoing());
            System.out.print("Pass: Seed " + seed + " finished on " + room.engine.state.turn + " " +
                room.engine.state.mainTimingPoint + " with " + room.result + "\n");
        } catch (RuntimeException e) {
            throw new AssertionError("Fail: Seed " + seed + " threw on turn " +
                room.engine.state.turn + " " +
                room.engine.state.mainTimingPoint + " " +
                room.engine.state.subTimingPoint +
                " (" + e + ")\n", e);
        }
    }
}
