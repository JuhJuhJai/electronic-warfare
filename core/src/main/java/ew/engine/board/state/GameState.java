package ew.engine.board.state;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.zoneInstance.ZoneInstance;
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
    public final AtomicInteger nextPriority = new AtomicInteger(1);
    public final MatchFormat format;
    public boolean gameGoing = false;
    List<GameResult> gameResult;

    public final Field field;
    public final CommanderInstance playerOne;
    public final CommanderInstance playerTwo;

    public int turn = 0;
    public Phase phase = Phase.SETUP;
    public MainTimingPoint mainTimingPoint = MainTimingPoint.D0;
    public SubTimingPoint subTimingPoint = SubTimingPoint.NONE;
    public final List<Phase> originalPhaseOrder = List.of(Phase.DRAW, Phase.BUILD, Phase.COMBAT, Phase.AFTERMATH);
    List<Phase> phaseOrderInstance = new ArrayList<>(originalPhaseOrder); // phases can be added, so this is instanced

    /** Who receives the FIRST Opportunity to Play this turn; alternates each turn (CR6.2.1). */
    public CommanderInstance firstOpportunity;
    /** Who currently holds the Opportunity to Play during Build (CR8). */
    public CommanderInstance opportunityHolder;
    /** The current commander with a choice to do something in a Trigger Chain. Changes with each selection. */
    public CommanderInstance triggerOpportunity; // Resets to the player who has the first opportunity
    public CommanderInstance firstTriggerOpportunity; // There's a world where this is different from firstOpportunity.
    public int triggerChainLength = 0; // Set to the number of triggers chosen for the current trigger chain
    /** Who passed first in the final consecutive passes; picks the first lane in Combat (CR10.1.1). */
    public CommanderInstance firstToPass = null;
    public CommanderInstance winner = null;
    /** What's JUST HAPPENED in the gamestate, as a list of change changes. Applies for Triggers.
     * Simultaneous Effects are put into the same list. */
    List<List<GameEvent>> justHappened;
    /** Stores effectChange that last for an amount of time. This may  */
    List<ContinuousInstance> durationContinuous = new ArrayList<>();

    // For Combat substate (selected/resolved lanes, action lists). Null while it's not the combat phase.
    public Integer selectedLane;
    List<Integer> resolvedLanes;
    List<Chooseable.GameChoice> playerOneRemainingActionList;
    List<Chooseable.GameChoice> playerTwoRemainingActionList;
    List<Chooseable.GameChoice> playerOneChosenActionList;
    List<Chooseable.GameChoice> playerTwoChosenActionList;

    /** Most effects can't be used between the cost and change of another change, except triggers that unshroud and Continuous effects.*/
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
        this.firstTriggerOpportunity = playerOne;
    }

    /// Returns commander 1 given 0, and commander 2 given 1.
    public CommanderInstance getCommander(int id) { if (id == 0) return playerOne; else if (id == 1) return playerTwo;
        else throw new IllegalArgumentException("Invalid int (" + id + ") for getCommander."); }
    public CommanderInstance getCommander(SideID id) { if (id == SideID.ONE) return playerOne; if (id == SideID.TWO) return playerTwo;
        else throw new IllegalArgumentException("Invalid SideID (" + id + ") for getCommander."); }
    public List<Integer> getResolvedLanes() { return resolvedLanes; }
    public List<Chooseable.GameChoice> getPlayerOneRemainingActionList() { return playerOneRemainingActionList; }
    public List<Chooseable.GameChoice> getPlayerTwoRemainingActionList() { return playerTwoRemainingActionList; }
    public List<Chooseable.GameChoice> getPlayerOneChosenActionList() { return playerOneChosenActionList; }
    public List<Chooseable.GameChoice> getPlayerTwoChosenActionList() { return playerTwoChosenActionList; }

    public List<Phase> getPhaseOrderInstance()   { return phaseOrderInstance; }
    public List<List<GameEvent>> getJustHappened() { return justHappened; }
    public List<ContinuousInstance> getDurationContinuous() { return durationContinuous; }

    public AtomicInteger getNextLivingID() { return nextLivingID; }
    public AtomicInteger getNextEffectID() { return nextEffectID; }
    public AtomicInteger getPriority() { return nextPriority; }
    public List<GameResult> getGameResult() { return gameResult; }

    public void setWinner(CommanderInstance winner)        { this.winner = winner; }
    public void setSelectedLane(int laneSelection) { this.selectedLane = laneSelection; }
    public void setResolvedLanes(List<Integer> lanes) { this.resolvedLanes = lanes; }
    public void addResolvedLane(int lane) { this.resolvedLanes.add(lane); }
    public void setPlayerOneRemainingActionList(List<Chooseable.GameChoice> actionList) { this.playerOneRemainingActionList = actionList; }
    public void setPlayerTwoRemainingActionList(List<Chooseable.GameChoice> actionList) { this.playerTwoRemainingActionList = actionList; }
    /** Removes the first action from both player's action lists and adds it to the history of the action lists. */
    public void removeOneAction() {
        if (!playerOneRemainingActionList.isEmpty()) {
            this.playerOneChosenActionList.add(playerOneRemainingActionList.getFirst());
            this.playerOneRemainingActionList.removeFirst();
        }
        if (!playerTwoRemainingActionList.isEmpty()) {
            this.playerTwoChosenActionList.add(playerTwoRemainingActionList.getFirst());
            this.playerTwoRemainingActionList.removeFirst();
        }
    }
    /** Sets every action list to null. */
    public void clearActionList() { this.playerOneRemainingActionList = null; this.playerTwoRemainingActionList = null; this.playerTwoChosenActionList = null; this.playerOneChosenActionList = null; }

    public void setOriginalPhaseOrder(ArrayList<Phase> phaseOrderInstance) { this.phaseOrderInstance = phaseOrderInstance; }
    public void addJustHappened(List<GameEvent> simultaneousEffects) { justHappened.add(simultaneousEffects); }
    public void addJustHappened(GameEvent effect) { justHappened.add(List.of(effect)); }
    public void clearJustHappened() { this.justHappened = new ArrayList<>(); }
    public void setActiveDuration(List<ContinuousInstance> newEffects) { this.durationContinuous = newEffects; }
    /** Sets selectedLane, resolvedLanes, playerOneRemainingActionList, and playerTwoRemainingActionList to null. */
    public void resetCombatSubstate() { selectedLane = null; resolvedLanes = null; playerOneRemainingActionList = null; playerTwoRemainingActionList = null; }
    public void setGameResult(List<GameResult> result) { this.gameResult = result; }

    /**
     * Removes a card from its old position,
     * adds the card to the given position,
     * and updates the card's position. (There isn't ever a case the position wouldn't be updated).
     * Throws an IllegalStateException if the card wasn't removed from its original position.
     * @param undisplacementPosition At the end of each change, a card's position
     *                                  is changed to it's undisplacement position. If you want to stay in
     *                                  the moved position, then this should be {@code true}.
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
                getCommander(card.getUser()).moveCard(card, newPosition, undisplacementPosition);
            }
        }
        else {
            if (newPosition.getBoardLocation() == BoardLocation.FIELD) {
                getCommander(card.getUser()).removeCard(card, card.getInstancePosition().getBoardLocation());
                field.moveCard(card, newPosition, undisplacementPosition);
            }
            else if (!getCommander(card.getUser()).moveCard(card, newPosition, undisplacementPosition)) {
                throw new IllegalStateException("Card " + card + " not removed from original pile / hand position.");
            }
        }
    }

    /** Removes the given card from the game. It just removes the card. */
    public void removeFromGame(CardInstance card) {
        if (card.getInstancePosition().getBoardLocation() == BoardLocation.FIELD) {
            field.removeCard(card.getInstanceID());
        }
        else {
            getCommander(card.getUser()).removeCard(card, card.getInstancePosition().getBoardLocation());
        }
    }

    /** Returns null if the effectTargetID isn't found. */
    public EffectChangeInstance getChange(int effectID) {
        try {
            return getEffectChanges().stream()
                .filter(c -> c.getEffectID() == effectID)
                .findAny().orElseThrow();
        } catch (NoSuchElementException e) {
            return null;
        }
    }
    public List<EffectChangeInstance> getEffectChanges() {
        return getLivingObjects().stream()
            .flatMap(obj -> obj.getInstancedEffects().stream().map(EffectInstance::getInstanceEffectChanges))
            .flatMap(List::stream)
            .toList();
    }
    public EffectInstance getInstancedEffect(int effectID) {
        for (EffectInstance effect : getInstancedEffects()) {
            if (effect.getEffectID() == effectID) return effect;
        }
        throw new IllegalArgumentException("No change has ID: " + effectID);
    }
    public List<EffectInstance> getInstancedEffects() {
        return getLivingObjects().stream()
            .flatMap(obj -> obj.getInstancedEffects().stream())
            .toList();
    }
    public List<CardInstance> getCards() {
        return Stream.of(field.getCards(), playerOne.getCards(), playerTwo.getCards())
            .flatMap(List::stream)
            .sorted(Comparator.comparingInt(LivingObject::getPriority).reversed()) // goes through decreasing priority
            .toList();
    }
    public List<CommanderInstance> getCommanders() {
        return new ArrayList<>(List.of(playerTwo, playerOne)); // priority backwards
    }
    /// Doesn't return uninitialized zones.
    public List<ZoneInstance> getZones() {
        return field.getZones().stream()
            .filter(Objects::nonNull)
            .sorted(Comparator.comparingInt(LivingObject::getPriority).reversed())
            .toList();
    }
    /** Returns LivingObjects in decreasing Priority */
    public List<LivingObject> getLivingObjects() {
        return Stream.of(getCards(), getCommanders(), getZones())
            .flatMap(List::stream)
            .map(LivingObject::getSelf)
            .sorted(Comparator.comparingInt(LivingObject::getPriority).reversed())
            .toList();
    }

    public List<LivingObject> getLivingObjects(Predicate<LivingObject> filter) {
        return getLivingObjects().stream().filter(filter).toList();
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
        // 1 & 2. the key is the instanceID, the value is the Priority
        {
            HashMap<Integer, Integer> checkedObjects = new HashMap<>();
            for (LivingObject check : getLivingObjects()) {
                if (checkedObjects.containsKey(check.getInstanceID()))
                    throw new IllegalStateException("InstanceID of " + check.getNameInstance() + ", " + check.getInstanceID() + ", conflicts with another LivingObject.");
                if (checkedObjects.containsValue(check.getPriority()))
                    throw new IllegalStateException("Priority of " + check.getNameInstance() + ", " + check.getPriority() + ", conflicts with another LivingObject.");
                checkedObjects.put(check.getInstanceID(), check.getPriority());
            }
        }

        {
            HashMap<Integer, Boolean> checkedEffects = new HashMap<>();
            for (EffectInstance check : getInstancedEffects()) {
                if (checkedEffects.containsKey(check.getEffectID()))
                    throw new IllegalStateException("InstanceID of " + check + " conflicts with another change.");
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
            checkZone.getCards().removeIf(cardInstance -> !cardInstance.isOccupying());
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
