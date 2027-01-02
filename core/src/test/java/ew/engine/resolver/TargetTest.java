package ew.engine.resolver;

import ew.engine.board.BoardLocation;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.board.state.SubTimingPoint;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.EffectChange;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.cards.effects.SimultType;
import ew.engine.cards.effects.Target;
import ew.engine.cards.effects.TargetType;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;
import ew.server.controller.Chooseable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/// Effects that do something to a target, which isn't chosen until they're used.
public class TargetTest {
    private RandomMatchTest.RandomRoom room;
    private Engine engine;

    public TargetTest() { setup(1); }

    /// Starts over with an empty field. Different seeds make different random choices.
    private void setup(long seed) {
        room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        // Normally set by the start of the match
        engine.state.getZones().forEach(z -> z.setUser(SideID.NEUTRAL));
        engine.state.getCards().forEach(c -> {
            c.setUser(c.getOriginalOwner());
            c.setController(SideID.NEUTRAL);
        });
    }

    private CardInstance newCard(CardDefinition definition, SideID side, int lane, int file) {
        final CommanderInstance owner = engine.state.getCommander(side);
        final Position position = Position.field(lane, file, CardRideState.NORMAL);
        final CardInstance card = CardInstance.of(owner, new CardStored(definition.cardID, CardModifier.NORMAL),
            engine.state.nextLivingID, engine.state.nextEffectID);
        owner.getDeck().contents.add(card);
        engine.state.moveCard(card, position, position);
        engine.updateLivingObjects();
        card.setZoneOccupation(true);
        card.setFaceUp(true);
        card.setHealthMaxInstance(card.getHealthInstance());
        card.setCommanderOneVis(true);
        card.setCommanderTwoVis(true);
        card.setUser(side);
        card.setController(side);
        return card;
    }

    /// Pike Trooper's Thrust: target 1 zone in front or behind, 3 damage (+1 on the opponent's side).
    private static EffectInstance action(CardInstance card) {
        return card.getInstancedEffects().stream().filter(e -> e.getTypeInstance() == EffectType.Action).findFirst().orElseThrow();
    }

    private boolean isLegal(CardInstance card) {
        engine.state.selectedLane = card.getInstancePosition().getLane();
        return engine.getAvailableEffects(List.of()).contains(action(card));
    }

    private void use(CardInstance card) {
        engine.resolveEffect(new Chooseable.GameChoice(action(card), EventInfo.none()));
    }

