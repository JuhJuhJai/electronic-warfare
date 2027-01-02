package ew.engine.resolver;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.cards.effects.Target;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/// The choices for placing cards, placing more than one at once, and using cards to place.
public class PlacementChoiceTest {
    private RandomMatchTest.RandomRoom room;
    private Engine engine;
    private CommanderInstance one;
    private final List<GameEvent> events = new ArrayList<>();

    public PlacementChoiceTest() { setup(1, 20); }

    private void setup(long seed, int material) {
        room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        one = engine.state.getCommander(SideID.ONE);
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        events.clear();
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        engine.state.firstOpportunity = one;
        engine.state.opportunityHolder = one;
        one.setMaterial(material);
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
    }

    private CardInstance newCard(CardDefinition definition, Position position) {
        final CardInstance card = CardInstance.of(one, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        one.getDeck().contents.add(card);
        engine.state.moveCard(card, position, position);
        engine.updateLivingObjects();
        final boolean onField = position.getBoardLocation().isField();
        card.setZoneOccupation(true);
        card.setFaceUp(onField);
        card.setUser(SideID.ONE);
        card.setController(onField ? SideID.ONE : SideID.NEUTRAL);
        card.setHealthMaxInstance(card.getHealthInstance());
        return card;
    }

    private CardInstance inHand(CardDefinition definition) { return newCard(definition, one.getHand().position); }
    private CardInstance onField(CardDefinition definition, int lane, int file) {
        return newCard(definition, Position.field(lane, file, CardRideState.NORMAL));
    }

    private EffectChangeInstance change(LivingObject user, EffectChangeType type, int strength, TargetType... targets) {
        return new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(),
                new ArrayList<>(List.of(EffectChange.of(type, new ArrayList<>(List.of(targets)), strength)))),
            user, 0, engine.state.nextEffectID).getInstanceEffectChanges().getFirst();
    }

    /// @return whether it resolved
    private boolean resolve(EffectChangeInstance change) {
        return engine.resolveChanges(List.of(change), engine.state.getLivingObjects(), events, ChangeInfo.None()).isEmpty();
    }

    private List<EventInfo.SuccessfulPlacement> placed() {
        return events.stream().flatMap(e -> e.info().allAs(EventInfo.SuccessfulPlacement.class).stream()).toList();
    }

    private static BoardLocation at(CardInstance card) { return card.getInstancePosition().getBoardLocation(); }
    private BoardLocation displaced() { return one.getDisplacedPile().position.getBoardLocation(); }

    // --- Placing more than one ---
    /// Pike Troopers cost 3 and Bombard Wagons cost 4. With 7 material, any two but both Wagons can be placed, on different zones.
    @Test
    public void placeTwo_neverOverMaterialOrOnTheSameZone() {
        final Set<Integer> costs = new HashSet<>();
        for (long seed = 1; seed <= 60; seed++) {
            setup(seed, 7);
            inHand(CardDefinition.PikeTrooper); inHand(CardDefinition.PikeTrooper);
            inHand(CardDefinition.BombardWagon); inHand(CardDefinition.BombardWagon);
            assertTrue(resolve(change(one, EffectChangeType.Place, 2, TargetType.CardsInHand)), "Seed " + seed);
            assertEquals(2, placed().size());
            assertNotSame(placed().get(0).cardPlaced(), placed().get(1).cardPlaced());
            assertNotSame(placed().get(0).zonePlacedOn(), placed().get(1).zonePlacedOn());
            assertTrue(one.getMaterial() >= 0);
            costs.add(7 - one.getMaterial());
        }
        assertTrue(costs.size() > 1, "Only " + costs);
    }

    /// Both are affordable, but not together, so none are placed (CR12.4.5).
    @Test
    public void placeTwo_failsWhenBothCannotBePaid() {
        setup(1, 7);
        final CardInstance a = inHand(CardDefinition.BombardWagon), b = inHand(CardDefinition.BombardWagon);
        assertFalse(resolve(change(one, EffectChangeType.Place, 2, TargetType.CardsInHand)));
        assertEquals(0, placed().size());
        assertEquals(7, one.getMaterial());
        assertEquals(one.getHand().position.getBoardLocation(), at(a));
        assertEquals(one.getHand().position.getBoardLocation(), at(b));
    }

    /// 1 less for each, so 7 material is enough for three Pike Troopers (2 each).
    @Test
    public void placeAnyAmount_upToWhatCanBePaid() {
        int most = 0;
        for (long seed = 1; seed <= 20; seed++) {
            setup(seed, 7);
            for (int i = 0; i < 5; i++) inHand(CardDefinition.PikeTrooper);
            resolve(change(one, EffectChangeType.PlaceAnyAmount, 1, TargetType.CardsInHand));
            assertEquals(7 - 2 * placed().size(), one.getMaterial());
            most = Math.max(most, placed().size());
        }
        assertEquals(3, most);
    }

    // --- Using cards ---
    /// Each uses a different card, and neither uses the other.
    @Test
    public void placeTwoUsing_neverUsesTheSameThing() {
        for (long seed = 1; seed <= 40; seed++) {
            setup(seed, 20);
            for (int i = 0; i < 4; i++) inHand(CardDefinition.SacrificialImp);
            assertTrue(resolve(change(one, EffectChangeType.PlaceUsingHand, 2, TargetType.CardsInHand, TargetType.RitualCards)), "Seed " + seed);
            assertEquals(2, placed().size());
            final Set<LivingObject> involved = new HashSet<>();
            for (EventInfo.SuccessfulPlacement p : placed()) {
                assertEquals(1, p.usedThings().size()); // An Imp costs 3, which is what an Imp needs.
                involved.add(p.cardPlaced());
                involved.addAll(p.usedThings());
                p.usedThings().forEach(u -> assertEquals(displaced(), at((CardInstance) u)));
                assertTrue(at(p.cardPlaced()).isField());
            }
            assertEquals(4, involved.size());
            assertEquals(18, one.getMaterial()); // 1 for each card used
        }
    }

    /// Two can't be placed from three, as the two placed would both need something to use.
    @Test
    public void placeTwoUsing_failsWithoutEnoughToUse() {
        for (int i = 0; i < 3; i++) inHand(CardDefinition.SacrificialImp);
        assertFalse(resolve(change(one, EffectChangeType.PlaceUsingHand, 2, TargetType.CardsInHand, TargetType.RitualCards)));
        assertEquals(0, placed().size());
        assertEquals(20, one.getMaterial());
    }

    /// Plantsheep needs exactly 6: both Pike Troopers (3 each), or the Bombard Wagon and Raptor (4 and 2).
    @Test
    public void placeUsing_everyCombinationThatTotalsTheCost() {
        final Set<Set<Integer>> combinations = new HashSet<>();
        for (long seed = 1; seed <= 60; seed++) {
            setup(seed, 20);
            inHand(CardDefinition.Plantsheep);
            final List<CardInstance> usable = List.of(inHand(CardDefinition.PikeTrooper), inHand(CardDefinition.PikeTrooper),
                inHand(CardDefinition.BombardWagon), inHand(CardDefinition.Raptor));
            assertTrue(resolve(change(one, EffectChangeType.PlaceUsingHand, 1, TargetType.CardsInHand, TargetType.RitualCards)));
            final List<? extends LivingObject> used = placed().getFirst().usedThings();
            assertEquals(6, used.stream().mapToInt(u -> cost((CardInstance) u)).sum());
            assertEquals(20 - 2 * used.size(), one.getMaterial());
            combinations.add(new HashSet<>(used.stream().map(usable::indexOf).toList()));
        }
        assertEquals(Set.of(Set.of(0, 1), Set.of(2, 3)), combinations);
    }
    private static int cost(CardInstance card) {
        return card.getInstancedPlaceCost().getInstanceCost().getFirst().getStrengthInstance().getMin();
    }

    /// A card that uses cards can't be placed normally, or without the material for each used card.
    @Test
    public void placeUsing_notLegalOtherwise() {
        setup(1, 0);
        final CardInstance imp = inHand(CardDefinition.SacrificialImp);
        inHand(CardDefinition.SacrificialImp);
        assertFalse(resolve(change(one, EffectChangeType.PlaceUsingHand, 1, TargetType.CardsInHand, TargetType.RitualCards)));
        one.setMaterial(20);
        assertFalse(resolve(change(one, EffectChangeType.Place, 1, TargetType.CardsInHand, TargetType.RitualCards)));
        assertEquals(one.getHand().position.getBoardLocation(), at(imp));
        assertEquals(20, one.getMaterial());
    }

    /// A card can be placed on the zone of a card it uses.
    @Test
    public void placeUsingField_ontoAUsedCardsZone() {
        boolean onUsed = false;
        for (long seed = 1; seed <= 60; seed++) {
            setup(seed, 20);
            final CardInstance imp = inHand(CardDefinition.SacrificialImp);
            final CardInstance used = onField(CardDefinition.SacrificialImp, 1, 1);
            final CardInstance other = onField(CardDefinition.SacrificialImp, 1, 2);
            assertTrue(resolve(change(one, EffectChangeType.PlaceUsingYourCardsOnField, 1, TargetType.CardsInHand, TargetType.RitualCards)));
            assertEquals(1, placed().getFirst().usedThings().size());
            assertTrue(at(imp).isField());
            for (CardInstance c : List.of(used, other))
                if (imp.getInstancePosition().equalsWithoutRideState(Position.field(1, c == used ? 1 : 2, CardRideState.NORMAL))) {
                    onUsed = true;
                    assertSame(c, placed().getFirst().usedThings().getFirst());
                }
        }
        assertTrue(onUsed);
    }

    // --- What must be used ---
    /// Wherever it is, it's used, even though the rest are from the hand.
    @Test
    public void andUsingSelf_alwaysUsesItself() {
        for (long seed = 1; seed <= 20; seed++) {
            setup(seed, 20);
            final CardInstance user = onField(CardDefinition.PikeTrooper, 3, 1);
            inHand(CardDefinition.SacrificialImp); inHand(CardDefinition.SacrificialImp); inHand(CardDefinition.Plantsheep);
            assertTrue(resolve(change(user, EffectChangeType.PlaceUsingHandAndSelf, 1, TargetType.CardsInHand, TargetType.RitualCards)));
            assertTrue(placed().getFirst().usedThings().contains(user));
            assertEquals(displaced(), at(user));
        }
    }

    /// It must be with the rest of what can be used.
    @Test
    public void andUsingSelfIn_mustBeInTheSameLocation() {
        final CardInstance user = onField(CardDefinition.PikeTrooper, 3, 1);
        inHand(CardDefinition.SacrificialImp); inHand(CardDefinition.SacrificialImp);
        assertFalse(resolve(change(user, EffectChangeType.PlaceUsingHandAndSelfIn, 1, TargetType.CardsInHand, TargetType.RitualCards)));
        final CardInstance handUser = inHand(CardDefinition.PikeTrooper);
        assertTrue(resolve(change(handUser, EffectChangeType.PlaceUsingHandAndSelfIn, 1, TargetType.CardsInHand, TargetType.RitualCards)));
        assertEquals(List.of(handUser), placed().getFirst().usedThings());
    }

    private void target(LivingObject user, LivingObject target) {
        user.addTarget(TargetInstance.to(user, target, change(user, EffectChangeType.SwapTarget, 1, TargetType.Cards)));
    }

    @Test
    public void andUsingTarget_usesEveryTarget() {
        for (long seed = 1; seed <= 20; seed++) {
            setup(seed, 20);
            final CardInstance user = inHand(CardDefinition.PikeTrooper);
            final CardInstance a = inHand(CardDefinition.PikeTrooper), b = inHand(CardDefinition.SacrificialImp);
            final CardInstance sheep = inHand(CardDefinition.Plantsheep);
            inHand(CardDefinition.SacrificialImp);
            target(user, a);
            target(user, b);
            assertTrue(resolve(change(user, EffectChangeType.PlaceUsingHandAndTarget, 1, TargetType.CardsInHand, TargetType.RitualCards)));
            assertSame(sheep, placed().getFirst().cardPlaced()); // The targets total 6, so an Imp can't use them.
            assertEquals(Set.of(a, b), new HashSet<LivingObject>(placed().getFirst().usedThings()));
        }
    }

    /// A zone can't be displaced, so a card which displaces what it uses can't be placed. Neither can anything without a target.
    @Test
    public void andUsingTarget_failsWithAZoneOrNothing() {
        final CardInstance user = inHand(CardDefinition.PikeTrooper);
        inHand(CardDefinition.SacrificialImp); inHand(CardDefinition.SacrificialImp);
        final EffectChangeInstance place = change(user, EffectChangeType.PlaceUsingHandAndTarget, 1, TargetType.CardsInHand, TargetType.RitualCards);
        assertFalse(resolve(place));
        target(user, engine.state.field.getZoneAt(Position.field(3, 3, CardRideState.NORMAL)));
        assertFalse(resolve(place));
        assertEquals(0, placed().size());
        assertEquals(20, one.getMaterial());
    }

    /// Before anything is targeted, it's legal if something that could be targeted can be used.
    @Test
    public void andUsingTarget_legalBeforeTargeting() {
        final CardInstance user = onField(CardDefinition.PikeTrooper, 3, 1);
        inHand(CardDefinition.SacrificialImp);
        onField(CardDefinition.SacrificialImp, 1, 1);
        final EffectInstance effect = new EffectInstance(Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(),
            new ArrayList<>(List.of(Target.of(TargetType.ProductionCards, TargetType.CardsYouControl))),
            new ArrayList<>(List.of(EffectChange.of(EffectChangeType.PlaceUsingHandAndTarget,
                new ArrayList<>(List.of(TargetType.CardsInHand, TargetType.RitualCards)), 1)))), user, 0, engine.state.nextEffectID);
        user.getInstancedEffects().add(effect);
        assertTrue(engine.getAvailableEffects(engine.getActiveContinuous(List.of())).contains(effect));
    }

    // --- Ritual cards ---
    /// The whole effect, from the hand: reveal, then place the other Imp using this one. Being used then gains 5 material.
    @Test
    public void sacrificialImp_usedFromTheHand() {
        setup(1, 1);
        final CardInstance used = inHand(CardDefinition.SacrificialImp), imp = inHand(CardDefinition.SacrificialImp);
        final EffectInstance effect = used.getInstancedEffects().stream()
            .filter(e -> e.getTypeInstance() == EffectType.Activatable).findFirst().orElseThrow();
        assertTrue(engine.getAvailableEffects(engine.getActiveContinuous(List.of())).contains(effect));
        engine.resolveEffect(new Chooseable.GameChoice(effect, EventInfo.none()));
        assertTrue(at(imp).isField());
        assertEquals(displaced(), at(used));
        assertEquals(0, one.getMaterial());
        final EffectInstance trigger = trigger(used);
        assertTrue(engine.getAvailableEffects(engine.getActiveContinuous(List.of())).contains(trigger));
        engine.resolveEffect(new Chooseable.GameChoice(trigger, EventInfo.none()));
        assertEquals(5, one.getMaterial());
    }
    private static EffectInstance trigger(CardInstance card) {
        return card.getInstancedEffects().stream().filter(e -> e.getTypeInstance() == EffectType.Trigger).findFirst().orElseThrow();
    }

    /// "Always" includes the deck, such as if it was shuffled into it by being used. It's the only Imp in it that triggers.
    @Test
    public void sacrificialImp_triggersInTheDeck() {
        final CardInstance used = newCard(CardDefinition.SacrificialImp, one.getDeck().position);
        final CardInstance notUsed = newCard(CardDefinition.SacrificialImp, one.getDeck().position);
        final CardInstance placed = onField(CardDefinition.PikeTrooper, 3, 1);
        assertFalse(engine.getAvailableEffects(engine.getActiveContinuous(List.of())).contains(trigger(used)));
        engine.state.justHappened.add(List.of(GameEvent.of(engine.state, change(placed, EffectChangeType.PlaceUsingHand, 1, TargetType.CardsInHand),
            EventInfo.placement(placed, engine.state.field.getZoneAt(placed.getInstancePosition()), false, List.of(used)), true, true)));
        final List<EffectInstance> available = engine.getAvailableEffects(engine.getActiveContinuous(List.of()));
        assertTrue(available.contains(trigger(used)));
        assertFalse(available.contains(trigger(notUsed)));
        assertEquals(List.of(used), available.stream().map(EffectInstance::getUser).filter(u -> u.location().isDeck()).toList());
    }

    /// Displaced until the end of the second Aftermath Phase, and then it's back where it was.
    @Test
    public void usedCards_returnAfterTheSecondAftermath() {
        final CardInstance a = inHand(CardDefinition.SacrificialImp), b = inHand(CardDefinition.SacrificialImp);
        assertTrue(resolve(change(one, EffectChangeType.PlaceUsingHand, 1, TargetType.CardsInHand, TargetType.RitualCards)));
        final CardInstance used = placed().getFirst().cardPlaced() == a ? b : a;
        engine.systemChange(EffectChangeType.startAftermathPhase);
        engine.systemChange(EffectChangeType.endAftermathPhase);
        assertEquals(displaced(), at(used));
        engine.systemChange(EffectChangeType.startAftermathPhase);
        engine.systemChange(EffectChangeType.endAftermathPhase);
        assertEquals(one.getHand().position.getBoardLocation(), at(used));
    }
}
