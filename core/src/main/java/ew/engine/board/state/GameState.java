package ew.engine.board.state;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.commanderInstance.PileType;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;
import ew.engine.resolver.MatchFormat;
import ew.engine.resolver.log.GameEvent;
import ew.playerData.CardStored;
import ew.playerData.Commander;
import ew.playerData.Deck;
import ew.server.controller.Chooseable;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * The complete, authoritative state of one match: the shared board, both commanders, and the
 * global turn bookkeeping. This object holds GROUND TRUTH.
 * There are NO legality checks in this class, or any object this class uses, just getters and setters.
 * From any gamestate, the resolver should be able to determine the next action that needs to be taken.
 */
public final class GameState {

    /// gamestate is 0, commander 1 is 1, commander 2 is 2
    public final AtomicInteger nextLivingID = new AtomicInteger(1);
    /// No change can be ID 0.
    public final AtomicInteger nextEffectID = new AtomicInteger(1);
    /// No card can be Priority 0.
    public final AtomicInteger nextPriority = new AtomicInteger(500);
    public final MatchFormat format;
    public boolean gameGoing = false;
    public List<GameResult> gameResult = null;

    public final Field field;
    public final CommanderInstance playerOne;
    public final CommanderInstance playerTwo;

    public int turn = 0;
    public Phase phase = Phase.SETUP;
    public MainTimingPoint mainTimingPoint = MainTimingPoint.D0;
    public SubTimingPoint subTimingPoint = SubTimingPoint.NONE;
    public final List<Phase> originalPhaseOrder = List.of(Phase.DRAW, Phase.BUILD, Phase.COMBAT, Phase.AFTERMATH);
    public List<Phase> phaseOrderInstance = new ArrayList<>(originalPhaseOrder); // phases can be added, so this is instanced

    /** What's JUST HAPPENED in the gamestate, as a list of change changes. Applies for Triggers.
     * Simultaneous Effects are put into the same list. */
    public List<List<GameEvent>> justHappened = new ArrayList<>();
    /** Stores effectChange that last for an amount of time. */
    public List<ContinuousInstance> durationContinuous = new ArrayList<>();

    // For Build substate
    /** Who receives the FIRST Opportunity to Play this turn; alternates each turn (CR6.2.1). */
    public CommanderInstance firstOpportunity;
    /** Who currently holds the Opportunity to Play during Build (CR8). */
    public CommanderInstance opportunityHolder;
    /** The current commander with a choice to do something in a Trigger Chain. Changes with each selection. */
    public CommanderInstance triggerOpportunity; // Resets to the player who has the first opportunity
    public int triggerChainLength = 0; // Set to the number of triggers chosen for the current trigger chain
    /** Who passed first in the final consecutive passes; picks the first lane in Combat (CR10.1.1). */
    public CommanderInstance firstToPass = null;

    // For Combat substate. Null while it's not the combat phase.
    public CommanderInstance laneSelector = null;
    public Integer selectedLane = null;
    public List<Integer> resolvedLanes = null;
    public List<Chooseable.GameChoice> playerOneRemainingActionList = null;
    public List<Chooseable.GameChoice> playerTwoRemainingActionList = null;
    public List<Chooseable.GameChoice> playerOneChosenActionList = null;
    public List<Chooseable.GameChoice> playerTwoChosenActionList = null;

    /** Most effects can't be used between the cost and change of another change,
     * except strategic triggers and continuous. */
    public boolean isBetweenEffects = false;
    public boolean isInTriggerChain = false;

    /** Also initializes commander decks. */
    public GameState(MatchFormat format, Commander goingFirst, Deck goingFirstDeck, Commander goingSecond, Deck goingSecondDeck) {
        this.format = format;
        this.playerOne = new CommanderInstance(goingFirst, nextLivingID, nextEffectID);
        for (Map.Entry<CardStored, Integer> entry : goingFirstDeck.getCards().entrySet()) {
            for (int i = entry.getValue(); i > 0; i--) {
                playerOne.getDeck().contents.add(CardInstance.of(playerOne, entry.getKey(), nextLivingID, nextEffectID));
            }
        }

        this.playerTwo = new CommanderInstance(goingSecond, nextLivingID, nextEffectID);
        for (Map.Entry<CardStored, Integer> entry : goingSecondDeck.getCards().entrySet()) {
            for (int i = entry.getValue(); i > 0; i--) {
                playerTwo.getDeck().contents.add(CardInstance.of(playerTwo, entry.getKey(), nextLivingID, nextEffectID));
            }
        }
        field = new Field(nextLivingID);

        this.firstOpportunity = playerOne;
        this.opportunityHolder = playerOne;
        this.triggerOpportunity = playerOne;
    }