    @Test
    public void action_isLegalOnlyWithSomethingToTarget() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        assertFalse(isLegal(pike));
        newCard(CardDefinition.BombardWagon, SideID.TWO, 3, 4); // Not in the pattern
        assertFalse(isLegal(pike));
        newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        assertTrue(isLegal(pike));
        assertTrue(pike.getTarget().isEmpty()); // Only checked, not targeted
    }

    @Test
    public void action_damagesItsTarget() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        final CardInstance wagon = newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        // The only zones in the pattern are in front and behind, so repeat until the one with the card is chosen
        for (int i = 0; i < 50 && wagon.getHealthInstance() == 5; i++) use(pike);
        assertEquals(2, wagon.getHealthInstance());
    }

    /// Previous targets aren't damaged again by a later use.
    @Test
    public void target_isOnlyForOneUse() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        final CardInstance wagon = newCard(CardDefinition.BombardWagon, SideID.TWO, 2, 4);
        pike.addTarget(TargetInstance.to(pike, wagon, null));
        pike.addTarget(TargetInstance.to(pike, wagon, null));
        use(pike);
        assertTrue(wagon.getHealthInstance() == 5 || wagon.getHealthInstance() == 2);
        assertEquals(1, pike.getTarget().size());
    }

    /// Targeting off of the field targets the commander on that side (CR17.3.3).
    @Test
    public void action_targetsTheCommanderPastTheField() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 5);
        final CommanderInstance two = engine.state.getCommander(SideID.TWO);
        final int health = two.getHealthInstance();
        assertTrue(isLegal(pike));
        for (int i = 0; i < 50 && two.getHealthInstance() == health; i++) use(pike);
        assertEquals(health - 4, two.getHealthInstance());
    }

    /// A target is where it is relative to the card that targets it.
    @Test
    public void target_followsTheUser() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        final CardInstance front = newCard(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
        final TargetInstance target = TargetInstance.to(pike, front, null);
        assertTrue(target.isTarget(front));

        final Position left = Position.field(2, 3, CardRideState.NORMAL);
        engine.state.moveCard(pike, left, left);
        engine.updateLivingObjects();
        assertFalse(target.isTarget(front));
        assertTrue(target.isTarget(engine.state.field.getZoneAt(2, 4)));
        // From the other perspective, the front is the other direction.
        pike.setUser(SideID.TWO);
        assertTrue(target.isTarget(engine.state.field.getZoneAt(2, 2)));
    }

    /// Lanes with a usable action are available, whichever lane was selected before.
    @Test
    public void lanes_areAvailableWithAUsableAction() {
        engine.state.resolvedLanes = new ArrayList<>();
        newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3);
        newCard(CardDefinition.PikeTrooper, SideID.ONE, 4, 3); // Nothing to target
        newCard(CardDefinition.Raptor, SideID.TWO, 2, 4);
        assertEquals(List.of(2), engine.getAvailableLanes());
        assertNull(engine.state.selectedLane);

        engine.state.resolvedLanes.add(2);
        assertTrue(engine.getAvailableLanes().isEmpty());
    }

    /// A commander below 1 health stays destroyed, so they lose when it's checked for.
    @Test
    public void commander_staysDestroyedBelow1Health() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 5);
        final CommanderInstance two = engine.state.getCommander(SideID.TWO);
        two.setHealthInstance(4);
        for (int i = 0; i < 50 && two.getHealthInstance() == 4; i++) use(pike);
        assertEquals(0, two.getHealthInstance());
        assertTrue(two.isDestroyed());
        assertFalse(engine.state.getCommander(SideID.ONE).isDestroyed());
    }

    /* --- Wind Magician --- */
    // Strategic, if a card targets a zone(s) in this card's lane, except this card's zone,
    // unshroud this card and declare this card's lane -> change one of the targets in this card's declared lane to a different possible target.

    private CardInstance shroudedWindMagician(SideID side, int lane, int file) {
        final CardInstance magician = newCard(CardDefinition.WindMagician, side, lane, file);
        magician.setShrouded(true);
        magician.setFaceUp(false);
        return magician;
    }

    private static EffectInstance trigger(CardInstance magician) {
        return magician.getInstancedEffects().stream().filter(e -> e.getTypeInstance() == EffectType.Trigger).findFirst().orElseThrow();
    }

    /// Has the attacker target the zone, as if by the Target change of its action.
    private void target(CardInstance attacker, int lane, int file) {
        attacker.addTarget(TargetInstance.to(attacker, engine.state.field.getZoneAt(lane, file), action(attacker).getInstanceCost().stream()
            .filter(c -> c.getTypeInstance().getSimultType() == SimultType.Target).findFirst().orElseThrow()));
    }

    private boolean isTargeting(CardInstance attacker, int lane, int file) {
        return attacker.getTarget().stream().anyMatch(t -> t.isTarget(engine.state.field.getZoneAt(lane, file)));
    }

    /// Whether the trigger can be used in the strategic window.
    private boolean canTrigger(CardInstance magician) {
        engine.state.subTimingPoint = SubTimingPoint.S0;
        engine.state.isBetweenEffects = true;
        return engine.getAvailableEffects(List.of()).contains(trigger(magician));
    }

    private void useTrigger(CardInstance magician) {
        engine.resolveEffect(new Chooseable.GameChoice(trigger(magician), EventInfo.none()));
    }

    private List<EventInfo.ChangeTarget> changedTargets() {
        return room.getLog().getLog().stream().flatMap(List::stream)
            .flatMap(e -> e.info().allAs(EventInfo.ChangeTarget.class).stream()).toList();
    }

    /// The first event by that type of change, or -1.
    private static int indexOf(List<GameEvent> events, EffectChangeType type) {
        for (int i = 0; i < events.size(); i++) {
            if (events.get(i).getChange().map(c -> c.getTypeInstance() == type).orElse(false)) return i;
        }
        return -1;
    }

    @Test
    public void windMagician_triggersForATargetInItsLane() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        assertFalse(canTrigger(magician)); // Nothing is targeted
        target(pike, 3, 4);
        assertTrue(canTrigger(magician));
    }

    @Test
    public void windMagician_doesNotTriggerForAnotherLane() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        target(newCard(CardDefinition.PikeTrooper, SideID.ONE, 2, 3), 2, 4);
        assertFalse(canTrigger(magician));
    }

    @Test
    public void windMagician_doesNotTriggerForItsOwnZone() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        target(newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 4), 3, 5);
        assertFalse(canTrigger(magician));
    }

    /// The Pike Trooper can only target in front or behind, so the only different target is the other one.
    @Test
    public void windMagician_changesToADifferentPossibleTarget() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        target(pike, 3, 4);
        useTrigger(magician);

        assertFalse(magician.isShrouded()); // The cost
        assertEquals(1, changedTargets().size());
        assertEquals(1, pike.getTarget().size());
        assertTrue(isTargeting(pike, 3, 2));
        assertFalse(isTargeting(pike, 3, 4));
    }

    /// Only "one of the targets", even if there are more in the lane.
    @Test
    public void windMagician_changesOnlyOneTarget() {
        for (long seed = 1; seed <= 20; seed++) {
            setup(seed);
            final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
            final CardInstance other = newCard(CardDefinition.PikeTrooper, SideID.TWO, 3, 1);
            target(pike, 3, 4);
            target(other, 3, 2);
            useTrigger(magician);
            assertEquals(1, changedTargets().size());
        }
    }

    /// The attacker targets a zone in lanes 1 and 3, but only the one in lane 3 is in the declared lane.
    @Test
    public void windMagician_doesNotChangeTargetsOutsideItsLane() {
        for (long seed = 1; seed <= 20; seed++) {
            setup(seed);
            final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 2);
            // Can target files 4 and 5 of lanes 1 and 3, so there's always a different possible target
            final CardInstance attacker = newCard(CardDefinition.BombardWagon, SideID.ONE, 2, 3);
            target(attacker, 1, 4);
            target(attacker, 3, 4);
            useTrigger(magician);
            assertTrue(isTargeting(attacker, 1, 4), "Seed " + seed + " changed the target in lane 1");
            assertFalse(isTargeting(attacker, 3, 4), "Seed " + seed + " didn't change the target in lane 3");
        }
    }

    /// Uses a whole attack, which the Wind Magician may respond to between its cost and effect.
    /// It may also respond after the damage, which is too late to redirect it.
    @Test
    public void windMagician_redirectsAnAttack() {
        boolean redirected = false, notRedirected = false;
        for (long seed = 1; seed <= 60 && !(redirected && notRedirected); seed++) {
            setup(seed);
            final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
            final CardInstance front = newCard(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
            final CardInstance behind = newCard(CardDefinition.BombardWagon, SideID.ONE, 3, 2);
            use(pike);

            final List<EventInfo.ChangeTarget> changed = changedTargets();
            assertTrue(changed.size() <= 1, "Seed " + seed + " changed the target " + changed.size() + " times");
            assertNotEquals(front.getHealthInstance() < 5, behind.getHealthInstance() < 5, "Seed " + seed + " didn't damage exactly 1 card");
            final CardInstance damaged = front.getHealthInstance() < 5 ? front : behind;
            assertEquals(changed.isEmpty(), magician.isShrouded());

            final List<GameEvent> events = room.getLog().getLog().stream().flatMap(List::stream).toList();
            final int change = indexOf(events, EffectChangeType.ChangeToAnotherValidTarget);
            final int damage = indexOf(events, EffectChangeType.Damage);
            assertTrue(damage >= 0);
            if (!changed.isEmpty() && change < damage) {
                assertTrue(changed.getFirst().after().equals(damaged.getInstancePosition()));
                assertFalse(changed.getFirst().before().equals(damaged.getInstancePosition()));
                redirected = true;
            } else {
                if (!changed.isEmpty()) assertTrue(changed.getFirst().before().equals(damaged.getInstancePosition()));
                notRedirected = true;
            }
        }
        assertTrue(redirected);
        assertTrue(notRedirected);
    }

    /// The declared lane is only for that use.
    @Test
    public void windMagician_declaresItsLaneOnlyForOneUse() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        target(newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3), 3, 4);
        useTrigger(magician);
        assertTrue(room.getLog().getLog().stream().flatMap(List::stream).anyMatch(e -> e.info().has(EventInfo.DeclaredZones.class)));
        assertTrue(magician.getDeclaredZones().isEmpty());
    }

    /* --- Target Unshroud (CR15.3) --- */

    private CardInstance shrouded(CardDefinition definition, SideID side, int lane, int file) {
        final CardInstance card = newCard(definition, side, lane, file);
        card.setShrouded(true);
        card.setFaceUp(false);
        return card;
    }

    private List<GameEvent> events() { return room.getLog().getLog().stream().flatMap(List::stream).toList(); }

    /// Whether the Pike Trooper's first attack was on the zone in front of it.
    private boolean attackedFront(CardInstance pike) {
        return isTargeting(pike, pike.getInstancePosition().getLane(), pike.getInstancePosition().getFile() + 1);
    }

    /// Whether the zone or the card on it was chosen doesn't matter, since they're the same target (CR17.3.2).
    @Test
    public void targetUnshroud_beforeTheDamage() {
        int attacked = 0;
        for (long seed = 1; seed <= 40; seed++) {
            setup(seed);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
            final CardInstance wagon = shrouded(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
            use(pike);

            if (!attackedFront(pike)) {
                assertTrue(wagon.isShrouded(), "Seed " + seed + " unshrouded a card that wasn't targeted");
                continue;
            }
            attacked++;
            assertFalse(wagon.isShrouded(), "Seed " + seed + " didn't unshroud the target");
            assertTrue(wagon.isFaceUp());
            assertEquals(2, wagon.getHealthInstance());
            final int unshroud = indexOf(events(), EffectChangeType.targetUnshroud);
            assertTrue(unshroud >= 0);
            assertTrue(unshroud < indexOf(events(), EffectChangeType.Damage));
        }
        assertTrue(attacked > 0);
    }

    /// Wind Magician's Unshroud moves it left or right, which is before the damage, so it isn't hit.
    @Test
    public void targetUnshroud_resolvesItsUnshroudFirst() {
        int attacked = 0;
        for (long seed = 1; seed <= 40; seed++) {
            setup(seed);
            final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
            final CardInstance magician = shrouded(CardDefinition.WindMagician, SideID.TWO, 3, 4);
            use(pike);
            if (!attackedFront(pike)) continue;

            attacked++;
            assertFalse(magician.isShrouded(), "Seed " + seed + " didn't unshroud the target");
            assertNotEquals(3, magician.getInstancePosition().getLane(), "Seed " + seed + " didn't move the Wind Magician");
            assertEquals(4, magician.getInstancePosition().getFile());
            assertFalse(magician.isDestroyed());
            assertEquals(1, magician.getHealthInstance());
        }
        assertTrue(attacked > 0);
    }

    /// Wind Magician unshrouds itself for its trigger, so it also moves, but after the lane is declared.
    @Test
    public void windMagician_resolvesItsUnshroudBetweenCostAndEffect() {
        final CardInstance magician = shroudedWindMagician(SideID.TWO, 3, 5);
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        target(pike, 3, 4);
        useTrigger(magician);
        assertNotEquals(3, magician.getInstancePosition().getLane());
        assertTrue(isTargeting(pike, 3, 2));
    }

    /// A card is destroyed by more damage than it has health, rather than displaced as if it had Ethereal Counters.
    @Test
    public void action_destroysWithMoreDamageThanHealth() {
        final CardInstance pike = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        final CardInstance magician = newCard(CardDefinition.WindMagician, SideID.TWO, 3, 4);
        for (int i = 0; i < 50 && !magician.isDestroyed(); i++) use(pike);
        assertTrue(magician.isDestroyed());
        assertEquals(-1, indexOf(events(), EffectChangeType.systemDisplace));
        assertNotEquals(BoardLocation.DISPLACED_PILE_TWO, magician.getInstancePosition().getBoardLocation());
    }

    /// Bombard Wagon targets 3 times, but can only unshroud the same card once.
    @Test
    public void targetUnshroud_onlyOncePerCard() {
        for (long seed = 1; seed <= 40; seed++) {
            setup(seed);
            final CardInstance attacker = newCard(CardDefinition.BombardWagon, SideID.ONE, 2, 3);
            final CardInstance wagon = shrouded(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
            use(attacker);
            final long unshrouds = events().stream().filter(e -> e.info().has(EventInfo.Unshroud.class)).count();
            assertEquals(isTargeting(attacker, 3, 4) ? 1L : 0L, unshrouds, "Seed " + seed);
            assertEquals(unshrouds == 0, wagon.isShrouded());
        }
    }

    /// Only Effects that deal damage unshroud what they target (CR15.3.1), and only by targeting (CR15.3.2).
    @Test
    public void targetUnshroud_needsATargetAndDamage() {
        final CardInstance wagon = shrouded(CardDefinition.BombardWagon, SideID.TWO, 3, 4);
        final CardInstance user = newCard(CardDefinition.PikeTrooper, SideID.ONE, 3, 3);
        // Targets without damage
        resolveEffect(user, List.of(Target.of(TargetType.ShroudedCards)), List.of());
        assertEquals(1, user.getTarget().size());
        assertTrue(wagon.isShrouded());
        // Damage without a target
        resolveEffect(user, List.of(), List.of(EffectChange.of(EffectChangeType.DamageAll, TargetType.ShroudedCards, 1)));
        assertEquals(4, wagon.getHealthInstance());
        assertTrue(wagon.isShrouded());
    }

    private void resolveEffect(CardInstance user, List<EffectChange> cost, List<EffectChange> effect) {
        engine.resolveEffect(new Chooseable.GameChoice(new EffectInstance(
            Effect.FIELD_ACTIVATABLE("Test", new ArrayList<>(), new ArrayList<>(cost), new ArrayList<>(effect)),
            user, 0, engine.state.nextEffectID), EventInfo.none()));
    }
}
