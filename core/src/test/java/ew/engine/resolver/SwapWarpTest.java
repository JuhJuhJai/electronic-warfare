package ew.engine.resolver;

import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.ImmutableEffectChangeObject;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Swapping (CR16.1.5) and warping (CR16.1.4) cards on the field, and when they don't resolve.
public class SwapWarpTest {
    private RandomMatchTest.RandomRoom room;
    private Engine engine;
    private final List<GameEvent> events = new ArrayList<>();

    public SwapWarpTest() { setup(1); }

    private void setup(long seed) {
        room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        events.clear();
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        // Normally set by the start of the match
        engine.state.firstOpportunity = engine.state.getCommander(SideID.ONE);
        engine.state.opportunityHolder = engine.state.firstOpportunity;
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
    }

    private static Position zone(int lane, int file) {
        return Position.field(lane, file, CardRideState.NORMAL);
    }

    private CardInstance newCard(CardDefinition definition, int lane, int file) {
        return newCard(definition, SideID.ONE, lane, file);
    }

    private CardInstance newCard(CardDefinition definition, SideID side, int lane, int file) {
        final CommanderInstance owner = engine.state.getCommander(side);
        final CardInstance card = CardInstance.of(owner, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        owner.getDeck().contents.add(card);
        engine.state.moveCard(card, zone(lane, file), zone(lane, file));
        engine.updateLivingObjects();
        card.setZoneOccupation(true);
        card.setFaceUp(true);
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setUser(side);
        card.setController(side);
        card.setHealthMaxInstance(card.getHealthInstance());
        return card;
    }

    /// A Raptor with a Pike Trooper riding it.
    private CardInstance newRoddenCard(int lane, int file) {
        final CardInstance mount = newCard(CardDefinition.Raptor, lane, file);
        final CardInstance rider = newCard(CardDefinition.PikeTrooper, lane, file);
        mount.setPosition(Position.field(lane, file, CardRideState.RODE));
        rider.setPosition(Position.field(lane, file, CardRideState.RIDER));
        mount.setThisCardsRider(rider);
        return mount;
    }

    private CommanderInstance one() { return engine.state.getCommander(SideID.ONE); }

    /// Uses an Effect with only the change, so that everything after the change also resolves.
    private void use(CardInstance user, EffectChangeType type, TargetType... targets) {
        engine.resolveEffect(new Chooseable.GameChoice(change(user, type, 1, targets).getEffectFrom(), EventInfo.none()));
    }

    private void target(CardInstance user, CardInstance target) {
        user.addTarget(TargetInstance.to(user, target, change(user, EffectChangeType.SwapTarget, 1, TargetType.Cards)));
    }

    private EffectChangeInstance change(CardInstance user, EffectChangeType type, int strength, TargetType... targets) {
        return new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(type, List.of(targets), strength)))),
            user, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
    }

    /// Resolves the change by choosing from what's available.
    /// @return the changes that didn't resolve
    private List<? extends ImmutableEffectChangeObject> resolve(EffectChangeInstance... changes) {
        return engine.resolveChanges(List.of(changes), engine.state.getLivingObjects(), events, ChangeInfo.None());
    }

    /// Resolves choices that were already made, simultaneously. They skip the checks made before choosing.
    private List<? extends ImmutableEffectChangeObject> resolve(Chooseable.GameChoiceChange... choices) {
        final List<Engine.ResolvingChange> group = new ArrayList<>();
        for (Chooseable.GameChoiceChange choice : choices)
            group.add(new Engine.ResolvingChange(choice, engine.getActiveContinuous(List.of())));
        return engine.resolveSimultaneous(group, events);
    }

    private Chooseable.GameChoiceChange swapping(CardInstance one, CardInstance two) {
        return new Chooseable.GameChoiceChange(change(one, EffectChangeType.SwapSelf, 1, TargetType.Cards), ChangeInfo.DualTarget(one, two));
    }

    private Chooseable.GameChoiceChange warping(CardInstance card, int lane, int file) {
        return new Chooseable.GameChoiceChange(change(card, EffectChangeType.WarpSelf, 1, TargetType.FieldZones),
            ChangeInfo.DualTarget(card, engine.state.field.getZoneAt(zone(lane, file))));
    }

    private <T extends EventInfo> List<T> found(Class<T> type) {
        return events.stream().flatMap(e -> e.info().allAs(type).stream()).toList();
    }

    private void assertAt(CardInstance card, int lane, int file, CardRideState rideState) {
        final Position position = card.getInstancePosition();
        assertEquals(List.of(lane, file, rideState), List.of(position.getLane(), position.getFile(), position.getRideState()));
        // Otherwise, it would be a displaced card
        assertTrue(card.getUndisplacementPosition().equalsWithoutRideState(position));
        assertTrue(engine.state.field.getZoneAt(position).getCards().contains(card));
    }

    private void assertAt(CardInstance card, int lane, int file) { assertAt(card, lane, file, CardRideState.NORMAL); }

    // --- Swap ---
    @Test
    public void swapSelf_changesBothPositions() {
        final CardInstance one = newCard(CardDefinition.PikeTrooper, 2, 2);
        final CardInstance two = newCard(CardDefinition.PikeTrooper, SideID.TWO, 4, 4);
        assertTrue(resolve(change(one, EffectChangeType.SwapSelf, 1, TargetType.Cards)).isEmpty());
        assertAt(one, 4, 4);
        assertAt(two, 2, 2);
        assertEquals(1, found(EventInfo.Swap.class).size());
        assertEquals(0, found(EventInfo.FailedSwap.class).size());
        assertTrue(found(EventInfo.Swap.class).getFirst().oneMovedTo().equalsWithoutRideState(zone(4, 4)));
        assertTrue(found(EventInfo.Swap.class).getFirst().twoMovedTo().equalsWithoutRideState(zone(2, 2)));
    }

    /// The Pike Trooper can't be on a production zone, so the Solar Collector can't swap with it, but it can with the other.
    @Test
    public void swapSelf_onlyWithCardsThatCanMoveBack() {
        for (long seed = 1; seed <= 15; seed++) {
            setup(seed);
            final CardInstance collector = newCard(CardDefinition.SolarCollector, 1, 1);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
            final CardInstance other = newCard(CardDefinition.SolarCollector, 5, 1);
            assertTrue(resolve(change(collector, EffectChangeType.SwapSelf, 1, TargetType.Cards)).isEmpty());
            assertAt(collector, 5, 1);
            assertAt(other, 1, 1);
            assertAt(pike, 3, 2);
        }
    }

    @Test
    public void swapSelf_withNothingToSwapWithDoesNotResolve() {
        final CardInstance collector = newCard(CardDefinition.SolarCollector, 1, 1);
        newCard(CardDefinition.PikeTrooper, 3, 2);
        assertEquals(1, resolve(change(collector, EffectChangeType.SwapSelf, 1, TargetType.Cards)).size());
        assertEquals(0, found(EventInfo.Swap.class).size());
        assertEquals(1, found(EventInfo.FailedUse.class).size());
        assertAt(collector, 1, 1);
    }

    @Test
    public void swap2From_swapsDifferentPairs() {
        for (long seed = 1; seed <= 15; seed++) {
            setup(seed);
            final List<CardInstance> cards = List.of(
                newCard(CardDefinition.PikeTrooper, 2, 1), newCard(CardDefinition.PikeTrooper, 3, 1),
                newCard(CardDefinition.PikeTrooper, 4, 1), newCard(CardDefinition.PikeTrooper, 3, 2));
            final List<Position> before = cards.stream().map(CardInstance::getInstancePosition).toList();
            assertTrue(resolve(change(cards.getFirst(), EffectChangeType.Swap2From, 2, TargetType.CardsYouControl)).isEmpty());
            assertEquals(2, found(EventInfo.Swap.class).size());
            // Every card was in exactly one of them
            for (int i = 0; i < cards.size(); i++)
                assertFalse(cards.get(i).getInstancePosition().equalsWithoutRideState(before.get(i)), "Seed " + seed);
            assertEquals(4, (int) cards.stream().map(c -> c.getInstancePosition().getLane() * 10 + c.getInstancePosition().getFile()).distinct().count());
        }
    }

    /// Only the commander that swaps knows about it.
    @Test
    public void secretSwap_isOnlyVisibleToItsUser() {
        final CardInstance one = newCard(CardDefinition.PikeTrooper, 2, 2);
        final CardInstance two = newCard(CardDefinition.PikeTrooper, 4, 2);
        assertTrue(resolve(change(one, EffectChangeType.SecretlySwap2From, 1, TargetType.CardsYouControl)).isEmpty());
        assertAt(one, 4, 2);
        assertAt(two, 2, 2);
        final GameEvent swap = events.stream().filter(e -> e.info().has(EventInfo.Swap.class)).findFirst().orElseThrow();
        assertTrue(swap.getPlayer1Vis());
        assertFalse(swap.getPlayer2Vis());
        assertTrue(swap.info().as(EventInfo.IsSecret.class).orElseThrow().secret());
    }

    /// The whole effect: pays 3 material, places a shrouded Conspiracy Token, then may secretly swap two shrouded cards.
    /// Opportunities to play are only used when a commander has one (CR8.1.1), so nothing else happens during it.
    @Test
    public void backroomDealer_maySwap() {
        int swapped = 0, couldSwap = 0;
        for (long seed = 1; seed <= 60; seed++) {
            setup(seed);
            engine.state.getCommander(SideID.ONE).setMaterial(3);
            final CardInstance dealer = newCard(CardDefinition.BackroomDealer, 1, 1);
            final CardInstance shrouded = newCard(CardDefinition.PikeTrooper, 3, 2);
            shrouded.setShrouded(true);
            shrouded.setFaceUp(false);
            final EffectInstance effect = dealer.getInstancedEffects().stream()
                .filter(e -> e.getTypeInstance() == EffectType.Activatable).findFirst().orElseThrow();
            engine.resolveEffect(new Chooseable.GameChoice(effect, EventInfo.none()));

            assertEquals(0, engine.state.getCommander(SideID.ONE).getMaterial());
            final CardInstance token = engine.state.field.getCards().stream().filter(CardInstance::isTokenInstance).findFirst().orElseThrow();
            if (!token.isShrouded()) { // Then there aren't two shrouded cards
                assertTrue(shrouded.getInstancePosition().equalsWithoutRideState(zone(3, 2)));
                continue;
            }
            couldSwap++;
            final List<EventInfo.Swap> swaps = room.getLog().getLog().stream().flatMap(List::stream)
                .flatMap(e -> e.info().allAs(EventInfo.Swap.class).stream()).toList();
            assertEquals(swaps.isEmpty(), shrouded.getInstancePosition().equalsWithoutRideState(zone(3, 2)));
            if (swaps.isEmpty()) continue; // Declined
            swapped++;
            assertTrue(token.getInstancePosition().equalsWithoutRideState(zone(3, 2)));
        }
        // Asked once, so about half. It would be about a quarter if it was asked for each of the two cards.
        assertTrue(swapped * 3 > couldSwap && swapped < couldSwap, "Swapped " + swapped + " out of " + couldSwap + " times");
    }

    @Test
    public void swapTarget_swapsTheTarget() {
        final CardInstance user = newCard(CardDefinition.PikeTrooper, 3, 1);
        final CardInstance target = newCard(CardDefinition.PikeTrooper, SideID.TWO, 2, 4);
        final CardInstance other = newCard(CardDefinition.PikeTrooper, SideID.TWO, 4, 4);
        target(user, target);
        resolve(change(user, EffectChangeType.SwapTarget, 1, TargetType.CardsExceptThisCard));
        assertAt(user, 3, 1);
        assertAt(target, 4, 4);
        assertAt(other, 2, 4);
    }

    /// Both mounts keep their own rider.
    @Test
    public void swap_keepsRiders() {
        final CardInstance one = newRoddenCard(2, 2), two = newRoddenCard(4, 2);
        final CardInstance riderOne = one.getThisCardsRider(), riderTwo = two.getThisCardsRider();
        assertTrue(resolve(swapping(one, two)).isEmpty());
        assertAt(one, 4, 2, CardRideState.RODE);
        assertAt(riderOne, 4, 2, CardRideState.RIDER);
        assertAt(two, 2, 2, CardRideState.RODE);
        assertAt(riderTwo, 2, 2, CardRideState.RIDER);
        assertSame(riderOne, one.getThisCardsRider());
        assertSame(riderTwo, two.getThisCardsRider());
        assertSame(riderOne, found(EventInfo.Swap.class).getFirst().oneRider());
        assertSame(riderTwo, found(EventInfo.Swap.class).getFirst().twoRider());
    }

    /// A card that swaps with a rider pays to ride the mount in its place. It doesn't matter which has the higher priority.
    @Test
    public void swap_withARiderPaysToRide() {
        for (boolean mountLast : new boolean[] { true, false }) for (CardDefinition definition : List.of(CardDefinition.PikeTrooper, CardDefinition.Raptor)) {
            setup(1);
            one().setMaterial(5);
            CardInstance card = mountLast ? newCard(definition, 4, 2) : null;
            final CardInstance mount = newRoddenCard(2, 2);
            final CardInstance rider = mount.getThisCardsRider();
            if (card == null) card = newCard(definition, 4, 2);
            use(rider, EffectChangeType.SwapSelf, TargetType.Cards);
            assertAt(rider, 4, 2);
            assertAt(card, 2, 2, CardRideState.RIDER);
            assertAt(mount, 2, 2, CardRideState.RODE);
            assertSame(card, mount.getThisCardsRider());
            assertEquals(3, one().getMaterial());
            assertFalse(card.isDestroyed() || mount.isDestroyed() || rider.isDestroyed());
        }
    }

    @Test
    public void failedSwap_cannotPayToRide() {
        one().setMaterial(1);
        final CardInstance mount = newRoddenCard(2, 2);
        final CardInstance rider = mount.getThisCardsRider();
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, 4, 2);
        assertEquals(1, resolve(swapping(rider, pike)).size());
        assertEquals(1, found(EventInfo.FailedSwap.class).size());
        assertAt(rider, 2, 2, CardRideState.RIDER);
        assertSame(rider, mount.getThisCardsRider());
        assertAt(pike, 4, 2);
        assertEquals(1, one().getMaterial());
    }

    /// From the glossary: cards that aren't rideable can't swap with a card that has a rider.
    @Test
    public void failedSwap_rideRestrictions() {
        one().setMaterial(20);
        final CardInstance mount = newRoddenCard(2, 2), otherMount = newRoddenCard(4, 2);
        final CardInstance rider = mount.getThisCardsRider();
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
        assertEquals(1, resolve(swapping(pike, mount)).size());
        assertEquals(1, resolve(swapping(mount, rider)).size()); // On the same zone
        assertEquals(1, resolve(swapping(otherMount, rider)).size()); // Would ride while having a rider (CR13.11.8)
        assertEquals(3, found(EventInfo.FailedSwap.class).size());
        assertEquals(0, found(EventInfo.Swap.class).size());
        assertAt(mount, 2, 2, CardRideState.RODE);
        assertAt(rider, 2, 2, CardRideState.RIDER);
        assertAt(otherMount, 4, 2, CardRideState.RODE);
        assertAt(pike, 3, 2);
    }

    /// A rideable card can swap with one that has a rider, which keeps it.
    @Test
    public void swap_rideableWithARoddenCard() {
        final CardInstance mount = newRoddenCard(2, 2);
        final CardInstance rider = mount.getThisCardsRider();
        final CardInstance raptor = newCard(CardDefinition.Raptor, 4, 2);
        one().setMaterial(2); // A card is only rideable while its cost can be paid, but this doesn't pay it
        use(raptor, EffectChangeType.SwapSelf, TargetType.CardsWithARider);
        assertAt(raptor, 2, 2);
        assertAt(mount, 4, 2, CardRideState.RODE);
        assertAt(rider, 4, 2, CardRideState.RIDER);
        assertEquals(2, one().getMaterial());
    }

    /// If one card can't move, then neither does.
    @Test
    public void failedSwap_movesNeitherCard() {
        final CardInstance collector = newCard(CardDefinition.SolarCollector, 1, 1);
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
        assertEquals(1, resolve(swapping(collector, pike)).size());
        assertAt(collector, 1, 1);
        assertAt(pike, 3, 2);
        assertEquals(1, found(EventInfo.FailedSwap.class).size());
        assertSame(collector, found(EventInfo.FailedSwap.class).getFirst().oneNotMoved());
        assertSame(pike, found(EventInfo.FailedSwap.class).getFirst().twoNotMoved());
        assertEquals(0, found(EventInfo.Swap.class).size());
        assertEquals(0, found(EventInfo.FailedMove.class).size()); // Only its own failed event
    }

    /// Two changes swapping the same card: the first does, and the other fails.
    @Test
    public void failedSwap_cardAlreadySwappedSimultaneously() {
        final CardInstance a = newCard(CardDefinition.PikeTrooper, 2, 2);
        final CardInstance b = newCard(CardDefinition.PikeTrooper, 3, 2);
        final CardInstance c = newCard(CardDefinition.PikeTrooper, 4, 2);
        assertEquals(1, resolve(swapping(a, b), swapping(c, b)).size());
        assertEquals(1, found(EventInfo.Swap.class).size());
        assertEquals(1, found(EventInfo.FailedSwap.class).size());
        // c has the highest priority, since it was placed last
        assertAt(c, 3, 2);
        assertAt(b, 4, 2);
        assertAt(a, 2, 2);
    }

    /// The mount and its rider swap with different cards at the same time. The order doesn't matter.
    @Test
    public void swap_mountAndRiderSimultaneously() {
        for (boolean mountFirst : new boolean[] { true, false }) {
            setup(1);
            final CardInstance y, mount, rider, raptor;
            if (mountFirst) { y = newCard(CardDefinition.PikeTrooper, 3, 2); mount = newRoddenCard(2, 2); raptor = newCard(CardDefinition.Raptor, 4, 2); }
            else { raptor = newCard(CardDefinition.Raptor, 4, 2); mount = newRoddenCard(2, 2); y = newCard(CardDefinition.PikeTrooper, 3, 2); }
            rider = mount.getThisCardsRider();
            one().setMaterial(2);
            // The one with the higher priority is first
            assertTrue(resolve(swapping(raptor, mount), swapping(y, rider)).isEmpty());
            assertAt(raptor, 2, 2);
            assertAt(rider, 3, 2);
            // On the same zone, but it isn't riding until it pays after the change
            assertAt(mount, 4, 2);
            assertAt(y, 4, 2);
            assertNull(mount.getThisCardsRider());
        }
    }

    /// The rider's own swap fails, so it still goes with its mount.
    @Test
    public void failedSwap_riderStaysWithItsMount() {
        final CardInstance collector = newCard(CardDefinition.SolarCollector, 1, 1);
        final CardInstance mount = newRoddenCard(2, 2);
        final CardInstance rider = mount.getThisCardsRider();
        final CardInstance raptor = newCard(CardDefinition.Raptor, 4, 2);
        assertEquals(1, resolve(swapping(raptor, mount), swapping(collector, rider)).size());
        assertAt(mount, 4, 2, CardRideState.RODE);
        assertAt(rider, 4, 2, CardRideState.RIDER);
        assertAt(raptor, 2, 2);
        assertAt(collector, 1, 1);
    }

    // --- Warp ---
    @Test
    public void warpSelf_changesPosition() {
        for (long seed = 1; seed <= 15; seed++) {
            setup(seed);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
            final CardInstance other = newCard(CardDefinition.PikeTrooper, 2, 2);
            assertTrue(resolve(change(pike, EffectChangeType.WarpSelf, 1, TargetType.FieldZones)).isEmpty());
            final Position to = pike.getInstancePosition();
            assertFalse(to.equalsWithoutRideState(zone(3, 2)));
            assertFalse(to.equalsWithoutRideState(zone(2, 2)));
            assertTrue(to.getLane() >= 2 && to.getLane() <= 4); // Attack cards can't warp to production zones
            assertAt(pike, to.getLane(), to.getFile());
            assertAt(other, 2, 2);
            assertTrue(engine.state.field.getZoneAt(zone(3, 2)).getCards().isEmpty());
            final EventInfo.Warp warp = found(EventInfo.Warp.class).getFirst();
            assertTrue(warp.from().equalsWithoutRideState(zone(3, 2)));
            assertTrue(warp.to().equalsWithoutRideState(to));
        }
    }

    /// Each target warps once, to different zones.
    @Test
    public void warpTarget_warpsDifferentTargetsToDifferentZones() {
        for (long seed = 1; seed <= 40; seed++) {
            setup(seed);
            final CardInstance user = newCard(CardDefinition.PikeTrooper, 3, 1);
            final CardInstance a = newCard(CardDefinition.PikeTrooper, 2, 4);
            final CardInstance b = newCard(CardDefinition.PikeTrooper, 4, 4);
            target(user, a);
            target(user, b);
            assertTrue(resolve(change(user, EffectChangeType.WarpTarget, 2, TargetType.OpenFieldZones)).isEmpty(), "Seed " + seed);
            assertEquals(2, found(EventInfo.Warp.class).size());
            assertEquals(3, a.getInstancePosition().getFile());
            assertEquals(3, b.getInstancePosition().getFile());
            assertFalse(a.getInstancePosition().equalsWithoutRideState(b.getInstancePosition()));
        }
    }

    @Test
    public void warp_keepsItsRider() {
        final CardInstance mount = newRoddenCard(2, 2);
        final CardInstance rider = mount.getThisCardsRider();
        assertTrue(resolve(warping(mount, 4, 4)).isEmpty());
        assertAt(mount, 4, 4, CardRideState.RODE);
        assertAt(rider, 4, 4, CardRideState.RIDER);
        assertSame(rider, mount.getThisCardsRider());
        assertSame(rider, found(EventInfo.Warp.class).getFirst().warpedRider());
    }

    /// A rider that warps leaves its mount.
    @Test
    public void warp_riderDismounts() {
        final CardInstance mount = newRoddenCard(2, 2);
        final CardInstance rider = mount.getThisCardsRider();
        rider.setHealthInstance(1);
        assertTrue(resolve(warping(rider, 4, 4)).isEmpty());
        engine.systemChange(EffectChangeType.endDrawPhase); // Anything that resolves what happens after a change
        assertAt(mount, 2, 2);
        assertAt(rider, 4, 4);
        assertNull(mount.getThisCardsRider());
    }

    @Test
    public void failedWarp_movesNothing() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
        newCard(CardDefinition.PikeTrooper, 4, 4);
        assertEquals(1, resolve(warping(pike, 4, 4)).size()); // Occupied
        assertEquals(1, resolve(warping(pike, 1, 1)).size()); // Production zone
        assertEquals(2, found(EventInfo.FailedWarp.class).size());
        assertSame(pike, found(EventInfo.FailedWarp.class).getFirst().notWarped());
        assertTrue(found(EventInfo.FailedWarp.class).getFirst().notWarpedTo().equalsWithoutRideState(zone(4, 4)));
        assertEquals(0, found(EventInfo.Warp.class).size());
        assertEquals(0, found(EventInfo.FailedMove.class).size());
        assertAt(pike, 3, 2);
    }

    /// Two cards warping to the same zone: the first does, and the other fails.
    @Test
    public void failedWarp_zoneTakenSimultaneously() {
        final CardInstance a = newCard(CardDefinition.PikeTrooper, 2, 2);
        final CardInstance b = newCard(CardDefinition.PikeTrooper, 4, 2);
        assertEquals(1, resolve(warping(a, 3, 3), warping(b, 3, 3)).size());
        assertEquals(1, found(EventInfo.Warp.class).size());
        assertEquals(1, found(EventInfo.FailedWarp.class).size());
        assertAt(b, 3, 3); // Placed last
        assertAt(a, 2, 2);
    }

    /// Any card that doesn't have a rider can warp onto a card it can ride, paying its cost.
    @Test
    public void warp_ontoARideableCard() {
        for (boolean mountLast : new boolean[] { true, false }) {
            for (CardDefinition definition : List.of(CardDefinition.PikeTrooper, CardDefinition.Raptor)) {
                setup(1);
                one().setMaterial(5);
                CardInstance card = mountLast ? newCard(definition, 4, 2) : null;
                final CardInstance mount = newCard(CardDefinition.Raptor, 2, 2);
                if (card == null) card = newCard(definition, 4, 2);
                assertTrue(resolve(warping(card, 2, 2)).isEmpty());
                engine.resolveAfterChange(events);
                assertAt(card, 2, 2, CardRideState.RIDER);
                assertAt(mount, 2, 2, CardRideState.RODE);
                assertSame(card, mount.getThisCardsRider());
                assertEquals(3, one().getMaterial());
                assertFalse(card.isDestroyed() || mount.isDestroyed());
            }
        }
    }

    /// A rider leaves its mount to ride another.
    @Test
    public void warp_riderOntoAnotherMount() {
        one().setMaterial(2);
        final CardInstance from = newRoddenCard(2, 2);
        final CardInstance rider = from.getThisCardsRider();
        final CardInstance to = newCard(CardDefinition.Raptor, 4, 2);
        assertTrue(resolve(warping(rider, 4, 2)).isEmpty());
        engine.resolveAfterChange(events);
        assertAt(rider, 4, 2, CardRideState.RIDER);
        assertAt(to, 4, 2, CardRideState.RODE);
        assertSame(rider, to.getThisCardsRider());
        assertAt(from, 2, 2);
        assertNull(from.getThisCardsRider());
        assertEquals(0, one().getMaterial());
    }

    @Test
    public void failedWarp_ontoARideableCard() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
        newCard(CardDefinition.Raptor, 4, 2);
        final CardInstance mount = newRoddenCard(2, 2);
        one().setMaterial(1);
        assertEquals(1, resolve(warping(pike, 4, 2)).size()); // Can't pay
        one().setMaterial(20);
        assertEquals(1, resolve(warping(pike, 2, 2)).size()); // Already has a rider
        assertEquals(1, resolve(warping(mount, 4, 2)).size()); // Has a rider
        assertEquals(3, found(EventInfo.FailedWarp.class).size());
        assertEquals(20, one().getMaterial());
        assertAt(pike, 3, 2);
        assertAt(mount, 2, 2, CardRideState.RODE);
        // Both warp onto it, but it can only have one rider
        final CardInstance other = newCard(CardDefinition.PikeTrooper, 3, 3);
        assertEquals(1, resolve(warping(pike, 4, 2), warping(other, 4, 2)).size());
        assertAt(other, 4, 2);
        assertAt(pike, 3, 2);
    }

    /// The zone of a rideable card is one of the choices.
    @Test
    public void warpSelf_canChooseARideableCard() {
        int rode = 0;
        for (long seed = 1; seed <= 60; seed++) {
            setup(seed);
            one().setMaterial(2);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, 3, 2);
            final CardInstance raptor = newCard(CardDefinition.Raptor, 2, 2);
            use(pike, EffectChangeType.WarpSelf, TargetType.FieldZones);
            assertFalse(pike.isDestroyed() || raptor.isDestroyed());
            if (raptor.getThisCardsRider() == pike) rode++;
        }
        assertTrue(rode > 0 && rode < 60, "Rode " + rode);
    }
}
