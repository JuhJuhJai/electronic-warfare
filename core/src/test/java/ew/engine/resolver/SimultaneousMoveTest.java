package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.playerData.Commander;
import ew.playerData.Deck;
import ew.server.controller.Chooseable;
import ew.engine.board.LivingObject;
import ew.engine.board.SideID;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import static org.junit.jupiter.api.Assertions.*;

/// Changes that move cards at the same time: off the field the first change in order moves a card and the others don't,
/// and on the field a card gets every movement, one after another.
public class SimultaneousMoveTest {
    /// An attack card with no effects, so no continuous gets in the way. Attack cards can move in lanes 2 - 4.
    private static final CardDefinition MOVER = java.util.Arrays.stream(CardDefinition.values())
        .filter(d -> d.type == CardType.ATTACK && !d.isToken && !d.isDecisive)
        .min(java.util.Comparator.comparingInt(d -> d.effects.size()))
        .orElseThrow();

    private static Engine newEngine() {
        Commander commander1 = Commander.withDeck("One", SimultaneousMoveTest::deck);
        Commander commander2 = Commander.withDeck("Two", SimultaneousMoveTest::deck);
        return new Engine(null, 0, MatchFormat.STANDARD, new Random(1),
            commander1, commander1.getSavedDecks().getFirst(),
            commander2, commander2.getSavedDecks().getFirst());
    }

    private static Deck deck(Commander owner) {
        return new Deck(owner, "Test", new ConcurrentHashMap<>(Map.of(new CardStored(MOVER.cardID, CardModifier.NORMAL), 10)));
    }

    /// Takes a card from the top of the commander's deck.
    private static CardInstance card(Engine engine, CommanderInstance owner) {
        return owner.getDeck().contents.stream()
            .filter(c -> c.getInstancePosition().getBoardLocation() == owner.getDeck().position.getBoardLocation())
            .findFirst().orElseThrow();
    }

    private static CardInstance onField(Engine engine, CommanderInstance owner, int lane, int file, int priority) {
        final CardInstance card = card(engine, owner);
        final Position position = Position.field(lane, file, CardRideState.NORMAL);
        engine.state.moveCard(card, position, position);
        card.setZoneOccupation(true);
        card.setPriority(priority);
        engine.updateLivingObjects();
        return card;
    }

    private static CardInstance inHand(Engine engine, CommanderInstance owner) {
        final CardInstance card = card(engine, owner);
        engine.state.moveCard(card, owner.getHand().position, owner.getHand().position);
        return card;
    }

    private static Engine.ResolvingChange change(Engine engine, EffectChangeType type, LivingObject user, ChangeInfo info) {
        final EffectChangeInstance change = new EffectChangeInstance(
            EffectChange.of(type, TargetType.CardsYouControl, 1), user, 0, engine.state.nextEffectID, null);
        return new Engine.ResolvingChange(new Chooseable.GameChoiceChange(change, info), List.of());
    }

    private static Engine.ResolvingChange move(Engine engine, LivingObject user, CardInstance target, Direction direction, int strength) {
        return change(engine, EffectChangeType.MoveForwards, user,
            ChangeInfo.OnTarget(target, ChangeInfo.StrengthInDirection(strength, direction)));
    }

    private static List<ImmutableEffectChangeObject> resolve(Engine engine, Engine.ResolvingChange... changes) {
        return engine.resolveSimultaneous(List.of(changes), new ArrayList<>());
    }

    private static void assertAt(CardInstance card, int lane, int file) {
        assertEquals(lane, card.getInstancePosition().getLane(), "lane of " + card.getInstancePosition());
        assertEquals(file, card.getInstancePosition().getFile(), "file of " + card.getInstancePosition());
    }

    // --- Order ---