    /// Returns commander ONE given 0, and commander TWO given 1.
    public CommanderInstance getCommander(int id) { if (id == 0) return playerOne; else if (id == 1) return playerTwo;
        else throw new IllegalArgumentException("Invalid int (" + id + ") for getCommander."); }
    public CommanderInstance getCommander(SideID id) { if (id == SideID.ONE) return playerOne; if (id == SideID.TWO) return playerTwo;
        else throw new IllegalArgumentException("Invalid SideID (" + id + ") for getCommander."); }
    public Commander getWinner() { return gameResult == null ? null : gameResult.stream().filter(e -> e.commanderResult() == GameResultType.WIN)
        .map(GameResult::commanderInGame).findFirst().orElse(null); }

    /** Sets selectedLane, resolvedLanes, playerOneRemainingActionList, and playerTwoRemainingActionList to null. */
    public void resetCombatSubstate() {
        selectedLane = null; resolvedLanes = null;
        playerOneRemainingActionList = null; playerTwoRemainingActionList = null;
        this.playerTwoChosenActionList = null; this.playerOneChosenActionList = null;}
    public void setGameResult(List<GameResult> result) { this.gameResult = result; }

    /**
     * Removes a card from its old position,
     * adds the card to the given position,
     * and updates the card's position. (There isn't ever a case where the position wouldn't be updated).
     * @param undisplacementPosition At the end of each change, a card's position
     *                               is changed to it's undisplacement position. If you want to stay in
     *                               the moved position, then this should be the same as {@code newPosition}.
     * @throws IllegalStateException if the card wasn't removed from its original position
     */
    public void moveCard(CardInstance card, Position newPosition, Position undisplacementPosition) throws IllegalStateException {
        if (card.getInstancePosition().getBoardLocation() == BoardLocation.FIELD) {
            if (newPosition.getBoardLocation() == BoardLocation.FIELD) {
                if (!field.moveCard(card, newPosition, undisplacementPosition)) {
                    throw new IllegalStateException("Card " + card + " not removed from previous field position.");
                }
            }
            else {
                field.removeCard(card.getInstanceID());
                getPileCommander(card, newPosition.getBoardLocation()).moveCard(card, newPosition, undisplacementPosition);
            }
        }
        else {
            if (newPosition.getBoardLocation() == BoardLocation.FIELD) {
                getPileCommander(card, card.getInstancePosition().getBoardLocation()).removeCard(card, card.getInstancePosition().getBoardLocation());
                field.moveCard(card, newPosition, undisplacementPosition);
            }
            else {
                final CommanderInstance from = getPileCommander(card, card.getInstancePosition().getBoardLocation());
                final CommanderInstance to = getPileCommander(card, newPosition.getBoardLocation());
                if (from != to) { // Like drawing from an opponent's deck
                    from.removeCard(card, card.getInstancePosition().getBoardLocation());
                    card.setPosition(Position.NOWHERE()); // Already removed, so the other commander just adds it
                }
                if (!to.moveCard(card, newPosition, undisplacementPosition)) {
                    throw new IllegalStateException("Card " + card + " not removed from original pile / hand position.");
                }
            }
        }
    }

    /** @return the commander with the pile at the location, which isn't always the card's user. The card's user if it's not a pile. */
    private CommanderInstance getPileCommander(CardInstance card, BoardLocation location) {
        if (location.isOne()) return playerOne;
        if (location.isTwo()) return playerTwo;
        return getCommander(card.getUser());
    }

