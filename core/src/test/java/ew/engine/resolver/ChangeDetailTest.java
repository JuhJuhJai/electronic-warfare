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
import ew.engine.cards.effects.Condition;
import ew.engine.cards.effects.Effect;
import ew.engine.cards.effects.ChangeDetail;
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

/// Details with more than one thing in them, the cards that use those, and original effects being added back.
public class ChangeDetailTest {
    private Engine engine;
    private CommanderInstance one;
    private final List<GameEvent> events = new ArrayList<>();

    public ChangeDetailTest() { setup(1, 20); }

    private void setup(long seed, int material) {
        RandomMatchTest.RandomRoom room = new RandomMatchTest.RandomRoom(seed);
        engine = room.getEngine();
        one = engine.state.getCommander(SideID.ONE);
        engine.state.gameGoing = true;
        engine.state.turn = 1;
        events.clear();
        room.getLog().addEvent(List.of(GameEvent.startOfResolution(engine.state)));
        engine.state.firstOpportunity = one;
        engine.state.opportunityHolder = one;
        assertNotNull(one);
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

    private static BoardLocation at(CardInstance card) { return card.getInstancePosition().getBoardLocation(); }

    // --- Searching ---
    @Test
    public void and_hasBoth() {
        final ChangeDetail detail = EffectChangeType.WouldBeNegatedExceptByContinuousDestroyThisCard.getDetail();
        assertTrue(detail.has(ChangeDetail.ChangeInstead.class));
        assertTrue(detail.has(ChangeDetail.AffectsEffect.class));
        assertFalse(detail.has(ChangeDetail.DirectDamage.class));
        // Itself, and both of the details in it
        assertEquals(3, detail.allAs(ChangeDetail.class).size());
    }

    /// The details of the change it's from aren't its own.
    @Test
    public void replacementChange_doesNotHaveTheDetailOfWhatItReplaces() {
        final ChangeDetail detail = EffectChangeType.PlaceUsingHandAndSelf.getDetail();
        assertTrue(detail.has(ChangeDetail.AndUsingSelf.class));
        assertFalse(detail.has(ChangeDetail.PlaceUsing.class));
    }

    // --- Circuit Breaker ---
    /// Any card with the effects of Circuit Breaker, since it isn't one of the constants in CardDefinition.
    private CardInstance circuitBreaker() {
        final CardInstance card = onField(CardDefinition.IronSmelter, 1, 1);
        card.getInstancedEffects().add(new EffectInstance(Effect.FIELD_CONSTANT_CONTINUOUS("Destroy this card instead",
            EffectChange.of(EffectChangeType.WouldBeNegatedExceptByContinuousDestroyThisCard, TargetType.CardsYouControl)),
            card, 0, engine.state.nextEffectID));
        card.getInstancedEffects().add(new EffectInstance(Effect.CONSTANT_CONTINUOUS("Add this card to your hand instead",
            Condition.inPosition(TargetType.DestroyedCardsOnField),
            EffectChange.of(EffectChangeType.YouWouldNegateTargetAddThisCardToHand, TargetType.CardsYouDontOwn)),
            card, 0, engine.state.nextEffectID));
        return card;
    }

    private CardInstance opponents(CardInstance card) {
        card.setUser(SideID.TWO);
        card.setController(SideID.TWO);
        return card;
    }

    private void negate(LivingObject user, LivingObject target) {
        final EffectChangeInstance negate = change(user, EffectChangeType.Negate, 1, TargetType.Target);
        final Chooseable.GameChoiceChange choice = new Chooseable.GameChoiceChange(negate, ChangeInfo.Target(target));
        engine.resolveSimultaneous(List.of(new Engine.ResolvingChange(choice, engine.getActiveContinuous(List.of(events)))), events);
    }

    /// "If a card you control would be negated by a non-continuous Effect, destroy this card instead."
    @Test
    public void circuitBreaker_destroyedInsteadOfNegation() {
        final CardInstance breaker = circuitBreaker();
        final CardInstance trooper = onField(CardDefinition.PikeTrooper, 3, 1);
        final CardInstance opponent = opponents(onField(CardDefinition.PikeTrooper, 3, 5));

        negate(opponent, trooper);
        assertFalse(trooper.isNegated());
        assertTrue(breaker.isDestroyed());
    }

    /// "While this card is destroyed, if you would negate a card you don't own, add this card to your hand instead."
    @Test
    public void circuitBreaker_addedToHandInsteadOfNegating() {
        final CardInstance breaker = circuitBreaker();
        assertTrue(resolve(change(breaker, EffectChangeType.Destroy, 1, TargetType.Self)));
        assertTrue(breaker.isDestroyed());
        final CardInstance trooper = onField(CardDefinition.PikeTrooper, 3, 1);
        final CardInstance opponent = opponents(onField(CardDefinition.PikeTrooper, 3, 5));
        opponent.setOwnerInstance(SideID.TWO);

        negate(trooper, opponent);
        assertFalse(opponent.isNegated());
        assertEquals(one.getHand().position.getBoardLocation(), at(breaker));
        // It stays there, rather than being sent to the destroyed pile at the end of the trigger chain.
        engine.resolveTriggerChains();
        assertEquals(one.getHand().position.getBoardLocation(), at(breaker));
    }

    // --- Adding back originals ---
    @Test
    public void removedOriginals_areAddedBack() {
        final CardInstance card = onField(CardDefinition.SacrificialImp, 1, 1);
        final List<Integer> ids = card.getInstancedEffects().stream().map(EffectInstance::getOriginalID).toList();
        card.getInstancedEffects().remove(1); // An Effect
        card.getInstancedEffects().get(0).getInstanceEffectChanges().clear(); // A change
        card.getInstancedEffects().get(1).getInstanceConditions().clear(); // A condition
        resolve(change(one, EffectChangeType.GainMaterial, 1, TargetType.Self)); // Continuous are resolved after anything

        // In the same order
        assertEquals(ids, card.getInstancedEffects().stream().map(EffectInstance::getOriginalID).toList());
        for (EffectInstance e : card.getInstancedEffects()) {
            assertEquals(e.original().getEffectChanges().size(), e.getInstanceEffectChanges().size());
            assertEquals(e.original().getConditions().size(), e.getInstanceConditions().size());
        }
    }
}