    @Test
    public void order_firstOpportunityThenPriorityThenWritten() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE), two = engine.state.getCommander(SideID.TWO);
        final CardInstance low = onField(engine, one, 2, 1, 3), high = onField(engine, one, 3, 1, 8);
        final CardInstance opponents = onField(engine, two, 2, 5, 100);
        final ChangeInfo none = ChangeInfo.None();
        final Engine.ResolvingChange opponent = change(engine, EffectChangeType.Discard, opponents, none);
        final Engine.ResolvingChange lowFirst = change(engine, EffectChangeType.Discard, low, none);
        final Engine.ResolvingChange highWrittenFirst = change(engine, EffectChangeType.Discard, high, none);
        final Engine.ResolvingChange highWrittenSecond = change(engine, EffectChangeType.Discard, high, none);

        final List<Chooseable.GameChoiceChange> sorted = new ArrayList<>(List.of(
            opponent.change(), lowFirst.change(), highWrittenSecond.change(), highWrittenFirst.change()));
        sorted.sort(engine.simultaneousOrder());
        // Commander one has the first opportunity, so the opponent's change is last even with the highest priority.
        assertEquals(List.of(highWrittenFirst.change(), highWrittenSecond.change(), lowFirst.change(), opponent.change()), sorted);
    }

    // --- Off the field ---

    @Test
    public void discardedTwice_firstOpportunityDiscardsAndOtherDoesNotResolve() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE), two = engine.state.getCommander(SideID.TWO);
        final CardInstance target = inHand(engine, one);
        final Engine.ResolvingChange bySecond = change(engine, EffectChangeType.Discard, two, ChangeInfo.Target(target));
        final Engine.ResolvingChange byFirst = change(engine, EffectChangeType.Discard, one, ChangeInfo.Target(target));

        final List<ImmutableEffectChangeObject> notResolved = resolve(engine, bySecond, byFirst);
        assertEquals(one.getDiscardPile().position.getBoardLocation(), target.getInstancePosition().getBoardLocation());
        assertEquals(1, notResolved.size());
        assertSame(bySecond.change().change(), notResolved.getFirst());
    }

    @Test
    public void differentMovesOfSameCard_onlyFirstHappens() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        final CardInstance target = inHand(engine, one);
        final CardInstance high = onField(engine, one, 3, 1, 8), low = onField(engine, one, 2, 1, 3);
        final Engine.ResolvingChange discard = change(engine, EffectChangeType.Discard, low, ChangeInfo.Target(target));
        final Engine.ResolvingChange displace = change(engine, EffectChangeType.Displace, high, ChangeInfo.Target(target));

        final List<ImmutableEffectChangeObject> notResolved = resolve(engine, discard, displace);
        // The higher priority user displaces it, so it isn't discarded after.
        assertEquals(one.getDisplacedPile().position.getBoardLocation(), target.getInstancePosition().getBoardLocation());
        assertEquals(List.of(discard.change().change()), notResolved);
    }

    @Test
    public void differentCards_bothMove() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE), two = engine.state.getCommander(SideID.TWO);
        final CardInstance a = inHand(engine, one), b = inHand(engine, two);
        final List<ImmutableEffectChangeObject> notResolved = resolve(engine,
            change(engine, EffectChangeType.Discard, one, ChangeInfo.Target(a)),
            change(engine, EffectChangeType.Discard, two, ChangeInfo.Target(b)));
        assertTrue(notResolved.isEmpty());
        assertEquals(one.getDiscardPile().position.getBoardLocation(), a.getInstancePosition().getBoardLocation());
        assertEquals(two.getDiscardPile().position.getBoardLocation(), b.getInstancePosition().getBoardLocation());
    }

    @Test
    public void sameChangeMovingTwoCards_movesBoth() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        final CardInstance a = inHand(engine, one), b = inHand(engine, one);
        final List<ImmutableEffectChangeObject> notResolved = resolve(engine,
            change(engine, EffectChangeType.Discard, one, ChangeInfo.OnTargets(List.of(a, b), ChangeInfo.None())));
        assertTrue(notResolved.isEmpty());
        assertEquals(one.getDiscardPile().position.getBoardLocation(), a.getInstancePosition().getBoardLocation());
        assertEquals(one.getDiscardPile().position.getBoardLocation(), b.getInstancePosition().getBoardLocation());
    }

    // --- On the field ---

    @Test
    public void fieldMovement_usesItsDirectionalStrength() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        final CardInstance card = onField(engine, one, 3, 1, 1);
        resolve(engine, move(engine, one, card, Direction.FORWARD, 2));
        assertAt(card, 3, 3);
    }

    @Test
    public void fieldMovement_cardGetsEveryMovementInOrder() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE), two = engine.state.getCommander(SideID.TWO);
        final CardInstance card = onField(engine, one, 3, 1, 1);
        // Commander two's movement is after commander one's, so the card moves forward, then right from there.
        final Engine.ResolvingChange right = move(engine, two, card, Direction.RIGHT, 1);
        final Engine.ResolvingChange forward = move(engine, one, card, Direction.FORWARD, 2);
        final Engine.ResolvingChange[] changes = {right, forward};

        final Map<Chooseable.GameChoiceChange, Map<Integer, Engine.FieldDestination>> plan =
            engine.getSimultaneousFieldMovement(List.of(forward.change(), right.change()), List.of());
        assertEquals(Position.field(3, 3, CardRideState.NORMAL).getFile(),
            plan.get(forward.change()).get(card.getInstanceID()).position().getFile());

        assertTrue(resolve(engine, changes).isEmpty());
        assertAt(card, 4, 3);
    }

    @Test
    public void fieldMovement_movementItsPositionDoesNotAllowFails() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        final CardInstance card = onField(engine, one, 3, 1, 1);
        // Moving forward puts it in front of a card, so the next forward movement is blocked, but the one to the left isn't.
        onField(engine, one, 3, 3, 2);
        final Engine.ResolvingChange first = move(engine, one, card, Direction.FORWARD, 1);
        final Engine.ResolvingChange blocked = move(engine, one, card, Direction.FORWARD, 1);
        final Engine.ResolvingChange left = move(engine, one, card, Direction.LEFT, 1);

        final Map<Chooseable.GameChoiceChange, Map<Integer, Engine.FieldDestination>> plan =
            engine.getSimultaneousFieldMovement(List.of(first.change(), blocked.change(), left.change()), List.of());
        assertEquals(2, plan.get(first.change()).get(card.getInstanceID()).position().getFile());
        assertEquals(2, plan.get(blocked.change()).get(card.getInstanceID()).position().getFile()); // Didn't move
        assertEquals(2, plan.get(left.change()).get(card.getInstanceID()).position().getLane());

        // Field movement never stops a change from resolving.
        assertTrue(resolve(engine, first, blocked, left).isEmpty());
        assertAt(card, 2, 2);
    }

    @Test
    public void fieldMovement_twoCardsOntoSameZoneBothNegated() {
        final Engine engine = newEngine();
        final CommanderInstance one = engine.state.getCommander(SideID.ONE);
        final CardInstance left = onField(engine, one, 2, 2, 1), right = onField(engine, one, 4, 2, 2);
        resolve(engine, move(engine, one, left, Direction.RIGHT, 1), move(engine, one, right, Direction.LEFT, 1));
        assertAt(left, 2, 2);
        assertAt(right, 4, 2);
    }
}
