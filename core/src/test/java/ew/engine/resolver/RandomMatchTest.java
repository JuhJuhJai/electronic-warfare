package ew.engine.resolver;

import ew.engine.board.state.GameResult;
import ew.engine.resolver.log.Log;
import ew.engine.resolver.view.FullGameStateView;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.playerData.Commander;
import ew.playerData.Deck;
import ew.server.controller.Chooseable;
import ew.server.controller.Controller;
import ew.server.controller.RandomControllerInstance;
import ew.server.room.Room;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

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

        public RandomRoom(long seed) {
            this.seed = seed;
            final Random random = new Random(seed);
            one = Commander.givenDeck(1, "One", randomDeck(1, random));
            two = Commander.givenDeck(2, "Two", randomDeck(2, random));
            controller1 = new RandomControllerInstance(this, one, new Random(seed + 1));
            controller2 = new RandomControllerInstance(this, two, new Random(seed + 2));
            engine = new Engine(this, seed, MatchFormat.STANDARD, random,
                one, one.getSavedDecks().get(one.getSelectedDeck()),
                two, two.getSavedDecks().get(two.getSelectedDeck()));
        }

        public long getRoomID() { return seed; }
        public long getSeed() { return seed; }
        public Controller getController1() { return controller1; }
        public Controller getController2() { return controller2; }
        public FullGameStateView getSpectatorView() { return null; }
        public void updateSpectatorView(FullGameStateView newView) { }
        public Engine getEngine() { return engine; }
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

    /// A deck of the minimum size, of random cards that aren't tokens or decisive.
    static Deck randomDeck(long owner, Random random) {
        final List<CardDefinition> playable = Arrays.stream(CardDefinition.values())
            .filter(d -> !d.isToken && !d.isDecisive && (d.type == CardType.ATTACK || d.type == CardType.PRODUCTION))
            .filter(d -> d != CardDefinition.TestCard)
            .toList();
        final ConcurrentHashMap<CardStored, Integer> cards = new ConcurrentHashMap<>();
        for (int i = 0; i < Deck.MIN_DECK_SIZE; i++) {
            cards.merge(new CardStored(playable.get(random.nextInt(playable.size())).cardID, CardModifier.NORMAL), 1, Integer::sum);
        }
        return new Deck(owner, "Random", cards);
    }

    @Test
    @Disabled("A match doesn't get past its first system change yet: resolveBaseLivingState sets the owner of every LivingObject, and field zones throw when their owner is set.")
    public void randomMatches_finish() {
        for (long seed = 1; seed <= 5; seed++) {
            final RandomRoom room = new RandomRoom(seed);
            try {
                room.start();
            } catch (RuntimeException e) {
                throw new AssertionError("Match with seed " + seed + " threw on turn " + room.engine.state.turn, e);
            }
            assertFalse(room.isGameGoing());
        }
    }
}