    /** Removes the given card from the game. It just removes the card. */
    public void removeFromGame(CardInstance card) {
        if (card.getInstancePosition().getBoardLocation() == BoardLocation.FIELD) {
            field.removeCard(card.getInstanceID());
        }
        else {
            getPileCommander(card, card.getInstancePosition().getBoardLocation()).removeCard(card, card.getInstancePosition().getBoardLocation());
        }
    }
    public List<CardInstance> getCards() {
        final List<CardInstance> cards = new ArrayList<>(192);
        addCards(cards);
        cards.sort(DECREASING_PRIORITY); // goes through decreasing priority
        return Collections.unmodifiableList(cards);
    }
    public List<CommanderInstance> getCommanders() {
        return new ArrayList<>(List.of(playerTwo, playerOne)); // priority backwards
    }
    /// Doesn't return uninitialized zones.
    public List<ZoneInstance> getZones() {
        return field.getZones().stream()
            .sorted(Comparator.comparingInt(LivingObject::getPriority).reversed())
            .toList();
    }
    /** Returns LivingObjects in decreasing Priority */
    public List<LivingObject> getLivingObjects() {
        return getLivingObjects(l -> true);
    }

    private static final Comparator<LivingObject> DECREASING_PRIORITY = (a, b) -> Integer.compare(b.getPriority(), a.getPriority());

    /// Adds every card, in no particular order. So that lists with more than cards only have to be sorted once.
    private void addCards(List<? super CardInstance> addTo) {
        for (ZoneInstance zone : field.getZones()) addTo.addAll(zone.getCards());
        for (CommanderInstance commander : List.of(playerOne, playerTwo)) {
            for (Pile pile : commander.getPiles()) addTo.addAll(pile.contents);
        }
    }

    /** Returns LivingObjects in decreasing Priority */
    public List<LivingObject> getLivingObjects(Predicate<LivingObject> filter) {
        final List<LivingObject> living = new ArrayList<>(256);
        addCards(living);
        living.add(playerTwo);
        living.add(playerOne);
        living.addAll(field.getZones());
        living.removeIf(l -> !filter.test(l));
        living.sort(DECREASING_PRIORITY);
        return Collections.unmodifiableList(living);
    }

    public EffectChangeInstance getEffectChange(int id) { return getEffectChanges(e -> e.getEffectID() == id).getFirst(); }

    public List<EffectChangeInstance> getEffectChanges() {
        return getEffectChanges(e -> true);
    }

    public List<EffectChangeInstance> getEffectChanges(Predicate<EffectChangeInstance> filter) {
        return getLivingObjects().stream()
            .flatMap(obj -> obj.getInstancedEffects().stream().map(EffectInstance::getInstanceEffectChanges))
            .flatMap(List::stream)
            .filter(filter)
            .toList();
    }

    public List<EffectInstance> getInstancedEffects() {
        return getInstancedEffects(e -> true);
    }

    public List<EffectInstance> getInstancedEffects(Predicate<EffectInstance> filter) {
        return getLivingObjects().stream()
            .flatMap(obj -> obj.getInstancedEffects().stream())
            .filter(filter)
            .toList();
    }

    /** May return null. */
    public LivingObject getLivingObject(int instanceID) {
        if (instanceID == 0) return null;
        for (LivingObject check : getLivingObjects()) if (check.getInstanceID() == instanceID) return check;
        return null;
    }
    /**
     * Returns a List of LivingObject whose originalID is the same.
     * Use for "Exclusive" which checks across all cards with the same type.
     */
    public List<LivingObject> getAllOriginalLiving(CardDefinition original) {
        List<LivingObject> originals = new ArrayList<>();
        for (LivingObject check : getLivingObjects()) if (check.original().equals(original)) originals.add(check);
        return originals;
    }

    public CardInstance getCard(int cardID) {
        for (CardInstance card : getCards()) if (card.getInstanceID() == cardID) return card;
        throw new IllegalArgumentException("CardID not found: " + cardID);
    }

    public Pile getPile(BoardLocation pileLocation) {
        for (Pile pile : getPiles()) {
            if (pile.position.getBoardLocation() == pileLocation) {
                return pile;
            }
        }
        throw new IllegalStateException("Given boardLocation " + pileLocation + " doesn't exist.");
    }

    public List<Pile> getPiles() {
        return Stream.of(getCommanders())
            .flatMap(List::stream)
            .map(CommanderInstance::getPiles)
            .flatMap(List::stream)
            .toList();
    }

    /// Returns the pile associated with the BoardLocation of the position given. If none exist, returns null.
    public Pile getPile(Position position) {
        return getPiles().stream().filter(p -> p.position.getBoardLocation() == position.getBoardLocation())
            .findFirst().orElse(null);
    }

    /// Returns the pile with the {@code type} on the side given.
    public Pile getPile(PileType type, SideID side) {
        return getCommander(side).getPiles().stream().filter(p -> p.type == type)
            .findFirst().orElse(null);
    }

    /**
     * Throws an exception if any of the following are true:
     * 1. More than 2 of the same livingObject or change exist (have the same instanceID)
     * 2. More than 2 LivingObject have the same priority
     * 3. More than 2 cards are in a zonePlacedOn or 2 cards are in a zonePlacedOn and aren't a rider / rode pair
     * 4. A card's attribute is "None"
     * 5. A card in a pile / the hand has a controller other than SideID.Neutral
     * 6. A card has the incorrect BoardPosition for where it is (e.g. a card's Position variable having HAND_ONE while its on the field.)
     */
    public void checkLegalGamestate() {
        // 1 & 2. The key is the instanceID, the value is the Priority
        {
            Map<Integer, Integer> checkedObjects = new HashMap<>();
            for (LivingObject check : getLivingObjects()) {
                if (checkedObjects.containsKey(check.getInstanceID()))
                    throw new IllegalStateException("InstanceID of " + check.getNameInstance() + ", " + check.getInstanceID() + ", conflicts with another LivingObject.");
                if (checkedObjects.containsValue(check.getPriority()))
                    throw new IllegalStateException("Priority of " + check.getNameInstance() + ", " + check.getPriority() + ", conflicts with another LivingObject.");
                checkedObjects.put(check.getInstanceID(), check.getPriority());

                // Card checks
                if (check instanceof CardInstance) {
                    // 4
                    if (check.getInstanceAttribute() == CardAttribute.none)
                        throw new IllegalStateException("Card attribute of a card, " + check.getNameInstance() + ", is none.");
                    // 6

                    // 5
                    if (!check.getInstancePosition().getBoardLocation().isField()
                    && check.getController() != SideID.NEUTRAL)
                        throw new IllegalStateException("Controller of a card not on the field, " + check.getNameInstance() + ", is not SideID.Neutral.");
                }
            }
        }

        {
            Map<Integer, Boolean> checkedEffects = new HashMap<>();
            for (EffectInstance check : getInstancedEffects()) {
                if (checkedEffects.containsKey(check.getEffectID()))
                    throw new IllegalStateException("InstanceID of " + check + " conflicts with another effect.");
                checkedEffects.put(check.getEffectID(), true);
            }
        }

        // 3.
        checkZones();
    }

    /// Throws an exception if the board has invalid zones.
    private void checkZones() {
        for (ZoneInstance zone : getZones()) {
            ZoneInstance checkZone = new ZoneInstance(zone.getInstancePosition(), zone.getType(), zone.getSide(), zone.getInstanceID());
            zone.getCards().forEach(checkZone::addCard);
            checkZone.getCards().removeIf(cardInstance -> !cardInstance.fieldOccupation());
            if (checkZone.getCards().size() > 2) throw new IllegalStateException("Zone " + checkZone + " has more than two cards.");
            if (checkZone.getCards().size() == 2) {
                if (checkZone.getCards().get(0).getInstancePosition().getRideState() == CardRideState.RIDER)
                    if (!(checkZone.getCards().get(1).getInstancePosition().getRideState() == CardRideState.RODE))
                        throw new IllegalStateException("Zone " + checkZone + " hsa a rider without a rode card.");
                else if (checkZone.getCards().get(0).getInstancePosition().getRideState() == CardRideState.RODE)
                    if (!(checkZone.getCards().get(1).getInstancePosition().getRideState() == CardRideState.RIDER))
                        throw new IllegalStateException("Zone " + checkZone + " has a rode card without a rider.");
                else throw new IllegalStateException("Zone " + checkZone + " has 2 cards without a rider or rode card.");
            }
        }
    }
}
