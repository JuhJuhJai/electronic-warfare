package ew.engine.resolver;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.*;
import ew.engine.board.state.*;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.board.zoneInstance.ZoneType;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.cards.effects.*;
import ew.engine.resolver.info.ChangeInfo;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.engine.resolver.view.FullGameStateView;
import ew.playerData.CardModifier;
import ew.playerData.Commander;
import ew.playerData.Deck;
import ew.server.controller.Chooseable;
import ew.server.controller.Controller;
import ew.server.controller.RandomControllerInstance;
import ew.server.room.Room;

import java.lang.module.ResolutionException;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.random.RandomGenerator;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Creates a GameState and returns the winning commander of the game.
 */
@SuppressWarnings("BooleanMethodIsAlwaysInverted")
public class Engine {
    // Engine, along with VariableGameNum, should be the only thing that enact rules from
    // https://docs.google.com/document/d/1SiZaZUJU2aiVstrVPI6lUHv41mXre5qFFRzWFt9wrsY/edit?tab=t.0 on the GameState.
    public final Room room;
    public final GameState state;
    public final long matchID;
    public final RandomGenerator random;
    public final MatchFormat format;
    /// Used to determine the maximum cost of the card to add at the start of the game.
    private final static int MAX_MATERIAL_TO_ADD = 6;
    /// Used to determine the maximum number of loops continuous go through.
    private final static int MAX_CONTINUOUS_RESOLUTION_DEPTH = 4;
    /// CR7.1 test rule (Draw 2 per turn instead)
    private final static boolean Draw2PerTurn = false;
    /// CR10.1.1 test rule (All remaining lanes are selected by the commander who didn't select the first one)
    private final static boolean UsingAlternateLaneSelection = false;
    /// The minimum collection gained per turn
    private final static int MINIMUM_COLLECTION = 2;

    /**
     * Runs all resolution for a match with the given params.
     * @param format not yet implemented to change anything.
     */
    public Engine(Room room,
                  long matchID,
                  MatchFormat format,
                  RandomGenerator random,
                  Commander player1, Deck player1Deck,
                  Commander player2, Deck player2Deck) {
        this.room = room;
        this.format = format;
        this.matchID = matchID;
        this.random = random;
        state = new GameState(format, player1, player1Deck, player2, player2Deck);
        updateLivingObjects();
    }

    /// Every LivingObject in the game, in decreasing priority. Finding and sorting them takes a while, so it's only done by
    /// {@link #updateLivingObjects()}, when that list would change. It's replaced rather than changed, so it's safe to loop through.
    private List<LivingObject> livingObjects;

    /// Must be called when a card is added to or removed from the game, or its priority changes.
    /// Every card that moves does so by effectAbbreviationMove, so only that and removing from the game need to.
    void updateLivingObjects() { livingObjects = state.getLivingObjects(); }

    private List<EffectInstance> getInstancedEffects() {
        return livingObjects.stream().flatMap(l -> l.getInstancedEffects().stream()).toList();
    }

    public FullGameStateView getGameView(SideID viewer) {
        return new FullGameStateView(state, viewer, getActiveContinuous(state.justHappened), this);
    }

    /// Changing this will change the next phase looked at by start(),
    /// so effects which remove phases can resolve properly.
    int CurrentPhaseIndex = 0;
    /// Setting this to a number will skip the number of phases until it goes back to zero.
    /// This also stops any ongoing loops in the phases.
    int SkipNumPhases = 0;

    /** @return the result of the match. */
    public List<GameResult> start() {
        room.setControllerMaxPhaseTime(999);
        room.setControllerMaxEffectTime(15);
        // Setup. No cards can do anything yet.
        systemChange(EffectChangeType.shuffleDeck, ChangeInfo.Targets(state.getCommanders()));
        // Both players choose a card to add with <= 6 material cost or draw 1 card.
        systemChange(EffectChangeType.setupAddOrDraw); // Removes material equal to its cost from the commanders that add

        room.setControllerMaxEffectTime(25);
        // Both players draw 4 cards, and may retry.
        systemChange(EffectChangeType.draw4AndRetry);
        systemChange(EffectChangeType.matchStart);

        // Game Begins.
        while(state.gameGoing) {
            // The turn count begins at 0.
            state.turn = state.turn + 1;
            while(CurrentPhaseIndex < state.phaseOrderInstance.size()) {
                resolvePhase(state.phaseOrderInstance.get(CurrentPhaseIndex));
                CurrentPhaseIndex++;
                if (state.gameResult != null) {
                    systemChange(EffectChangeType.matchEnd);
                    return state.gameResult;
                }
            }
            resolveEndOfTurn();
            CurrentPhaseIndex = 0;
        }
        systemChange(EffectChangeType.matchEnd);
        return List.of(
            new GameResult(
                room.getController1().getCommander(),
                GameResultType.ABANDONED),
            new GameResult(
                room.getController2().getCommander(),
                GameResultType.ABANDONED)
        );
    }

    void resolvePhase(Phase phase) {
        // After every resolveTriggerChains() there must be a check for SkipNumPhases to not resolve the rest of the phase's resolution.
        switch (phase) {
            case DRAW -> {
                room.setControllerMaxPhaseTime(60);
                room.setControllerMaxEffectTime(60);
                if (noFurtherResolution()) { break; }

                // Start phase
                systemChange(EffectChangeType.setFirstOpportunity);
                systemChange(EffectChangeType.startDrawPhase);
                resolveTriggerChains();
                if (noFurtherResolution()) { break; }

                // Gain collection
                systemChange(EffectChangeType.gainCollectionMaterial);
                // Draw
                if (state.turn != 1) {
                    systemChange(EffectChangeType.drawPhaseDraw);
                }

                // End phase
                systemChange(EffectChangeType.endDrawPhase);
                resolveTriggerChains();
                noFurtherResolution();
            }

            case BUILD -> {
                room.setControllerMaxPhaseTime(180);
                room.setControllerMaxEffectTime(45);
                if (noFurtherResolution()) { break; }

                // Start phase
                systemChange(EffectChangeType.startBuildPhase); // Includes giving knowledge of which commander has the first opportunity
                resolveTriggerChains();

                while (continueLoop() && noConsecutivePasses()) {
                    // Before opportunity timing
                    systemChange(EffectChangeType.beforeOpportunity);
                    resolveTriggerChains();
                    if (!continueLoop()) { break; }
                    // commander with opportunity uses any activatable (Which is also their opportunities to play)
                    room.setControllerMaxEffectTime(60);
                    systemChange(EffectChangeType.commanderOpportunity);
                    room.setControllerMaxEffectTime(45);
                    resolveTriggerChains();
                    if (!continueLoop()) { break; }
                    // Then switch the current opportunity
                    systemChange(EffectChangeType.swapOpportunity);
                }
                if (noFurtherResolution()) { break; }

                // End phase
                systemChange(EffectChangeType.endBuildPhase);
                resolveTriggerChains();
                noFurtherResolution();
            }

            case COMBAT -> {
                room.setControllerMaxPhaseTime(180);
                room.setControllerMaxEffectTime(45);
                if (noFurtherResolution()) { break; }

                // Start phase
                systemChange(EffectChangeType.startCombatPhase);
                resolveTriggerChains();

                while (continueLoop() && hasAvailableLanes()) {
                    room.setControllerMaxEffectTime(45);
                    // Select lane
                    systemChange(EffectChangeType.commanderLaneSelection); // also sets the next commander to choose a lane
                    resolveTriggerChains();
                    if (!continueLoop()) { break; }

                    // Select action list
                    systemChange(EffectChangeType.commanderActionListSelection);
                    while (continueLoop() && hasAvailableActions()) {

                        room.setControllerMaxEffectTime(30);
                        // Resolve each action
                        systemChange(EffectChangeType.doNextAction);
                        room.setControllerMaxEffectTime(45);
                        resolveTriggerChains();
                    }
                    // Swap the lane selector
                    if (!continueLoop()) { break; }
                    if (!UsingAlternateLaneSelection // If lane selection swaps after every selection, or
                        // Using the alternate, so Lane selection swaps only after the first selection
                        || !justHappenedThisPhase(g -> g.info().has(EventInfo.SetNewLaneSelector.class))) {
                        // Swap selector
                        systemChange(EffectChangeType.swapLaneSelector);
                    }
                }
                if (noFurtherResolution()) { break; }

                // End phase
                systemChange(EffectChangeType.endCombatPhase);
                resolveTriggerChains();
                noFurtherResolution();
            }

            case AFTERMATH -> {
                room.setControllerMaxPhaseTime(60);
                room.setControllerMaxEffectTime(45);
                if (noFurtherResolution()) { break; }

                // Start phase
                systemChange(EffectChangeType.startAftermathPhase);
                resolveTriggerChains();
                if (noFurtherResolution()) { break; }

                room.setControllerMaxEffectTime(30);
                // Aftermath movement
                systemChange(EffectChangeType.commanderAftermathMovement);
                room.setControllerMaxEffectTime(45);
                resolveTriggerChains();
                if (noFurtherResolution()) { break; }

                // Check for winner
                systemChange(EffectChangeType.checkForWin); // If one commander's health <= 0, the other wins. If both are below zero, it's a draw.
                if (state.gameResult != null) break;

                // End phase
                systemChange(EffectChangeType.endAftermathPhase); // Aftermath discard included in ending aftermath phase
                resolveTriggerChains();
                noFurtherResolution();
            }
        }
    }

    /// Set by the room when a commander surrenders.
    private volatile SideID surrenderRequest = null;

    /// Called by the room when a commander surrenders. Whatever either player is choosing ends early, as if it timed out.
    public void requestSurrender(SideID surrendering) {
        surrenderRequest = surrendering;
        room.getController1().abandonChoice();
        room.getController2().abandonChoice();
    }

    /// Resolves a requested surrender. Only called on the engine thread.
    private void resolveSurrenderRequest() {
        final SideID surrendering = surrenderRequest;
        if (surrendering == null || !state.gameGoing) return;
        surrenderRequest = null;
        systemChange(EffectChangeType.surrender, ChangeInfo.Target(state.getCommander(surrendering)));
    }

    /// Returns true unless a phase loop should stop.
    private boolean continueLoop() {
        resolveSurrenderRequest();
        return SkipNumPhases == 0 && state.gameGoing;
    }

    /// Returns true if the state should stop resolving. Also lowers SkipNumPhases if that's the reason for stopping resolution.
    private boolean noFurtherResolution() {
        resolveSurrenderRequest();
        if (SkipNumPhases > 0) { SkipNumPhases--; return true; }
        return !state.gameGoing;
    }

    /* --- Game Flow Functions --- */
    /**
     * @return true unless the last two opportunities to play have been passed.
     * Sets the state's firstToPass when it @return false.
     */
    private boolean noConsecutivePasses() {
        boolean lastPassed = false; // Whether the opportunity before the current one was passed
        boolean passed = false; // Whether the current opportunity was passed
        for (List<GameEvent> simultaneous : room.getLog().currentPhase()) {
            for (GameEvent event : simultaneous) {
                // Only the pass itself, since it's also logged each time it applies as a continuous.
                if (event.info() instanceof EventInfo.Pass) passed = true;
                // Each opportunity ends by swapping it
                if (event.info() instanceof EventInfo.SwapOpportunity) {
                    if (passed && lastPassed) return false;
                    lastPassed = passed;
                    passed = false;
                }
            }
        }
        return true;
    }

    /** @return true unless no lanes are available for selection during the combat phase (has been selected / has no cards with usable action) */
    private boolean hasAvailableLanes() {
        return state.resolvedLanes.size() < 3 // Only 3 lanes are resolved per Combat Phase (CR10.1.4)
            && !getAvailableLanes().isEmpty();
    }

    List<Integer> getAvailableLanes() {
        List<LivingObject> testing = livingObjects;
        List<Integer> available = new ArrayList<>();
        List<ContinuousInstance> c = getActiveContinuous(List.of());
        // Actions are only legal in the selected lane, so each lane is checked as if it's the one that's selected.
        final Integer selectedLane = state.selectedLane;
        for (int i = 1; i <= 5; i++) {
            state.selectedLane = i;
            if (!state.resolvedLanes.contains(i) && state.field.getLane(i).stream()
                .map(ZoneInstance::getCards)
                .flatMap(List::stream)
                .map(CardInstance::getInstancedEffects)
                .flatMap(List::stream)
                .anyMatch(effect -> effect.getTypeInstance() == EffectType.Action
                    && isEffectLegal(effect, c, testing)
                )) available.add(i);
        }
        state.selectedLane = selectedLane;
        return available;
    }

    /** @return true unless there's no more actions in either commander's action list */
    private boolean hasAvailableActions() {
        return !state.playerOneRemainingActionList.isEmpty() || !state.playerTwoRemainingActionList.isEmpty(); // Resolution deletes already used actions.
    }

    /* --- Resolution Functions --- */
    /// Adds ChangeInfo.System to the change.
    void systemChange(EffectChangeType changeType) {
        systemChange(changeType, ChangeInfo.None());
    }

    /// Adds ChangeInfo.System to the change.
    private void systemChange(EffectChangeType changeType, ChangeInfo choiceInfo) {
        systemChange(changeType, choiceInfo, EffectDuration.INSTANT());
    }

    /// Adds ChangeInfo.System to the change.
    private void systemChange(EffectChangeType changeType, ChangeInfo choiceInfo, EffectDuration duration) {
        List<GameEvent> log = new ArrayList<>();
        final EffectChangeInstance effectChange =
            new EffectChangeInstance(EffectChange.system(changeType, duration), null, 0, state.nextEffectID, null);
        resolveChanges(List.of(effectChange), livingObjects, log, ChangeInfo.System(choiceInfo));
        switch (changeType) {
            // Durations that last until the end of a phase end here, even if no Effect resolves at this timing point.
            case endDrawPhase, endBuildPhase, endCombatPhase, endAftermathPhase -> resolveAfterChange(log);
            default -> { }
        }
        resolveLogAdding(log, getActiveContinuous(List.of(log)));
    }

    // systemChange below are used when other system change must call another change.
    // They do not resolveAfterChange, and must be provided a List GameEvent to add to.
    ///  Adds ChangeInfo.System to the change.
    private void systemRecursiveChange(EffectChangeType changeType, ChangeInfo choiceInfo, List<GameEvent> prevLog) {
        systemRecursiveChange(changeType, choiceInfo, EffectDuration.INSTANT(), prevLog);
    }

    ///  Adds ChangeInfo.System to the change.
    private void systemRecursiveChange(EffectChangeType changeType, ChangeInfo choiceInfo, EffectDuration duration, List<GameEvent> prevLog) {
        final EffectChangeInstance effectChange = new EffectChangeInstance(EffectChange.system(changeType, duration), null, 0, state.nextEffectID, null);
        resolveChanges(List.of(effectChange), livingObjects, prevLog, ChangeInfo.System(choiceInfo));
    }

    /// Use to call other effects as a change when you want the player to have a choice for the change.
    /// @param choiceInfo must have {@code ChangeInfo.getDifferentChoicesForRecursiveChange} for resolveChanges.
    /// @param fromID should be the ID of the effectChange this recursive change originates from.
    private void effectRecursiveChange(EffectChangeType type, LivingObject owner, List<GameEvent> prevLog,
                                       ChangeInfo choiceInfo, List<TargetType> availableTargets, VariableGameNum strength, int fromID, EffectDuration duration) {
        if (!choiceInfo.has(ChangeInfo.getDifferentChoicesForRecursiveChange.class))
            throw new IllegalArgumentException("Must call player choice effectRecursiveChange with getDifferentChoicesForRecursiveChange in info.");
        resolveChanges(
            List.of(new EffectChangeInstance(EffectChange.effectRecursive(type, availableTargets, strength, duration),
                owner, fromID, state.nextEffectID, null)),
            state.getCards(), prevLog, choiceInfo);
    }

    /// Use to call other effects as a change with the given info.
    /// @param owner the living object which owns the change
    /// @apiNote This should be placed after the change that adds to the previous log, so that, for example, {@code resoration} doesn't look
    /// like removing infection, then restoring, in the log. It must read top down {@code (Effect -> also happens)}.
    /// @param fromID should be the ID of the effectChange this recursive change originates from.
    private void effectRecursiveChange(EffectChangeType type, LivingObject owner, List<GameEvent> prevLog,
                                       ChangeInfo choiceInfo, VariableGameNum strength, int fromID, EffectDuration duration) {
        resolveChanges(
            List.of(new EffectChangeInstance(EffectChange.effectRecursive(type, List.of(), strength, duration),
                owner, fromID, state.nextEffectID, null)),
            state.getCards(), prevLog, choiceInfo);
    }

    /// Use to call other effects as a change with the given info.
    /// @param owner the living object which owns the change
    /// @apiNote This should be placed after the change that adds to the previous log, so that, for example, {@code resoration} doesn't look
    /// like removing infection, then restoring, in the log. It must read top down {@code (Effect -> also happens)}.
    private void effectRecursiveChange(EffectChangeType type, LivingObject owner, List<GameEvent> prevLog, ChangeInfo choiceInfo) {
        effectRecursiveChange(type, owner, prevLog, choiceInfo, VariableGameNum.ONE(), 0, EffectDuration.INSTANT());
    }

    /**
     * Resolves trigger chain rules, which are as follows:
     * When a normal timing point is reached (non unshroud / strategic), check for any triggers whose conditions are true. Those triggers are "met".
     * Commanders alternate choices for which trigger they own that has been met which they want to resolve.
     * The commander who chooses first is the one who has the first opportunity to play this turn.
     * If a commander doesn't have any met triggers, then their opponent resolves any of theirs.
     * If all of a commander's met triggers are optional, they may decline to use any.
     * If neither commander has any met triggers, or both decline in a row, then the trigger chain ends.
     */
    void resolveTriggerChains() {
        if (!continueLoop()) return;
        state.isInTriggerChain = true;
        boolean lastEffectUsed = true;
        while (continueLoop()) {
            List<ContinuousInstance> c = getActiveContinuous(state.justHappened);
            // Saved, since resolving an Effect sets the state's trigger opportunity back to its base state.
            final CommanderInstance choosing = state.triggerOpportunity;
            // updated after each trigger. This removes old ones that are now invalid.
            final Chooseable.GameChoice declined = Chooseable.GameChoice.OPTIONAL_DECLINED(choosing);
            List<Chooseable.GameChoice> metEffects = getGameChoices(choosing, getAvailableEffects(c), c, state.justHappened, declined);
            // Since they can only choose 1 change from the list, the choice only has one result.
            Chooseable.GameChoice choice = getPlayerChoice(toController(choosing), List.of(metEffects)).getFirst();
            // If no triggers are met or used. Running out of time doesn't decline a mandatory trigger, so they choose again.
            if (choice.effect() == null && metEffects.contains(declined)) {
                // If the last commander didn't use a trigger either, stop the trigger chain
                if (!lastEffectUsed) break;
                lastEffectUsed = false;
            } else {
                if (choice.effect() != null) state.triggerChainLength++; // Only counts chosen triggers (CR14.0.5)
                resolveEffect(choice);
                if (!continueLoop()) break;
                lastEffectUsed = true;
            }
            state.triggerOpportunity = state.getCommander(choosing.getSide().opponentOf());
        }
        // Only do end of trigger chain stuff if the game wasn't interrupted.
        if (continueLoop()) {
            resolveEndOfTriggerChain(getActiveContinuous(List.of()));
        }
        state.isInTriggerChain = false;
    }

    /// Sends destroyed cards to the destroyed pile, clears Just Happened, and sets trigger chain length to 0.
    private void resolveEndOfTriggerChain(List<ContinuousInstance> activeContinuous) {
        if (!(SkipNumPhases > 0)) {
            // Send cards to the destroyed pile
            for (CardInstance card : state.getCards()) {
                if (card.isDestroyed()) {
                    systemChange(EffectChangeType.SendToDestroyed, ChangeInfo.Target(card));
                }
            }
            // Clear state's just happened
            systemChange(EffectChangeType.clearJustHappened);
            // Set trigger chain length to 0
            state.triggerChainLength = 0;
        }
    }

    /// Abbreviation for resolveEffects which only needs one effect.
    void resolveEffect(Chooseable.GameChoice effect) {
        resolveEffects(Collections.singletonList(effect), true);
    }

    /// Abbreviation for resolveEffects which allows setting wantedTargets and doesn't allow strategic windows. Primarily used to resolve a PlaceCost.
    void resolveEffectBetween(Chooseable.GameChoice effect, List<LivingObject> wantedTargets) {
        // A place cost just resolves. There are no strategic windows.
        resolveEffects(Collections.singletonList(effect), wantedTargets, true, null, false);
    }

    /// Abbreviation for resolveEffects to be used for normal effect resolution.
    /// @param first {@code false} When this resolution has occurred in between another Effect resolution.
    private void resolveEffects(List<Chooseable.GameChoice> allSimultaneousEffects, boolean first) {
        resolveEffects(allSimultaneousEffects, null, first, null, true);
    }

    /**
     * Given a List EffectInstance, attempts to resolve every EffectChange for the cost and change of that effectInstance,
     * as well as the resulting EffectInstance that may be made legal as a result of the effectChange resolution.
     * Does not check initially given effects for legality.
     * @param wantedTargets What the changes can target. {@code null} for everything.
     * @param first When {@code true}, performs the End Of Last Resolution window at the end of the function.
     * @param resolvePortionOnly When {@code false}, only performs the Cost Portion of the given Effects. When {@code true},
     *                           only performs the EffectPortion of the given Effects. When {@code null}, performs both portions.
     * @param doStrategicWindows When {@code true}, performs the strategic windows in between effect change.
     */
    private void resolveEffects(List<Chooseable.GameChoice> allSimultaneousEffects, List<LivingObject> wantedTargets,
                                boolean first, Boolean resolvePortionOnly, boolean doStrategicWindows) {
        class Bool { // Class so that furtherResolutionAllowed is mutable within GameEffect
            public boolean bool;
            public Bool(boolean bool) {
                this.bool = bool;
            }
        }
        // Record to also keep track of whether an change is allowed to continue resolving.
        record GameEffect(EffectInstance effect, Bool furtherResolutionAllowed) {}

        List<GameEvent> choiceEvents = new ArrayList<>();
        if ( // Resolving the entire effect and this is the first resolution
            (resolvePortionOnly == null && first)
                // Resolving only the cost and this is the first resolution
            || (resolvePortionOnly != null && !resolvePortionOnly && first))
            // Add the start of resolution event
            choiceEvents.add(GameEvent.startOfResolution(state));

        // Set effects to the given Effects in the GameChoice, if they
        List<GameEffect> effects = new ArrayList<>(getEffectsFromChoice(allSimultaneousEffects, choiceEvents)
            .stream().map(e -> new GameEffect(e, new Bool(true))).toList());
        resolveLogAdding(choiceEvents, getActiveContinuous(state.justHappened));
        if (effects.isEmpty()) return;

        // "Target" only refers to the targets of the same use of an Effect (CR17.3.8), so previous ones are cleared.
        // If this is in between another of the user's Effects, then that Effect's targets are put back after.
        final Map<LivingObject, List<TargetInstance>> interruptedTargets = new IdentityHashMap<>();
        final List<LivingObject> users = new ArrayList<>();
        for (GameEffect effect : effects) {
            final LivingObject user = effect.effect.getUser();
            if (users.stream().anyMatch(u -> u == user)) continue; // Has more than one of the Effects
            if (resolvingUsers.stream().anyMatch(u -> u == user)) interruptedTargets.put(user, new ArrayList<>(user.getTarget()));
            users.add(user);
            user.clearTargets();
        }
        resolvingUsers.addAll(users);

        // For the cost and change
        int start = resolvePortionOnly == null ? 0 : resolvePortionOnly ? 1 : 0;
        int end = resolvePortionOnly == null ? 1 : resolvePortionOnly ? 1 : 0;
        for (int i = start; i <= end; i++) {
            // For each change in the cost and change
            for (int changeIndex = 0; true; changeIndex++) {
                // Get the choice for every current change (1 change is a List<GameChoiceChange>)
                final List<EffectChangeInstance> effectsToResolve = new ArrayList<>();
                // For every change, get the changes to resolve
                for (GameEffect effect : effects) {
                    if (effect.furtherResolutionAllowed.bool) { // If the change is allowed to resolve further
                        List<EffectChangeInstance> portion = i == 0 ? effect.effect.getInstanceCost() : effect.effect.getInstanceEffectChanges();
                        if (changeIndex < portion.size()) { // If the portion has the index
                            effectsToResolve.add(portion.get(changeIndex)); // Get the change
                        }
                    }
                }
                // If there are effects, resolve them
                if (!effectsToResolve.isEmpty()) {
                    // Events to add to log
                    List<GameEvent> changeEffectList = new ArrayList<>();
                    // Resolve
                    for (ImmutableEffectChangeObject notResolved :
                        // Also returns effects that didn't resolve
                        // Found again for each change, since an earlier change may have added something (e.g. placed a token).
                        resolveChanges(effectsToResolve, wantedTargets == null ? livingObjects : wantedTargets, changeEffectList, null)) {
                        // If in cost
                        if (i == 0) {
                            // Find the one that didn't resolve
                            for (GameEffect effect : effects) {
                                if (effect.effect.getInstanceCost().stream().anyMatch(g -> g.getEffectID() == notResolved.getEffectID())) {
                                    // It cannot resolve further
                                    effect.furtherResolutionAllowed.bool = false;
                                }
                            }
                        } else break; // not in cost
                    }
                    // Resolve after change
                    resolveAfterChange(changeEffectList);
                    // Add to log
                    resolveLogAdding(changeEffectList, getActiveContinuous(List.of()));
                }
                else { // No effects to resolve
                    if (resolvePortionOnly == null) { // If both portions are being resolved
                        if (i == 0) { // If we're ending the cost, check the unshroud window first.
                            resolveTimingBetweenEffects(SubTimingPoint.U0);
                        } else if (first) { // If we're ending the change and this is the first recursion
                            // Then the end of last resolution happens
                            resolveEndOfLastResolution();
                        }
                    }
                    break; // End of the portion.
                }
                // Strategic window between effects.
                if (doStrategicWindows) {
                    final boolean wasPayingCost = payingCost;
                    payingCost = i == 0;
                    resolveTimingBetweenEffects(SubTimingPoint.S0);
                    payingCost = wasPayingCost;
                }
            }
        }

        users.forEach(u -> resolvingUsers.removeLast());
        interruptedTargets.forEach((user, targets) -> {
            user.clearTargets();
            user.addTarget(targets);
        });
    }

    /// The user of every Effect that's currently resolving. The same user is here more than once if its Effects interrupt each other.
    private final List<LivingObject> resolvingUsers = new ArrayList<>();

    /**
     * From a {@code List<GameChoice>}, gets the {@code EffectInstance} from those choices, adding to {@code eventList} the valid choices.
     * @return the EffectInstance from the Choice that have effect.
     */
    private List<EffectInstance> getEffectsFromChoice(List<Chooseable.GameChoice> choices, List<GameEvent> eventList) {
        List<EffectInstance> resolvedEffects = new ArrayList<>();
        for (Chooseable.GameChoice e : choices) {
            if (e.effect() == null) { // Meaning the GameChoice is some "I'm not using other effects"
                eventList.add(GameEvent.ofEffect(state, null, e.info(),
                    e.info().as(CommanderInstance.class).map(CommanderInstance::getCommanderOneVis).orElse(true),
                    e.info().as(CommanderInstance.class).map(CommanderInstance::getCommanderTwoVis).orElse(true)));
            } else {
                // Otherwise add the effect to what's been selected
                // Add to event list that it was selected
                eventList.add(GameEvent.ofEffect(state, e.effect(), e.info(),
                    // Vis being false means the information is just that an Effect was selected, and not which Effect.
                    e.effect().getUser().getCommanderOneVis(), e.effect().getUser().getCommanderTwoVis()));
                // And what can be resolved
                resolvedEffects.add(e.effect());
            }
        }
        return resolvedEffects;
    }

    /**
     * <p>Resolves the end of last resolution timing point, which is as follows:
     * <p>{@code a)} Resetting "Used By" on living targets;
     * <p>{@code b)} Resetting usedBy state;
     * <p>{@code c)} Shuffling decks that have been searched / excavated;
     * <p>{@code d)} Ending duration which last until the end of last resolution (search/excavation/declaration end here);
     */
    private void resolveEndOfLastResolution() {
        List<ContinuousInstance> c = getActiveContinuous(state.justHappened);
        List<GameEvent> endEvents = new ArrayList<>();

        systemRecursiveChange(EffectChangeType.setSubTimingLastResolution, ChangeInfo.None(), endEvents);
        // Reset UsedByEffectID
        for (LivingObject l : livingObjects) {
            l.setUsedByEffectID(new ArrayList<>(0));
        }
        for (CommanderInstance commander : state.getCommanders()) {
            boolean excavated = false;
            boolean searched = false;
            // For every event was a search or excavation
            for (GameEvent event : getLogUntilStartResolution().stream()
                .flatMap(List::stream)
                .filter(g -> g.info().as(CardInstance.class)
                    .map(e -> e.getUser() == commander.getOriginalOwner())
                    .orElse(false))
                .toList()) {
                // Set searched or excavated
                switch (event.getChange().map(o -> o.getTypeInstance().getSimultType()).orElse(SimultType.none)) {
                    case Search -> searched = true;
                    case Excavate -> excavated = true;
                }
            }
            List<ContinuousInstance> applies = getContinuousThatApplyOnObject(commander, c);
            // Check for end of resolution continuous
            for (ContinuousInstance addition : applies.stream()
                .filter(e ->
                    e.effect().getTypeInstance() == EffectChangeType.ExcavateAddSiGNLtoExcavatedCardBeforeShuffle)
                .toList()) {
                // And if so, perform it
                systemRecursiveChange(EffectChangeType.ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
                    ChangeInfo.EndLastResolution(addition.info()),
                    endEvents);
            }
            // If they searched
            if (searched
                || (excavated // Or excavated and don't have the NoShuffleAfterExcavation
                && applies.stream().noneMatch(e ->
                e.effect().getTypeInstance() == EffectChangeType.NoShuffleAfterExcavation
                    && e.effect().getUser().getUser() == commander.getOriginalOwner()))) {
                // Then shuffle their deck
                systemRecursiveChange(EffectChangeType.ShuffleDeck, ChangeInfo.Target(commander), endEvents);
            } else if (excavated) {
                // Else if they excavated, then add it to the eventList that a shuffle was skipped.
                endEvents.add(GameEvent.system(state, null,
                    EventInfo.preventedShuffleByContinuous(commander)));
            } // Else don't shuffle
        }
        resolveAfterChange(endEvents); // Includes durations
        systemRecursiveChange(EffectChangeType.resetSubTimingPoint, ChangeInfo.None(), endEvents);
        resolveLogAdding(endEvents, getActiveContinuous(List.of(endEvents)));
    }

    /**
     * Resolves the end of turn timing point, during which only duration end. Occurs after any resolveEndOfLastResolution.
     */
    private void resolveEndOfTurn() {
        List<ContinuousInstance> c = getActiveContinuous(List.of());
        List<GameEvent> endTurnEvents = new ArrayList<>();

        systemRecursiveChange(EffectChangeType.endOfTurn, ChangeInfo.None(), endTurnEvents);
        resolveAfterChange(endTurnEvents); // Includes durations
        systemRecursiveChange(EffectChangeType.resetSubTimingPoint, ChangeInfo.None(), endTurnEvents);
        resolveLogAdding(endTurnEvents, getActiveContinuous(List.of(endTurnEvents)));
    }

    /**
     * Given a TimingPoint, resolve every change at that timing point by setting the
     * state's timingPoint and isBetweenEffects. Set the state's timingPoint back afterward.
     * @param timing should be U0 (Unshroud) or S0 (Strategic)
     */
    private void resolveTimingBetweenEffects(SubTimingPoint timing) {
        final boolean wasBetweenEffects = state.isBetweenEffects;
        state.isBetweenEffects = true;
        final Runnable setTiming = () -> {
            switch (timing) {
                case U0 -> systemChange(EffectChangeType.setSubTimingUnshroud);
                case S0 -> systemChange(EffectChangeType.setSubTimingStrategic);
                default -> throw new IllegalArgumentException("SubTimingPoint " + timing + " not allowed for resolveTimingBetweenEffects.");
            }
        };
        setTiming.run();

        // Commanders alternate using one Effect usable at this timing point, starting with the commander who has the
        // first opportunity to play this turn. The window ends when both choose not to use one in a row.
        // A used Effect resolves fully (steps 1-3 of CR13.5.1) before the next choice.
        CommanderInstance choosing = state.firstOpportunity;
        boolean lastUsed = true;
        while (continueLoop()) {
            final List<ContinuousInstance> c = getActiveContinuous(List.of()); // Continuous after resolution
            // They can decline unless one of their usable Effects is mandatory.
            final List<Chooseable.GameChoice> usable = getGameChoices(choosing, getAvailableEffects(c), c, List.of(),
                Chooseable.GameChoice.OPTIONAL_DECLINED(choosing));
            final Chooseable.GameChoice choice = getPlayerChoice(toController(choosing.getSide()), List.of(usable)).getFirst();

            if (choice.effect() == null) {
                if (!lastUsed) break; // Neither used one
                lastUsed = false;
            } else {
                resolveEffects(List.of(choice), false);
                lastUsed = true;
                // The Effect's own windows reset the timing point, so set it again.
                if (continueLoop()) setTiming.run();
            }
            choosing = state.getCommander(choosing.getSide().opponentOf());
        }

        state.isBetweenEffects = wasBetweenEffects;
        systemChange(EffectChangeType.resetSubTimingPoint);
    }

    /**
     * All effect change instance to this event are resolved.
     * Do not pass choice generation to this function - that would resolve every possible choice.
     * @param effectChanges All simultaneous EffectChangeInstance to resolve.
     * @param eventList Log events added to this list. After calling this function, call {@code resolveLogAdding} on the full eventList.
     * @param wantedTargets The changes resolved here can only target LivingObject in the wanted targets.
     *                      Should just be {@code livingObjects} normally.
     * @param setInfo May be null or None. If not null or None, then the ChangeInfo of every effectChange is changed to the given info.
     * @return The EffectChangeInstance that didn't resolve.
     */
    List<? extends ImmutableEffectChangeObject> resolveChanges(List<? extends ImmutableEffectChangeObject> effectChanges,
                                                             List<? extends LivingObject> wantedTargets, List<GameEvent> eventList,
                                                             ChangeInfo setInfo) {
        // Sort a copy based off of simult num. A copy, since callers often pass an unmodifiable List.of().
        // The first change in every change has the base effectChangeType, which is what's written on the card
        final List<ImmutableEffectChangeObject> sorted = new ArrayList<>(effectChanges);
        sorted.sort(Comparator.comparing(effect -> effect.getTypeInstance().getSimultType()));

        List<ImmutableEffectChangeObject> notResolved = new ArrayList<>();
        int groupStart = 0;
        while (groupStart < sorted.size()) {
            // Every change with the same SimultType resolves simultaneously.
            final SimultType simultType = sorted.get(groupStart).getTypeInstance().getSimultType();
            int groupEnd = groupStart;
            while (groupEnd < sorted.size() && sorted.get(groupEnd).getTypeInstance().getSimultType() == simultType) groupEnd++;

            // Every choice and legality check in the group is made before any of them resolve,
            // so none of them see the results of the others.
            final List<ResolvingChange> toResolve = new ArrayList<>();
            // In simult order
            for (ImmutableEffectChangeObject effectChange : sorted.subList(groupStart, groupEnd)) {
                final List<ContinuousInstance> activeContinuous = getActiveOptionalContinuous(effectChange, getActiveContinuous(List.of(eventList)), eventList);
                // Generate choices
                List<Chooseable.GameChoiceChange> changes;
                // If it's a system change or already has info set (setInfo may be set null or None if it doesn't have info)
                if (effectChange.getUser() == null || (setInfo != null && !setInfo.has(ChangeInfo.None.class)
                    // Or info can be set, but they do want the player to get their choices
                    && !setInfo.has(ChangeInfo.getDifferentChoicesForRecursiveChange.class))) {
                    // Set the choice
                    changes = List.of(new Chooseable.GameChoiceChange(effectChange, setInfo));
                } else { // Otherwise get the choice
                    final List<List<Chooseable.GameChoiceChange>> options =
                        getChoiceChanges(effectChange, wantedTargets, activeContinuous, state.justHappened);
                    // If there's nothing to choose for part of the change, then it can't resolve.
                    if (options.stream().anyMatch(List::isEmpty)) {
                        eventList.add(GameEvent.of(state,
                            effectChange,
                            EventInfo.failedUse(),
                            effectChange.getUser().getCommanderOneVis(),
                            effectChange.getUser().getCommanderTwoVis()
                        ));
                        notResolved.add(effectChange);
                        continue;
                    }

                    // Get the change to info, if any
                    Function<Chooseable.GameChoiceChange, ChangeInfo> toInfo = Optional.ofNullable(setInfo)
                        .map(i -> i.as(ChangeInfo.getDifferentChoicesForRecursiveChange.class)
                            .map(ChangeInfo.getDifferentChoicesForRecursiveChange::toInfo).orElse(Chooseable.GameChoiceChange::info))
                        .orElse(Chooseable.GameChoiceChange::info);

                    // Get choices
                    changes = getPlayerChangeChoice(toController(effectChange.getUser().getUser()), options).stream()
                        // Change them to the correct info
                        .map(g -> new Chooseable.GameChoiceChange(g.change(), toInfo.apply(g))).toList();
                }
                for (Chooseable.GameChoiceChange change : changes) {
                    // It's the match making the change, or a LivingObject making a legal change.
                    if (change.info().has(ChangeInfo.System.class)
                        || change.info().has(ChangeInfo.NoLegalityCheck.class)
                        || (!change.info().has(ChangeInfo.FailedUse.class)
                            && checkChangeConditions(change, activeContinuous, change.change().getEffectID()))) {
                        toResolve.add(new ResolvingChange(change, activeContinuous));
                    } else { // The living object's change resolution conditions weren't met.
                        eventList.add(GameEvent.of(state,
                            change.change(),
                            EventInfo.failedUse(),
                            change.change().getUser().getCommanderOneVis(),
                            change.change().getUser().getCommanderTwoVis()
                        ));
                        notResolved.add(change.change());
                    }
                }
            }

            // Resolve the group.
            // Things returned are things that didn't resolve because of other simultaneous effects.
            notResolved.addAll(resolveSimultaneous(toResolve, eventList));
            groupStart = groupEnd;
            // Continuous resolve between each SimultType, so the next one sees what this one changed.
            if (groupStart < sorted.size()) resolveContinuous(eventList);
        }
        return notResolved;
    }

    /// A change chosen and checked for legality, waiting to resolve with the rest of its group.
    record ResolvingChange(Chooseable.GameChoiceChange change, List<ContinuousInstance> activeContinuous) {}

    /// The order a group of simultaneous changes resolves in: the changes of the commander with the first opportunity
    /// first, then by the highest priority of their user, then in the order written on the card.
    /// When two of them would move the same card, the first one moves it.
    Comparator<Chooseable.GameChoiceChange> simultaneousOrder() {
        final SideID first = state.firstOpportunity.getSide();
        return Comparator
            .comparing((Chooseable.GameChoiceChange g) -> g.change().getUser() == null || g.change().getUser().getUser() != first)
            .thenComparing((Chooseable.GameChoiceChange g) -> g.change().getUser() == null ? Integer.MIN_VALUE : g.change().getUser().getPriority(),
                Comparator.reverseOrder())
            .thenComparingInt(g -> g.change().getOriginalID());
    }

    /**
     * Resolves a group of changes simultaneously, in {@link #simultaneousOrder()}, each able to see every other change in the group.
     * <p>Two changes in the group never move the same card, or two cards onto the same field zone, unless it's field movement.
     * The first change in order does it, and the other's move fails. That includes the moves done by the changes they resolve,
     * like the costs of placements.
     * <p>Field movement (SimultType Move) is the exception: every movement a card gets is applied, one after another in order,
     * as far as its position allows (see {@link #getSimultaneousFieldMovement}).
     * @return The changes that didn't resolve, because another change in the group already moved the card they would move.
     */
    List<ImmutableEffectChangeObject> resolveSimultaneous(List<ResolvingChange> group, List<GameEvent> eventList) {
        final List<ResolvingChange> ordered = new ArrayList<>(group);
        ordered.sort(Comparator.comparing(ResolvingChange::change, simultaneousOrder()));
        final List<Chooseable.GameChoiceChange> simultaneous = ordered.stream().map(ResolvingChange::change).toList();

        // A group resolving inside another's change (e.g. a placement's cost) is part of that change, so it shares its moves.
        final SimultaneousMoves outer = simultaneousMoves;
        final SimultaneousMoves moves = outer == null ? new SimultaneousMoves() : outer;
        simultaneousMoves = moves;
        try {
            for (ResolvingChange resolving : ordered) {
                if (outer == null) moves.resolving = resolving.change().change();
                resolveSingleChange(resolving.change(), resolving.change().change().getTypeInstance(), simultaneous,
                    eventList, resolving.activeContinuous());
                moves.resolved.add(resolving.change());
            }
        } finally {
            simultaneousMovement.remove(simultaneous);
            simultaneousMoves = outer;
        }
        // Neither is riding until the cost is paid, by the resolve after change.
        if (outer == null) for (CardInstance mount : moves.unpaidMounts) {
            final CardInstance rider = mount.getThisCardsRider();
            mount.setThisCardsRider(null);
            setRideState(mount, CardRideState.NORMAL);
            if (rider != null) setRideState(rider, CardRideState.NORMAL);
        }
        final Set<ImmutableEffectChangeObject> added = Collections.newSetFromMap(new IdentityHashMap<>());
        return ordered.stream().map(r -> r.change().change())
            .filter(moves.blocked::contains)
            .filter(added::add)
            .toList();
    }

    /// The cards and field zones moved onto by the changes of the group resolving, so another change in it can't move them too.
    private static final class SimultaneousMoves {
        /// Each card moved, with the change that moved it.
        final Map<Integer, ImmutableEffectChangeObject> movedBy = new HashMap<>();
        /// Each field zone a card moved onto, with the change that moved it there.
        final List<Map.Entry<Position, ImmutableEffectChangeObject>> zonesMovedOnto = new ArrayList<>();
        /// The changes with a move that failed because another change got there first.
        final Set<ImmutableEffectChangeObject> blocked = Collections.newSetFromMap(new IdentityHashMap<>());
        /// Mounts whose rider swapped with another card, which hasn't paid the rideable cost.
        final Set<CardInstance> unpaidMounts = Collections.newSetFromMap(new IdentityHashMap<>());
        /// Every choice that has already resolved, whether it failed or not.
        final Set<Chooseable.GameChoiceChange> resolved = Collections.newSetFromMap(new IdentityHashMap<>());
        /// The change of the outermost group resolving. Every move done while it resolves is its move.
        ImmutableEffectChangeObject resolving;

        ImmutableEffectChangeObject owner(ImmutableEffectChangeObject effectChange) {
            return resolving != null ? resolving : effectChange;
        }
    }

    /// The moves done by the group of simultaneous changes resolving. {@code null} when none is.
    private SimultaneousMoves simultaneousMoves = null;

    /**
     * @return true, adding a failed move to {@code eventList}, if another change resolving simultaneously with {@code effectChange}
     * already moved {@code toMove}, or another card onto the field zone at {@code newPosition}.
     * The change is then sent back to resolveChanges as not resolved.
     */
    private boolean isMoveTakenBySimultaneous(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                              CardInstance toMove, Position newPosition) {
        final SimultaneousMoves moves = simultaneousMoves;
        if (moves == null) return false;
        final ImmutableEffectChangeObject owner = moves.owner(effectChange);
        final ImmutableEffectChangeObject movedBy = moves.movedBy.get(toMove.getInstanceID());
        final boolean taken = (movedBy != null && movedBy != owner)
            || (newPosition.getBoardLocation().isField() && moves.zonesMovedOnto.stream()
                .anyMatch(z -> z.getValue() != owner && z.getKey().equalsWithoutRideState(newPosition)));
        if (!taken) return false;
        moves.blocked.add(effectChange);
        moves.blocked.add(owner);
        eventList.add(GameEvent.of(state,
            effectChange,
            EventInfo.failedMove(toMove, toMove.getInstancePosition()),
            toMove.getCommanderOneVis(), toMove.getCommanderTwoVis()));
        return true;
    }

    /**
     * Resolve a GameChoiceChange's change on the Gamestate. This includes system changes as well as changes from LivingObject.
     * @param simultaneous Every change with the same SimultType resolving at the same time as {@code change}, including it.
     * @param currentType Should be the type of the change that's being resolved.
     */
    private void resolveSingleChange(Chooseable.GameChoiceChange change, EffectChangeType currentType,
                                     List<Chooseable.GameChoiceChange> simultaneous,
                                     List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        final ImmutableEffectChangeObject effectChange = change.change();
        final ChangeInfo info = change.info();
        final List<LivingObject> changeTargets = info.allAs(LivingObject.class);
        final LivingObject user = effectChange.getUser();
        if (!isOnlySubTiming(currentType)) changedSinceContinuous = true;
        // For the change detail that are shells on other types, calls that replacement for the effect.
        if (currentType.getDetail() instanceof ReplacementChange a) {
            resolveSingleChange(change, a.getReplacing(), simultaneous, eventList, activeContinuous);
            return;
        }

        // --- Continuous / Duration ---
        if (info.has(ChangeInfo.ContinuousInfo.class)) {
            // The game uses "continuous" resolution, so targets are set back to their base state,
            // then continuous are applied to get it to it's instanced state every change.
            switch (currentType) {
                case // Every displacement can have a duration.
                    EffectChangeType t when t.getSimultType() == SimultType.Displace -> {
                    // Which does nothing, as resolve after change only sets undisplacement location to location if there's no displacement effect.
                }

                case  // If a commander would shuffle after an excavation, if this continuous is on them, they don't.
                    NoShuffleAfterExcavation,
                    // What these prevent or allow checks for them itself.
                    Rideable, NotPlaceable, NotShroudable, NotUsable, NotTargetable, NotDamageable, NameCannotChange,
                    UnaffectedByFlameCounters, UnaffectedByFrozenCounters, CannotMoveOntoZone, GainImmobile -> {
                    // These are just markers.
                }
                case pass -> {
                    // Marker that prevents placement by any means. Used by the state when a commander passes their opportunity to play.
                    // Duration must be until the start of the combat phase.
                    // Targets the commander who passed.
                    ensureMatches(CommanderInstance.class, changeTargets)
                        .forEach(c -> c.setPassed(true));
                }

                // Commander numbers. Each is reset to its starting number in the base state, then added to here.
                case Production -> {
                    ensureMatches(CommanderInstance.class, changeTargets)
                        .forEach(c -> c.setBonusCollection(c.getBonusCollection() + info.strengthOr0()));
                }
                case IncreaseHandSize -> {
                    ensureMatches(CommanderInstance.class, changeTargets)
                        .forEach(c -> c.setMaxHandSizeInstance(c.getMaxHandSizeInstance() + info.strengthOr0()));
                }
                case IncreaseDamagePerCardDrawn -> {
                    ensureMatches(CommanderInstance.class, changeTargets)
                        .forEach(c -> c.setDrawDamageInstance(c.getDrawDamageInstance() + info.strengthOr0()));
                }

                case Search -> {
                    changeTargets.forEach(l -> l.setSearched(true));
                }

                case Excavate -> {
                    changeTargets.forEach(l -> l.setExcavated(true));
                }

                case ExcavateAddSiGNLtoExcavatedCardBeforeShuffle -> {
                    if (info.has(ChangeInfo.EndLastResolution.class)) {
                        effectRecursiveChange(EffectChangeType.AddSiGNLCounters, user, eventList, info);
                    }
                }

                case IncreaseAttackDamage -> {
                    info.allAs(EffectChangeInstance.class)
                        .forEach(e -> {
                            int originalStrength = e.getStrengthInstance().baseValue;
                            e.setStrengthInstance(e.getStrengthInstance().returnPlus(info.strengthOr0()));
                            int afterStrength = e.getStrengthInstance().baseValue;
                            eventList.add(GameEvent.of(state, effectChange,
                                EventInfo.increaseDamage(originalStrength, afterStrength, EventInfo.effectReference(e)),
                                e.getUser().getCommanderOneVis(), e.getUser().getCommanderTwoVis()));
                        });
                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Choice -> {
                    List<Integer> choices = info.as(ChangeInfo.Nums.class).orElseThrow().nums();
                    changeTargets.forEach(l -> l.getDeclaredChoices().addAll(choices));
                }

                case DeclareAttribute -> {
                    changeTargets.forEach(c -> c.getDeclaredAttributes().addAll(info.allAs(CardAttribute.class)));
                }
                case DeclareOwnPile, DeclareOpponentsPile, DeclareBothPiles -> {
                    changeTargets.forEach(c -> c.getDeclaredPiles().addAll(info.allAs(Pile.class)));
                }
                case DeclareDirection -> {
                    changeTargets.forEach(c -> c.getDeclaredDirections().addAll(info.allAs(Direction.class)));
                }
                case DeclareLane, DeclareThisLane, DeclareFile, DeclareThisFile -> {
                    changeTargets.stream().filter(c -> !(c instanceof ZoneInstance)) // The declared zones are in the info too
                        .forEach(c -> c.getDeclaredZones().addAll(info.allAs(ZoneInstance.class)));
                }
                case DeclareName -> {
                    changeTargets.forEach(c -> c.getDeclaredNames().addAll(info.allAs(String.class)));
                }
                case DeclareNum -> {
                    changeTargets.forEach(c -> c.getDeclaredNums().addAll(info.allAs(ChangeInfo.Strength.class)
                        .stream().map(ChangeInfo.Strength::strength).toList()));
                }

                case Negate, NegateAll -> {
                    changeTargets.forEach(c -> c.setNegated(true));
                }

                case NegateOneEffect -> {
                    getMutableEffect(info.as(ChangeInfo.EffectReference.class).orElseThrow().reference()).setNegation(true);
                }

                case EffectChangeType t when t.getDetail().has(ChangeDetail.ChangeInstead.class) -> {
                    // Markers on the card they protect. The change they replace checks for them as it resolves (see replaceNegation).
                }

                default -> throw new IllegalArgumentException("Continuous " + currentType + " is not implemented.");
            }
            // The event list adding means "this continuous is still active". It's not visible for either commander.
            // The FullGameStateView resolution tells each commander which continuous are happening on what.
            eventList.add(GameEvent.continuous(state, change.change(), info));
        }
        // --- System Effects ---
        else if (info.has(ChangeInfo.System.class)) { switch (currentType) {
            /* System Changes (Not checked for legality in performing them.) */
            // Called after a card is unsearched, unexcavated, or shuffled into the deck.
            case shuffleDeck -> {
                record OriginalPile(CardInstance card, int deckPosition) {}
                for (CommanderInstance commander : change.info().allAs(CommanderInstance.class)) {
                    // Get every CardInstance that was the target of a put effect in JustHappened cast to an originalPile
                    List<OriginalPile> allPut = getLogUntilStartResolution().stream()
                        .map(g -> g.stream()
                            .filter(e -> e.getChange().isPresent() && e.getChange().get().getTypeInstance().getSimultType() == SimultType.Put)
                            .map(e -> e.info().allAs(CardInstance.class).stream()
                                .filter(c -> c.getInstancePosition().getBoardLocation().isDeck()).toList())
                            .flatMap(List::stream).toList()
                    ).flatMap(List::stream).map(c ->
                            new OriginalPile(c, commander.getDeck().contents.indexOf(c))).toList();

                    commander.getDeck().shuffle(random.nextLong());
                    // Put the cards that were put somewhere back
                    allPut.stream() // Add cards with the highest pile positions first.
                        .sorted((a, b) -> b.deckPosition - a.deckPosition)
                            .forEach(l -> commander.getDeck().changePilePosition(l.card, l.deckPosition));

                    eventList.add(GameEvent.of(state, effectChange, EventInfo.shufflePile(commander.getDeck()),
                        commander.getCommanderOneVis(), commander.getCommanderTwoVis())
                    );
                }
            }

            // Called after a card is added to the hand.
            case shuffleHand -> {
                for (CommanderInstance commander : change.info().allAs(CommanderInstance.class)) {
                    commander.getHand().shuffle(random.nextLong());
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.shufflePile(commander.getHand()),
                        commander.getCommanderOneVis(), commander.getCommanderTwoVis())
                    );
                }
            }

            // Called when the build phase begins
            case frozenRemoval -> {
                for (LivingObject obj : changeTargets) {
                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.frozenRemoval(obj),
                        obj.getCommanderOneVis(), obj.getCommanderTwoVis()
                    ));
                    // Remove 1 frozen counter
                    effectRecursiveChange(EffectChangeType.RemoveFrozenCounters, null, eventList,
                        ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(obj, ChangeInfo.Strength(1))));
                }
            }

            // Called when the build phase begins
            case etherealDouble -> {
                for (LivingObject obj : changeTargets) {
                    final int originalEthereal = obj.getCounterNum(CounterType.Ethereal);

                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.etherealDouble(obj),
                        obj.getCommanderOneVis(), obj.getCommanderTwoVis()
                    ));
                    // Double the number of ethereal counters
                    effectRecursiveChange(EffectChangeType.AddEtherealCounters, null, eventList,
                        ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(obj, ChangeInfo.Strength(originalEthereal))));
                }
            }

            // Called when a card on the field has more ethereal counters than health. Counts as displacement.
            case etherealDisplace -> {
                info.as(CardInstance.class).ifPresent(
                    c -> {
                        Position undisplacementPosition = c.getInstancePosition();
                        Position newPosition = state.getCommander(c.getOwnerInstance()).getDisplacedPile().position;
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.etherealDisplace(c),
                            c.getCommanderOneVis(), c.getCommanderTwoVis()));
                        // Displace
                        effectAbbreviationMove(eventList, effectChange,
                            c, newPosition, undisplacementPosition, activeContinuous);
                    }
                );
            }

            // Called when a card would undisplace onto an occupied zone
            case systemDisplace -> {
                info.as(CardInstance.class).ifPresent(
                    c -> {
                        Position undisplacementPosition = c.getInstancePosition();
                        Position newPosition = state.getCommander(c.getOwnerInstance()).getDisplacedPile().position;
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.systemDisplace(c),
                            c.getCommanderOneVis(), c.getCommanderTwoVis()));
                        // Displace
                        effectAbbreviationMove(eventList, effectChange,
                            c, newPosition, undisplacementPosition, activeContinuous);
                    }
                );
            }

            // Called when a commander has more ethereal counters than health,
            case etherealHalve -> {
                info.as(LivingObject.class).ifPresent(
                    l -> {
                        final int etherealNum = l.getCounterNum(CounterType.Ethereal);
                        eventList.add(GameEvent.of(state, effectChange,
                            EventInfo.etherealHalve(l),
                            l.getCommanderOneVis(), l.getCommanderTwoVis()));
                        // Halve health.
                        effectRecursiveChange(EffectChangeType.HalveHealthRoundedDown, null, eventList,
                            ChangeInfo.NoLegalityCheck(ChangeInfo.Target(l)));
                        // Remove all ethereal counters
                        effectRecursiveChange(EffectChangeType.RemoveEtherealCounters, null, eventList,
                            ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(l, ChangeInfo.Strength(etherealNum))));
                    }
                );
            }

            // Called at the end of the combat phase
            case flameRemoval -> {
                for (LivingObject obj : changeTargets) {
                    if (!hasHealth(obj)) continue; // Only commanders and cards on the field, so not displaced cards.
                    final int damage = obj.getCounterNum(CounterType.Flame);

                    final int flameToKeep = damage / 2; // rounds down, so subtract from damage to get the num to remove
                    final int flameToRemove = damage - flameToKeep;

                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.flameHalved(obj),
                        obj.getCommanderOneVis(), obj.getCommanderTwoVis()
                    ));

                    // Damage equal to flame
                    effectRecursiveChange(EffectChangeType.Damage, null, eventList,
                        ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(obj, ChangeInfo.Strength(damage))));
                    // Halve flame (rounded down)
                    effectRecursiveChange(EffectChangeType.RemoveFlameCounters, null, eventList,
                        ChangeInfo.NoLegalityCheck(ChangeInfo.AndInfo(ChangeInfo.CounterLoss(),
                            ChangeInfo.OnTarget(obj, ChangeInfo.Strength(flameToRemove)))));
                }
            }

            // Called at the end of the Aftermath Phase
            case aftermathDiscard -> {
                // Same change as "Discard", but cards that check for being "Discard"-ed don't check for being "AftermathDiscard"-ed
                changeTargets.forEach(
                    c ->
                        ensureMatches(CardInstance.class, c).ifPresent(
                            card -> {
                                Position newPosition = state.getCommander(c.getOwnerInstance()).getDiscardPile().position;

                                eventList.add(GameEvent.of(state, effectChange,
                                    EventInfo.aftermathDiscard(card),
                                    card.getCommanderOneVis(), card.getCommanderTwoVis()
                                ));

                                effectAbbreviationMove(eventList, effectChange,
                                    card, newPosition, newPosition, activeContinuous);
                            }
                        )
                );
            }

            // Called as a system call at the end of a trigger chain, and for a rider being on a non-rideable card.
            case SendToDestroyed -> {
                info.allAs(CardInstance.class).forEach(c -> effectAbbreviationMove(eventList, effectChange, c,
                    state.getCommander(c.getOwnerInstance()).getDestroyedPile().position, activeContinuous));
            }

            // Called as a system call immediately for cards that go to less than 0 health.
            case Destroy -> {
                changeTargets.forEach(l -> l.setDestroyedState(true));
            }

            // Takes a card out of the game. Called to removed tokens that leave their board location.
            case removeFromGame -> {
                for (CardInstance card : info.allAs(CardInstance.class)) {
                    final Position oldPosition = card.getInstancePosition();
                    if (oldPosition.getBoardLocation() == BoardLocation.REMOVED_FROM_GAME) continue;
                    state.removeFromGame(card);
                    updateLivingObjects();
                    card.setPosition(Position.NOWHERE());
                    card.setUndisplacementPosition(Position.NOWHERE());
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.removedFromGame(card, oldPosition),
                        card.getCommanderOneVis(), card.getCommanderTwoVis()));
                }
            }

            // Called when a non-riding card is on the same zone as a rideable card it isn't already riding, somehow.
            case forcedRide -> {
                final List<CardInstance> pair = info.allAs(CardInstance.class);
                final CardInstance rider = pair.get(0);
                final CardInstance rode = pair.get(1);
                final List<ContinuousInstance> rideables = getAvailableRideableContinuous(rider, rode, activeContinuous, List.of(eventList));
                final boolean paid = !rideables.isEmpty() && resolveChanges(
                    rideables.getFirst().effect().getEffectFrom().getInstanceCost(), livingObjects, eventList, null).isEmpty();
                if (paid) {
                    setRideState(rider, CardRideState.RIDER);
                    setRideState(rode, CardRideState.RODE);
                    rode.setThisCardsRider(rider);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.ride(rider, rode, true),
                        rider.getCommanderOneVis(), rider.getCommanderTwoVis()));
                } else {
                    systemRecursiveChange(EffectChangeType.rideDestruction, ChangeInfo.Target(rider), eventList);
                }
            }

            // Called when a rider and the card it rides are no longer on the same zone, so the rider is no longer a rider.
            case dismount -> {
                for (CardInstance card : info.allAs(CardInstance.class)) {
                    if (card.getThisCardsRider() != null) card.setThisCardsRider(null);
                    // Cards elsewhere that it was riding no longer have a rider
                    state.field.getCards().stream()
                        .filter(c -> c.getThisCardsRider() == card
                            // A destroyed card is still on the zone until the trigger chain ends, but doesn't occupy it (CR13.6.5).
                            && (!c.fieldOccupation() || !c.getInstancePosition().equalsWithoutRideState(card.getInstancePosition())))
                        .forEach(c -> {
                            c.setThisCardsRider(null);
                            setRideState(c, CardRideState.NORMAL);
                        });
                    final boolean stillRiding = state.field.getCards().stream().anyMatch(c -> c.getThisCardsRider() == card);
                    if (!stillRiding) setRideState(card, CardRideState.NORMAL);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.dismount(card),
                        card.getCommanderOneVis(), card.getCommanderTwoVis()));
                }
            }

            // Called when a card can't legally be on its zone, such as two cards that can't ride each other.
            case rideDestruction -> {
                for (CardInstance card : info.allAs(CardInstance.class)) {
                    card.setDestroyedState(true);
                    // A destroyed card on the field doesn't occupy its zone.
                    card.setZoneOccupation(false);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.rideDestruction(card),
                        card.getCommanderOneVis(), card.getCommanderTwoVis()));
                }
            }

            // Called when the loop that resolves continuous doesn't resolve cleanly.
            case maxResolutionReached -> {
                eventList.add(GameEvent.system(state, effectChange, EventInfo.maxResolutionReached(info.strengthOr0())));
            }

            // Called by ResolveEffects
            case setSubTimingStrategic -> {
                state.subTimingPoint = SubTimingPoint.S0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newSubTiming(SubTimingPoint.S0)));
            }

            // Called by ResolveEffects
            case setSubTimingUnshroud -> {
                state.subTimingPoint = SubTimingPoint.U0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newSubTiming(SubTimingPoint.U0)));
            }

            // Called by ResolveEffects
            case setSubTimingLastResolution -> {
                state.subTimingPoint = SubTimingPoint.L0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newSubTiming(SubTimingPoint.L0)));
            }

            // Called by ResolveEffects
            case resetSubTimingPoint -> {
                if (state.subTimingPoint != SubTimingPoint.NONE) {
                    state.subTimingPoint = SubTimingPoint.NONE;
                    eventList.add(GameEvent.system(state, effectChange, EventInfo.newSubTiming(SubTimingPoint.NONE)));
                }
            }

            // Called after a trigger chain ends
            case clearJustHappened -> {
                state.justHappened = new ArrayList<>();
                // What was targeted is no longer referred to by anything.
                if (resolvingUsers.isEmpty()) livingObjects.forEach(LivingObject::clearTargets);
                eventList.add(GameEvent.system(state, effectChange, EventInfo.clearJustHappened()));
            }

            // Called by the room on the engine to stop resolution.
            case surrender -> {
                state.gameGoing = false;
                CommanderInstance surrendered = info.as(CommanderInstance.class).orElseThrow();
                surrendered.setDestroyedState(true);
                eventList.add(GameEvent.system(state, effectChange, EventInfo.surrendered(surrendered)));
                systemRecursiveChange(EffectChangeType.checkForWin, ChangeInfo.None(), eventList);
            }

            // Called to remove 1 tick from a duration.
            case tickDuration -> {
                for (ChangeInfo.ContinuousReference c : info.allAs(ChangeInfo.ContinuousReference.class)) {
                    final ContinuousInstance duration = c.reference();
                    final EffectDurationInstance durationInstance = duration.effect().getDurationInstance();
                    final int oldTicks = durationInstance.getStrengthInstance().getValue(this, null, durationInstance, List.of());
                    durationInstance.setStrengthInstance(durationInstance.getStrengthInstance().returnPlus(-1));
                    final int newTicks = durationInstance.getStrengthInstance().getValue(this, null, durationInstance, List.of());
                    eventList.add(GameEvent.system(state, effectChange, EventInfo.tickDuration(duration, oldTicks, newTicks)));
                    // A duration ends once it has no ticks left.
                    if (newTicks <= 0) systemRecursiveChange(EffectChangeType.removeDuration, ChangeInfo.ContinuousReference(duration), eventList);
                }
            }

            // Called to remove a duration whose ticks are 0.
            case removeDuration -> {
                for (ChangeInfo.ContinuousReference c : info.allAs(ChangeInfo.ContinuousReference.class)) {
                    if (state.durationContinuous.remove(c.reference()))
                        eventList.add(GameEvent.system(state, effectChange, EventInfo.removeDuration(c.reference())));
                }
            }

            // Called to set a card's controller
            case setController -> {
                SideID newSide = info.as(SideID.class).orElseThrow();
                ensureMatches(CardInstance.class, changeTargets)
                    .forEach(c -> {
                        c.setController(newSide);
                        eventList.add(GameEvent.continuous(state, change.change(), info));
                    });
            }

            // Called to set a card's user
            case setUser -> {
                SideID newSide = info.as(SideID.class).orElseThrow();
                ensureMatches(CardInstance.class, changeTargets)
                    .forEach(c -> {
                        c.setUser(newSide);
                        eventList.add(GameEvent.continuous(state, change.change(), info));
                    });
            }

            // Called to set a card's owner
            case setOwner -> {
                SideID newSide = info.as(SideID.class).orElseThrow();
                ensureMatches(CardInstance.class, changeTargets)
                    .forEach(c -> {
                        c.setOwnerInstance(newSide);
                        eventList.add(GameEvent.continuous(state, change.change(), info));
                    });
            }

            // Called to set a card's name
            case setName -> {
                String newName = info.as(String.class).orElseThrow();
                ensureMatches(CardInstance.class, changeTargets)
                    .forEach(c -> {
                        c.setNameInstance(newName);
                        eventList.add(GameEvent.continuous(state, change.change(), info));
                    });
            }

            // Called when a card is undisplaced by an effect duration ending
            case systemUndisplace -> {
                ensureMatches(CardInstance.class, changeTargets)
                    .forEach(c -> {
                        effectAbbreviationMove(eventList, effectChange, c, c.getUndisplacementPosition(), c.getUndisplacementPosition(), activeContinuous);
                    });
            }

            // --- From Game Flow ---
            case matchStart -> {
                state.gameGoing = true;
                state.opportunityHolder = state.getCommander(SideID.ONE);

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.START_OF_GAME)));
            }

            case matchEnd -> {
                state.gameGoing = false;

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.END_OF_GAME)));
            }

            case setupAddOrDraw -> {
                // Make every option for the players
                final Map<SideID, List<List<Chooseable.GameChoiceChange>>> options = new EnumMap<>(SideID.class);
                for (SideID side : List.of(SideID.ONE, SideID.TWO)) {
                    final CommanderInstance commander = state.getCommander(side);
                    final EffectChangeInstance addChange = // Target type doesn't matter
                        new EffectChangeInstance(EffectChange.system(EffectChangeType.setupAdd), commander, 0, state.nextEffectID, null);
                    // A choice for every card in the deck with <= the max material to add
                    final List<Chooseable.GameChoiceChange> sideOptions = new ArrayList<>(commander.getDeck().contents.stream()
                        .filter(card -> {
                            VariableGameNum payment = getMaterialPaymentNum(card, activeContinuous);
                            return payment != null && payment.baseValue <= MAX_MATERIAL_TO_ADD;
                        })
                        .map(card -> new Chooseable.GameChoiceChange(addChange,
                            ChangeInfo.AndInfo(ChangeInfo.SetupDrawPaying(), ChangeInfo.Target(card))))
                        .toList());
                    // And the choice to draw instead
                    sideOptions.add(new Chooseable.GameChoiceChange(
                        new EffectChangeInstance(EffectChange.system(EffectChangeType.setupDraw), commander, 0, state.nextEffectID, null),
                        ChangeInfo.OnTarget(commander, 1)));
                    // One choice, from every option
                    options.put(side, List.of(sideOptions));
                }

                // Ask which option is used.
                final Chooseable.GameChoiceChange[] choices = new Chooseable.GameChoiceChange[2];
                simultaneousSelection(side ->
                    choices[side == SideID.ONE ? 0 : 1] = getPlayerChangeChoice(toController(side), options.get(side)).getFirst());

                for (Chooseable.GameChoiceChange choice : choices) {
                    systemRecursiveChange(choice.change().getTypeInstance(), choice.info(), eventList);
                }
            }

            case setupAdd -> {
                final CardInstance toAdd = info.as(CardInstance.class).orElseThrow();
                final CommanderInstance adding = state.getCommander(toAdd.getOwnerInstance());
                // The added card's material cost is taken from the first turn's collection.
                if (info.has(ChangeInfo.SetupDrawPaying.class)) {
                    final VariableGameNum payment = getMaterialPaymentNum(toAdd, activeContinuous);
                    adding.setStartingMaterialPayment(payment == null ? 0 : payment.baseValue);
                }
                final Position newPosition = adding.getHand().position;
                effectAbbreviationMove(eventList, effectChange, toAdd, newPosition, newPosition, activeContinuous);
            }

            case setupDraw -> {
                final CommanderInstance drawing = info.as(CommanderInstance.class).orElseThrow();
                final int draws = info.strengthOr0();
                effectAbbreviationDraw(eventList, effectChange,
                    drawing.getSide() == SideID.ONE ? List.of(draws, 0) : List.of(0, draws), activeContinuous);
            }

            case draw4AndRetry -> {
                final List<CommanderInstance> commanders = List.of(state.getCommander(SideID.ONE), state.getCommander(SideID.TWO));
                // Both commanders draw 4, keeping track of which cards each drew.
                final List<List<CardInstance>> handsBefore = commanders.stream()
                    .map(commander -> List.copyOf(commander.getHand().contents)).toList();
                effectAbbreviationDraw(eventList, effectChange, List.of(4, 4), activeContinuous);
                final List<List<CardInstance>> drawn = new ArrayList<>(2);
                for (int i = 0; i < 2; i++) {
                    final List<CardInstance> before = handsBefore.get(i);
                    drawn.add(commanders.get(i).getHand().contents.stream().filter(card -> !before.contains(card)).toList());
                }

                // Give both commanders the option to retry
                final boolean[] isRetrying = new boolean[2];
                simultaneousSelection(side -> isRetrying[side == SideID.ONE ? 0 : 1] =
                    getPlayerOption(toController(side), new Chooseable.GameChoice(null, EventInfo.retryForSetup())));

                // Done for both before either draws, so the log reads in order.
                // A retrying commander shuffles the 4 cards they drew back
                for (int i = 0; i < 2; i++) {
                    if (!isRetrying[i]) continue;
                    final CommanderInstance retrying = commanders.get(i);
                    drawn.get(i).forEach(card ->
                        effectAbbreviationMove(eventList, effectChange, card, retrying.getDeck().position, activeContinuous));
                    systemRecursiveChange(EffectChangeType.shuffleDeck, ChangeInfo.Target(retrying), eventList);
                }
                // Then draws 4 again.
                if (isRetrying[0] || isRetrying[1]) {
                    effectAbbreviationDraw(eventList, effectChange,
                        List.of(isRetrying[0] ? 4 : 0, isRetrying[1] ? 4 : 0), activeContinuous);
                }
            }

            // --- Turn loop below ---
            case gainCollectionMaterial -> {
                for (CommanderInstance commander : state.getCommanders()) {
                    int removedByFirstTurn = state.turn == 1 ? commander.getStartingMaterialPayment() : 0;
                    final int gained = commander.getCollectionBase() + commander.getBonusCollection();
                    final int actuallyGained = Math.max(MINIMUM_COLLECTION, gained);
                    final int oldBase = commander.getCollectionBase();
                    final int newBase = commander.getCollectionBase() - 1;
                    commander.setCollectionBase(newBase);

                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.collectionGain(oldBase, newBase, commander.getBonusCollection(), removedByFirstTurn, commander, gained != actuallyGained),
                        commander.getCommanderOneVis(), commander.getCommanderTwoVis())
                    );

                    effectRecursiveChange(EffectChangeType.GainMaterial, null, eventList,
                        ChangeInfo.NoLegalityCheck(ChangeInfo.OnTarget(commander, ChangeInfo.Strength(actuallyGained - removedByFirstTurn))));
                }
            }

            case drawPhaseDraw -> {
                // "If this card is drawn" still refers to this, but something may refer to
                // "If this card is drawn by an Effect", which doesn't include this.
                List<Integer> drawList = Draw2PerTurn ? List.of(2, 2) : List.of(1, 1);
                effectAbbreviationDraw(eventList, effectChange, drawList, activeContinuous);
            }

            case setFirstOpportunity -> {
                CommanderInstance originalHolder = state.firstOpportunity;
                if (state.turn % 2 == 1) { // The turn counter starts at 1, so on odd turns, commander 1 has opportunity
                    state.firstOpportunity = state.getCommander(SideID.ONE);
                    state.opportunityHolder = state.getCommander(SideID.ONE);
                }
                else {
                    state.firstOpportunity = state.getCommander(SideID.TWO);
                    state.opportunityHolder = state.getCommander(SideID.TWO);
                }

                eventList.add(GameEvent.system(state, effectChange,
                    EventInfo.swapFirstOpportunity(originalHolder, state.firstOpportunity)));
            }

            case startDrawPhase -> {
                state.phase = Phase.DRAW;
                state.mainTimingPoint = MainTimingPoint.D0;

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.D0)));
            }

            case endDrawPhase -> {
                state.mainTimingPoint = MainTimingPoint.D1;

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.D1)));

            }

            case startBuildPhase -> {
                state.phase = Phase.BUILD;
                state.mainTimingPoint = MainTimingPoint.B0;

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.B0)));

                // Frozen Counter Removal
                systemRecursiveChange(EffectChangeType.frozenRemoval,
                    ChangeInfo.Targets(livingObjects.stream().filter(l -> l.hasCounter(CounterType.Frozen)).toList()),
                    eventList);

                // Ethereal Doubling. Displacement is handled by ResolveAfterChange.
                systemRecursiveChange(EffectChangeType.etherealDouble,
                    ChangeInfo.Targets(livingObjects.stream().filter(l -> l.hasCounter(CounterType.Ethereal)).toList()),
                    eventList);
            }

            case beforeOpportunity -> {
                state.mainTimingPoint = MainTimingPoint.B1;

                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.B1)));
            }

            case commanderOpportunity -> {
                // Set timing point
                state.mainTimingPoint = MainTimingPoint.B2;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.B2)));

                // Get all legal effects. If all are optional, then they can pass.
                List<Chooseable.GameChoice> effectsToChoose = getGameChoices(state.opportunityHolder,
                    // Only what can be used for an opportunity to play. Triggers are used in the trigger chain after it.
                    getAvailableEffects(activeContinuous).stream()
                        .filter(e -> e.getTypeInstance() == EffectType.Activatable || e.getTypeInstance() == EffectType.Opportunity)
                        .toList(),
                    activeContinuous, List.of(eventList),
                    Chooseable.GameChoice.PASS(state.opportunityHolder, state.nextEffectID));
                resolveEffect(getPlayerChoice(toController(state.opportunityHolder), List.of(effectsToChoose))
                    .getFirst()); // Only one List<GameChoice> is given.

                // ResolveEffect adds to log itself.
            }

            case swapOpportunity -> {
                CommanderInstance originalHolder = state.opportunityHolder;
                state.opportunityHolder = state.getCommander(state.opportunityHolder.getSide().opponentOf());

                eventList.add(GameEvent.system(state, effectChange, EventInfo.swapOpportunity(originalHolder, state.opportunityHolder)));
            }

            case endBuildPhase -> {
                state.mainTimingPoint = MainTimingPoint.B3;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.B3)));

                state.firstToPass = state.opportunityHolder; // Since opportunity is swapped again before build ends, the first to pass is the current holder.
                eventList.add(GameEvent.system(state, effectChange, EventInfo.setFirstToPass(state.firstToPass)));
            }

            case startCombatPhase -> {
                state.phase = Phase.COMBAT;
                state.resolvedLanes = new ArrayList<>();
                state.mainTimingPoint = MainTimingPoint.C0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.C0)));

                state.laneSelector = state.firstToPass;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.setFirstLaneSelector(state.laneSelector)));
            }

            case commanderLaneSelection -> {
                state.mainTimingPoint = MainTimingPoint.C1;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.C1)));

                state.selectedLane = getCommanderNumber(toController(state.laneSelector), List.of(getAvailableLanes())).getFirst();
                state.resolvedLanes.add(state.selectedLane); // Each lane can only be selected once per Combat Phase.
                eventList.add(GameEvent.system(state, effectChange, EventInfo.setSelectedLane(state.selectedLane)));
            }

            case commanderActionListSelection -> {
                state.mainTimingPoint = MainTimingPoint.C2;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.C2)));

                // Each lane has its own chosen actions
                state.playerOneChosenActionList = new ArrayList<>();
                state.playerTwoChosenActionList = new ArrayList<>();

                List<LivingObject> testing = livingObjects;
                // Get available actions in the selected lane
                List<EffectInstance> allAvailable = new ArrayList<>(state.field.getLane(state.selectedLane).stream()
                    .map(ZoneInstance::getCards)
                    .flatMap(List::stream)
                    .map(CardInstance::getInstancedEffects)
                    .flatMap(List::stream)
                    .filter(e -> e.getTypeInstance() == EffectType.Action && isEffectLegal(e, activeContinuous, testing))
                    .toList());
                // Also add available commander actions (which they usually don't have, but an Effect can add an action)
                allAvailable.addAll(state.getCommanders().stream().map(LivingObject::getInstancedEffects).flatMap(List::stream)
                    .filter(e -> e.getTypeInstance() == EffectType.Action && isEffectLegal(e, activeContinuous, testing))
                    .toList());
                final long actualPlayer1Actions = allAvailable.stream().filter(e -> e.getUser().getUser() == SideID.ONE).count();
                final long actualPlayer2Actions = allAvailable.stream().filter(e -> e.getUser().getUser() == SideID.TWO).count();
                // Add empty actions for each action that is optional
                allAvailable.addAll(allAvailable.stream().filter(EffectInstance::isOptionalInstance).map(EffectInstance::toEmptyAction).toList());

                // Each commander makes one choice per action they have, every choice having every one of their actions as options.
                // An action and its empty action share an ID, so the controller makes each action be chosen once, normally or empty.
                // Mandatory actions have no empty action, so they're always chosen.
                // The options are made on this thread first. Only asking the players happens at the same time.
                final Map<SideID, List<List<Chooseable.GameChoice>>> actionChoices = new EnumMap<>(SideID.class);
                for (SideID side : List.of(SideID.ONE, SideID.TWO)) {
                    final int numActions = (int) (side == SideID.ONE ? actualPlayer1Actions : actualPlayer2Actions);
                    final List<Chooseable.GameChoice> sideActions =
                        // Declining is per action, by its empty action, so there's no choice to decline them all.
                        getGameChoices(state.getCommander(side), allAvailable, activeContinuous, List.of(eventList), null);
                    actionChoices.put(side, Collections.nCopies(numActions, sideActions));
                }
                // Also sets the state's remaining action list for the player.
                Consumer<SideID> addToActionList = side -> {
                    final List<List<Chooseable.GameChoice>> sideChoices = actionChoices.get(side);
                    final List<Chooseable.GameChoice> choices = sideChoices.isEmpty()
                        ? new ArrayList<>() : new ArrayList<>(getPlayerChoice(toController(side), sideChoices));
                    if (side == SideID.ONE) {
                        state.playerOneRemainingActionList = choices;
                    } else state.playerTwoRemainingActionList = choices;
                };
                simultaneousSelection(addToActionList);

                // Target declaring.
                for (Chooseable.GameChoice action : Stream.of(state.playerOneRemainingActionList, state.playerTwoRemainingActionList)
                        .flatMap(List::stream).toList()) {
                    record LivingTarget(LivingObject user, TargetInstance targeting) { }
                    List<LivingTarget> declaredTargets = new ArrayList<>();
                    // For every action
                    action.effect().getInstanceCost().stream().filter(c -> c.getTypeInstance().getSimultType() == SimultType.Target)
                        // For every target effect
                        .forEach(c -> getPlayerChangeChoice(toController(action.effect().getUser().getUser()),
                                getChoiceChanges(c, activeContinuous, List.of(eventList)))
                            .stream().map(g -> g.info().allAs(TargetInstance.class))
                            .flatMap(List::stream)
                            // Add the target and it's user to declaredTargets
                            .forEach(t -> declaredTargets.add(new LivingTarget(action.effect().getUser(), t))));
                    // Add the declared target to each card (This is done later because getChoiceChanges uses declared targets)
                    declaredTargets.forEach(
                        t -> t.user.addDeclaredTarget(t.targeting)
                    );
                    // Now, when the action fully resolves, this target will be selected (in the same order)
                }
            }

            case doNextAction -> {
                final Chooseable.GameChoice one = !state.playerOneRemainingActionList.isEmpty() ? state.playerOneRemainingActionList.getFirst() : null;
                final Chooseable.GameChoice two = !state.playerTwoRemainingActionList.isEmpty() ? state.playerTwoRemainingActionList.getFirst() : null;
                if (one == null && two == null) return;
                if (one == null) {
                    // Add available action to the chosen action list (which is revealed)
                    state.playerTwoChosenActionList.add(state.playerTwoRemainingActionList.getFirst());
                    resolveEffect(two);
                    // After resolution, remove it from the remaining action list.
                    state.playerTwoRemainingActionList.removeFirst();
                }
                else if (two == null) {
                    state.playerOneChosenActionList.add(state.playerOneRemainingActionList.getFirst());
                    resolveEffect(one);
                    state.playerOneRemainingActionList.removeFirst();
                }
                else {
                    state.playerOneChosenActionList.add(state.playerOneRemainingActionList.getFirst());
                    state.playerTwoChosenActionList.add(state.playerTwoRemainingActionList.getFirst());
                    resolveEffects(List.of(one, two), true);
                    state.playerOneRemainingActionList.removeFirst();
                    state.playerTwoRemainingActionList.removeFirst();
                }
                // ResolveEffect adds to the log itself

                state.mainTimingPoint = MainTimingPoint.C3;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.C3)));
            }

            case swapLaneSelector -> {
                state.laneSelector = state.getCommander(state.laneSelector.getSide().opponentOf());
                eventList.add(GameEvent.system(state, effectChange, EventInfo.setNewLaneSelector(state.laneSelector)));
            }

            case endCombatPhase -> {
                state.resetCombatSubstate();
                state.mainTimingPoint = MainTimingPoint.C4;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.C4)));

                // Flame Counters
                systemRecursiveChange(EffectChangeType.flameRemoval, ChangeInfo.Targets(livingObjects.stream().filter(l -> l.hasCounter(CounterType.Flame)).toList()), eventList);
            }

            case startAftermathPhase -> {
                state.phase = Phase.AFTERMATH;
                state.mainTimingPoint = MainTimingPoint.A0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.A0)));
            }

            case commanderAftermathMovement -> {
                state.mainTimingPoint = MainTimingPoint.A1;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.A1)));

                final EffectChangeInstance moveChange1 =
                    new EffectChangeInstance(EffectChange.of(EffectChangeType.MoveForwards, List.of(TargetType.CardsYouControl,
                        TargetType.AttackZonesAndOpenField), 1),
                        state.getCommander(SideID.ONE), 0, state.nextEffectID, null);
                final EffectChangeInstance moveChange2 =
                    new EffectChangeInstance(EffectChange.of(EffectChangeType.MoveForwards, List.of(TargetType.CardsYouControl,
                            TargetType.AttackZonesAndOpenField), 1),
                        state.getCommander(SideID.TWO), 0, state.nextEffectID, null);

                // Create options
                final List<List<List<Chooseable.GameChoiceChange>>> movementChoices = List.of(
                    getChoiceChanges(moveChange1, activeContinuous, state.justHappened),
                    getChoiceChanges(moveChange2, activeContinuous, state.justHappened));
                final Chooseable.GameChoiceChange[] chosen = new Chooseable.GameChoiceChange[2];
                simultaneousSelection(side -> {
                    final int i = side == SideID.ONE ? 0 : 1;
                    // A commander with nothing that can move has no choice to make.
                    var choiceList = movementChoices.get(i);
                    if (choiceList.isEmpty() || choiceList.getFirst().isEmpty()) return;
                    final List<Chooseable.GameChoiceChange> choice = getPlayerChangeChoice(toController(side), choiceList);
                    chosen[i] = choice.getFirst();
                });
                final List<Chooseable.GameChoiceChange> movements = Arrays.stream(chosen)
                    .filter(move -> move != null && !move.info().has(ChangeInfo.FailedUse.class))
                    .toList();
                resolveSimultaneous(movements.stream().map(move -> new ResolvingChange(move, activeContinuous)).toList(), eventList);
            }

            case checkForWin -> {
                // Commanders are destroyed when put below one health.
                final boolean commander1Destroyed = state.getCommander(SideID.ONE).isDestroyed();
                final boolean commander2Destroyed = state.getCommander(SideID.TWO).isDestroyed();
                if (commander1Destroyed || commander2Destroyed) {
                    // If both are destroyed, it's a draw. Otherwise, the one that isn't destroyed wins.
                    final GameResultType result1 = commander1Destroyed && commander2Destroyed ? GameResultType.DRAW
                        : commander1Destroyed ? GameResultType.LOSS : GameResultType.WIN;
                    final GameResultType result2 = commander1Destroyed && commander2Destroyed ? GameResultType.DRAW
                        : commander2Destroyed ? GameResultType.LOSS : GameResultType.WIN;
                    state.setGameResult(List.of(
                        new GameResult(room.getController1().getCommander(), result1),
                        new GameResult(room.getController2().getCommander(), result2)
                    ));
                    // The game ends.
                    state.gameGoing = false;
                } // Else continue
            }

            case endAftermathPhase -> {
                state.mainTimingPoint = MainTimingPoint.A2;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newMainTiming(MainTimingPoint.A2)));

                // Aftermath Discard
                // For every commander
                for (CommanderInstance commander : state.getCommanders()) {
                    final int maxHandSize = commander.getMaxHandSizeInstance();
                    final int currentSize = commander.getHand().contents.size();
                    // If their current hand size is larger than their max
                    if (currentSize > maxHandSize) {
                        int numDiscards = currentSize - maxHandSize;
                        // Make them choose to discard
                        for (Chooseable.GameChoiceChange discard : getPlayerChangeChoice(
                            toController(commander.getSide()),
                            getChoiceChanges(
                                new EffectChangeInstance( // The number of cards they're over, from their own hand.
                                    EffectChange.of(EffectChangeType.aftermathDiscard,
                                        List.of(TargetType.CardsInHand, TargetType.CardsYouUse), VariableGameNum.Num(numDiscards)),
                                    commander, 0, state.nextEffectID, null
                                ),
                                activeContinuous,
                                List.of(eventList)
                            )
                        )) {
                            systemRecursiveChange(discard.change().getTypeInstance(), discard.info(), eventList);
                        }
                    }
                }
            }

            case endOfTurn -> {
                state.subTimingPoint = SubTimingPoint.E0;
                eventList.add(GameEvent.system(state, effectChange, EventInfo.newSubTiming(SubTimingPoint.E0)));
            }

            default -> throw new IllegalArgumentException("System EffectChangeType (" + currentType + ") is not implemented.");
        }}
        // --- State Effects ---
        else if (effectChange.getTypeInstance().getAffectingType().contains(AffectingType.State)) {
            switch (currentType) {
                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AddPhase(Phase phase) -> {

                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.SkipPhase(Phase phase) -> {

                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.RemovePhase(Phase phase) -> {

                }

                case SkipCurrentPhase -> {

                }

                case RemoveCurrentPhase -> {

                }

                default -> throw new IllegalArgumentException("State EffectChangeType (" + currentType + ") is not implemented.");
            }
            // These go up to being continuous when turned into duration. All of these effects, except skip current phase, and remove current phase,
            // or their counterparts for skipping and removing when the phase happens to be that phase, must have a duration to do anything.
            createDuration(effectChange, info, change.change().getUser());
        }
        // --- Living Object Effects ---
        else if (changeTargets.isEmpty()) throw new IllegalArgumentException("Change does not match any filter in resolveSingleChange (" + change + ")");
        else for (LivingObject target : changeTargets) {
            switch (currentType) {
                case EffectChangeType t when t.getSimultType() == SimultType.Target -> {
                    final TargetInstance targeting = TargetInstance.to(user, target, effectChange);
                    user.addTarget(targeting);
                    // Targeting a zone targets every card on it (CR17.3.1), so this can't only check the target itself.
                    final List<CardInstance> toUnshroud = isDamagingToTarget(effectChange.getEffectFrom())
                        ? state.getCards().stream().filter(c -> c.isShrouded() && targeting.isTarget(c)).toList()
                        : List.of();

                    // Add target event
                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.target(target).addRandom(info),
                        user.getCommanderOneVis(),
                        user.getCommanderTwoVis()
                    ));

                    // Add unshroud event
                    toUnshroud.forEach(c -> effectRecursiveChange(EffectChangeType.targetUnshroud, user, eventList, ChangeInfo.Target(c)));
                }

                case Shroud -> {
                    ensureMatches(CardInstance.class, target).ifPresent(c -> {
                        c.setShrouded(true);
                        c.setFaceUp(false);
                        eventList.add(GameEvent.of(state, effectChange,
                            EventInfo.shroud(c),
                            target.getCommanderOneVis(),
                            target.getCommanderTwoVis()
                        ));
                    });
                }

                case Unshroud, UnshroudAll, targetUnshroud -> {
                    ensureMatches(CardInstance.class, target).ifPresent(c -> {
                        target.setShrouded(false);
                        target.setFaceUp(true);
                        eventList.add(GameEvent.of(state, effectChange,
                            EventInfo.unshroud(c),
                            target.getCommanderOneVis(),
                            target.getCommanderTwoVis()
                        ));
                    });
                }

                case EffectChangeType t when t.getSimultType() == SimultType.Place -> {
                    // The self placement effect is only for the information of what zones the card can be placed on.
                    if (t == EffectChangeType.selfPlacementEffect) continue;

                    ChangeInfo.Placement p = change.info().as(ChangeInfo.Placement.class).orElseThrow();
                    final CardInstance toPlace = p.cardToPlace();
                    // Since the loop is over every LivingObject, and the UsedCards are also LivingObject,
                    // only perform the placement if toPlace is the target.
                    if (!toPlace.equals(target)) continue;

                    final Position placedOn = p.zonePlacedOn().getInstancePosition();
                    // Checked before anything is used or paid, so a placement that fails costs nothing.
                    if (isMoveTakenBySimultaneous(eventList, effectChange, toPlace, placedOn)) continue;

                    // Get what the target does to used cards
                    final List<EffectChangeInstance> usedChanges = getAllUsedChanges(toPlace, activeContinuous);
                    // For all used cards
                    for (LivingObject l : p.usedCards()) {
                        // Do the change
                        for (EffectChangeInstance usedChange : usedChanges) {
                            resolveChanges(List.of(usedChange), // Making it a list so it resolves in the written order.
                                List.of(l), eventList, ChangeInfo.None());
                        }
                    }

                    // Then Resolve the place cost of the card being placed, unless it has no cost. This includes any material cost to be paid.
                    List<LivingObject> possibleCostTargets = livingObjects.stream().filter(l -> !l.equals(toPlace)).toList();
                    if (!(currentType.getDetail() instanceof ChangeDetail.PlaceNoCost))
                        // The material was chosen with the placement, so its discount is paid too.
                        withPlaceDiscount(toPlace,
                            m -> m - (p.baseMaterial() - p.actualMaterial()),
                            () -> {
                                resolveEffectBetween(getGameChoice(toPlace.getInstancedPlaceCost(), activeContinuous, List.of(eventList)), possibleCostTargets);
                                return null;
                            }
                        );

                    // Actually move the card onto the field
                    effectAbbreviationMove(eventList, effectChange, toPlace, placedOn, placedOn, activeContinuous, false);

                    // If placing shrouded
                    if (p.shrouded()) {
                        toPlace.setFaceUp(false);
                        toPlace.setShrouded(true);
                    }

                    // This is just the event of placing the card, paying costs make all their own events.
                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.placement(
                            toPlace,
                            p.zonePlacedOn(),
                            p.shrouded(),
                            p.usedCards()
                        ).addRandom(info),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                    // Effects that occur after the placement, determined by the effectChangeType.
                    // The change was checked for legality before, so this is fine.
                    switch (currentType) {
                        case PlaceAsToken -> {
                            effectRecursiveChange(
                                EffectChangeType.ChangeToToken, user, eventList,
                                ChangeInfo.Target(toPlace), VariableGameNum.ONE(), effectChange.getEffectID(),
                                EffectDuration.UNTIL_TARGET_LEAVES_FIELD()
                            );
                        }
                        case PlaceWith1Health -> {
                            eventList.add(GameEvent.of(state, effectChange,
                                EventInfo.setHealth(toPlace, toPlace.getHealthInstance(), 1),
                                toPlace.getCommanderOneVis(), toPlace.getCommanderTwoVis()));
                            // There is no "Set Health" change
                            toPlace.setHealthInstance(1);
                        }
                    }
                }

                case PayMaterial -> {
                    final CommanderInstance usingCommander = ensureMatches(CommanderInstance.class, target).orElse(state.getCommander(user.getUser()));
                    final int originalMaterial = usingCommander.getMaterial();
                    final int materialOriginallyPaid;
                    final int materialActuallyPaid;
                    final int remainingMaterial;
                    Optional<ChangeInfo.Placement> isPlacement = info.as(ChangeInfo.Placement.class);
                    if (isPlacement.isEmpty()) { // Normal payment change, just based on strength
                        materialOriginallyPaid = info.strengthOr0();
                        materialActuallyPaid = discountedMaterial(effectChange.getEffectFrom(), materialOriginallyPaid); // Add continuous checks here
                    } else { // Payment change is a place cost
                        ChangeInfo.Placement p = isPlacement.get();
                        materialOriginallyPaid = p.baseMaterial() + p.materialIncrease(); // Base material + material bonus from cards used
                        materialActuallyPaid = p.actualMaterial() + p.materialIncrease(); // Base material with discount + material bonus from cards used
                    }
                    remainingMaterial = originalMaterial - materialActuallyPaid;

                    usingCommander.setMaterial(remainingMaterial);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.materialPay(
                            originalMaterial,             // Commander's original material
                            materialOriginallyPaid,       // The material that would be paid without discount
                            materialActuallyPaid,         // The material that was paid with discount
                            remainingMaterial             // The material remaining after material removed from commander
                        ).addTarget(usingCommander),
                        usingCommander.getCommanderOneVis(),
                        usingCommander.getCommanderTwoVis()
                    ));
                }

                case GainMaterial -> {
                    final CommanderInstance usingCommander = ensureMatches(CommanderInstance.class, target)
                        .orElse(state.getCommander(target.getUser()));
                    final int originalMaterial = usingCommander.getMaterial();
                    final int materialGain = info.strengthOr0();
                    final int finalMaterial = originalMaterial + materialGain;

                    usingCommander.setMaterial(finalMaterial);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.materialGain(
                            originalMaterial,
                            materialGain,
                            finalMaterial
                        ).addTarget(usingCommander),
                        usingCommander.getCommanderOneVis(),
                        usingCommander.getCommanderTwoVis()
                    ));
                }

                case Damage, DamageAll -> {
                    if (!hasHealth(target)) // Damage cannot be done on things not on the field.
                        throw new IllegalStateException(target + " isn't on the field to be dealt damage.");
                    final int startingDamage = info.strengthOr0();
                    final int curFortification = target.getCounterNum(CounterType.Fortification);
                    final int fortificationRemoved;
                    final int damage;
                    /* Fortification Counters
                    When a card on the field or a commander with fortification is dealt 2 or more
                    damage via an attack, it lowers the damage by the amount of Fortification Counters
                    it has, to a minimum of 1, then removes Fortification Counters equal to the amount of
                    damage reduced. (Damage that doesn’t come from an attack ignores Fortification Counters.)
                     */
                    if (startingDamage >= 2
                        && !info.has(ChangeInfo.FortificationImmune.class)
                        && isAttack(effectChange.getEffectFrom())) {
                        fortificationRemoved = Math.min(curFortification, startingDamage - 1);
                        damage = startingDamage - fortificationRemoved;
                    } else {
                        fortificationRemoved = 0;
                        damage = startingDamage;
                    }
                    final int newHealth = target.getHealthInstance() - damage;
                    target.setHealthInstance(newHealth);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.onTarget(
                            target,
                            EventInfo.damage(
                                startingDamage, // original damage
                                damage, // actual damage
                                newHealth, // new health of the thing
                                fortificationRemoved // damage reduced by fortification
                            )
                        ).addRandom(info).addIdentifier(false),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                    if (fortificationRemoved != 0) {
                        effectRecursiveChange(EffectChangeType.RemoveFortificationCounters, user, eventList,
                            ChangeInfo.AndInfo(ChangeInfo.CounterLoss(), ChangeInfo.OnTarget(target, ChangeInfo.Strength(fortificationRemoved))));
                    }
                }

                case HalveHealthRoundedDown -> {
                    final int startingHealth = target.getHealthInstance();
                    final int remainingHealth = target.getHealthInstance() / 2;
                    target.setHealthInstance(remainingHealth);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.halveHealth(
                            target,
                            startingHealth,
                            remainingHealth,
                            false
                        ).addIdentifier(false),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis())
                    );
                }

                case HalveHealthRoundedUp -> {
                    final int startingHealth = target.getHealthInstance();
                    final int remainingHealth;
                    if (startingHealth == 0) remainingHealth = 0;
                    else remainingHealth = startingHealth % 2 == 0 ?
                        target.getHealthInstance() / 2 : target.getHealthInstance() / 2 + 1;
                    target.setHealthInstance(remainingHealth);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.halveHealth(
                            target,
                            startingHealth,
                            remainingHealth,
                            true
                        ).addIdentifier(false),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis())
                    );
                }

                case Restore, RestoreAll -> {
                    if (!hasHealth(target)) // Restoration cannot be done to things not on the field.
                        throw new IllegalStateException(target + " isn't on the field to be restored.");
                    final int StartingRestoration = info.strengthOr0();

                    /* Infection Counters
                    When a card on the field or a commander with Infection Counter(s) would be
                    restored by an amount R, it is instead restored by R minus M, where M is 2R
                    (max number of Infection Counters on the card).
                    Then, the number of Infection Counters decreases by M.
                     */
                    final int startingInfection = target.getCounterNum(CounterType.Infection);
                    final int cap = 2 * StartingRestoration;
                    final int InfectionReduction = Math.min(cap, startingInfection);
                    final int effectiveRestore = StartingRestoration - InfectionReduction;
                    // Can be negative, which would make this deal damage (is not considered "damage")

                    final int newHealth = target.getHealthInstance() + effectiveRestore;
                    target.setHealthInstance(newHealth);

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.onTarget(
                            target,
                            EventInfo.restoration(
                                StartingRestoration,
                                effectiveRestore,
                                newHealth,
                                InfectionReduction
                            )
                        ).addIdentifier(true),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                    if (InfectionReduction != 0) {
                        effectRecursiveChange(EffectChangeType.RemoveInfectionCounters, user, eventList,
                            ChangeInfo.AndInfo(ChangeInfo.CounterLoss(), ChangeInfo.OnTarget(target, ChangeInfo.Strength(InfectionReduction))));
                    }
                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AddCounters(CounterType counterType) -> {
                    final int originalCounters = Math.toIntExact(target.getCounters().stream()
                        .filter(counter -> counter == counterType).count());
                    boolean affected = isAffectedByCounter(target, counterType, activeContinuous);
                    // Don't add if not affected by the CounterType.
                    if (affected) target.addCounter(counterType, info.strengthOr0());
                    final int newCounters = Math.toIntExact(target.getCounters().stream().filter(counterType::equals).count());

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.onTarget(target,
                            EventInfo.andInfo(
                                EventInfo.unaffected(!affected),
                                EventInfo.counterGain(
                                    counterType,
                                    originalCounters,
                                    newCounters
                                )
                            )
                        ),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.RemoveCounters(CounterType counterType) -> {
                    final int originalCounters = Math.toIntExact(target.getCounters().stream()
                        .filter(counter -> counter == counterType).count());
                    target.removeCounter(counterType, info.strengthOr0());
                    final int newCounters = Math.toIntExact(target.getCounters().stream().filter(counterType::equals).count());

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.onTarget(target,
                            EventInfo.counterRemoved(
                                counterType,
                                originalCounters,
                                newCounters,
                                info.has(ChangeInfo.CounterLoss.class)
                            )
                        ),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                }

                case Draw -> {
                    // Abbreviation draws for each commander based on the nums in the given list.
                    if (user.getUser() == SideID.ONE) effectAbbreviationDraw(eventList, effectChange, List.of(info.strengthOr0(), 0), activeContinuous);
                    else if (user.getUser() == SideID.TWO) effectAbbreviationDraw(eventList, effectChange, List.of(0, info.strengthOr0()), activeContinuous);
                    else throw new ResolutionException("Draw change (" + effectChange + ") whose user isn't ONE or TWO.");
                }

                case DrawFromOpponentsDeck -> {
                    // Abbreviation draws for each commander based on the nums in the given list.
                    if (user.getUser() == SideID.ONE) effectAbbreviationDraw(eventList, effectChange, List.of(info.strengthOr0(), 0), true, activeContinuous);
                    else if (user.getUser() == SideID.TWO) effectAbbreviationDraw(eventList, effectChange, List.of(0, info.strengthOr0()), true, activeContinuous);
                    else throw new ResolutionException("Draw change (" + effectChange + ") whose user isn't ONE or TWO.");
                }

                case AddToHand, ReturnMaterialToHand, AddToHandWith1Rage -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            Position newPosition = state.getCommander(c.getOwnerInstance()).getHand().position;
                            effectAbbreviationMove(eventList, effectChange,
                                c, newPosition, newPosition, activeContinuous);
                        }
                    );
                }

                case SendToDecisiveDeck, SendMaterialToDecisiveDeck -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            Position newPosition = state.getCommander(c.getOwnerInstance()).getDecisivePile().position;
                            effectAbbreviationMove(eventList, effectChange,
                                c, newPosition, newPosition, activeContinuous);
                        }
                    );
                }

                case ShuffleCard, ShuffleMaterial -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            Position newPosition = state.getCommander(c.getOwnerInstance()).getDeck().position;
                            effectAbbreviationMove(eventList, effectChange,
                                c, newPosition, newPosition, activeContinuous);
                        }
                    );
                }

                case Discard, SendToDiscard, DiscardMaterial -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            Position newPosition = state.getCommander(c.getOwnerInstance()).getDiscardPile().position;
                            effectAbbreviationMove(eventList, effectChange,
                                c, newPosition, newPosition, activeContinuous);
                        }
                    );
                }

                case Destroy, DestroyMaterial -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            if (c.getInstancePosition().getBoardLocation().isField()) {
                                c.setDestroyedState(true);
                                c.setZoneOccupation(false);
                                eventList.add(GameEvent.system(state, effectChange, EventInfo.onTarget(c, EventInfo.destroy(c, c.getHealthInstance()))));
                            } else {
                                effectRecursiveChange(EffectChangeType.SendToDestroyed, user, eventList, change.info());
                            }
                        }
                    );
                    ensureMatches(CommanderInstance.class, target).ifPresent(
                        c -> {
                            c.setDestroyedState(true);
                        }
                    );
                }

                case SendToDestroyed -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            effectAbbreviationMove(eventList, effectChange, c,
                                state.getCommander(c.getOwnerInstance()).getDestroyedPile().position, activeContinuous);
                        }
                    );
                }

                case Undisplace -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            effectAbbreviationMove(eventList, effectChange, c, c.getUndisplacementPosition(), c.getUndisplacementPosition(), activeContinuous);
                        }
                    );
                }

                case MoveForwards, MoveBackwards, MoveLeftOrRight, MoveLeft, MoveRight,
                     MoveDeclaredDirection, MoveForwardsOrBackwards, MoveAnyDirection,
                     MoveAllForwards, MoveAllDeclaredDirection -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            effectAbbreviationMove(eventList, change, c, simultaneous, activeContinuous);
                        }
                    );
                }

                case EffectChangeType t when t.getSimultType() == SimultType.Ride -> {
                    List<CardInstance> targets = info.allAs(CardInstance.class);
                    // The first target is the rider, and the second target is the card to ride.
                    CardInstance rider = targets.getFirst();
                    // Only perform the effect if the target is the rider.
                    if (!target.equals(rider)) continue;
                    CardInstance rode = targets.get(1);

                    boolean resolvedSuccessfully = true;
                    // Resolve the cost changes
                    // (this should be a function, the only reason I'm not using resolve changes is because I need to change the user to be the rider)
                    for (ImmutableEffectChangeObject cost : info.allAs(ImmutableEffectChangeObject.class)) {
                        List<LivingObject> wantedTargets = livingObjects;
                        if (!isEffectLegal(cost, rider, activeContinuous, wantedTargets, 0)) {
                            resolvedSuccessfully = false;
                            break;
                        }
                        List<List<Chooseable.GameChoiceChange>> costChoices =
                            getChoiceChanges(cost, rider, wantedTargets, activeContinuous, state.justHappened);
                        if (costChoices.isEmpty() || costChoices.getFirst().isEmpty()) {
                            resolvedSuccessfully = false;
                            break;
                        }
                        List<Chooseable.GameChoiceChange> playerChoice = getPlayerChangeChoice(toController(rider.getUser()), costChoices);
                        for (Chooseable.GameChoiceChange choiceCost : playerChoice) {
                            resolveSingleChange(choiceCost, choiceCost.change().getTypeInstance(), List.of(choiceCost), eventList, activeContinuous);
                        }
                    }
                    // Moves by the state, which also updates the zones' cards and its undisplacement position.
                    // Otherwise, the rider would be treated as a displaced card.
                    if (resolvedSuccessfully && effectAbbreviationMove(eventList, effectChange, rider,
                        rode.getInstancePosition(), rode.getInstancePosition(), activeContinuous, false)) {
                        setRideState(rider, CardRideState.RIDER);
                        setRideState(rode, CardRideState.RODE);
                        rode.setThisCardsRider(rider);
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.ride(rider, rode, true),
                            rode.getCommanderOneVis(), rode.getCommanderTwoVis()));
                    } else {
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.ride(rider, rode, false),
                            rode.getCommanderOneVis(), rode.getCommanderTwoVis()));
                    }
                }

                case EffectChangeType t when t.getSimultType() == SimultType.Swap -> {
                    final List<CardInstance> toSwap = info.allAs(CardInstance.class);
                    // Since this should only be performed once
                    if (target != toSwap.getFirst()) continue;

                    final CardInstance one = toSwap.getFirst();
                    final CardInstance two = toSwap.get(1);
                    // Null if nothing is riding them, or something else moves their rider.
                    final CardInstance oneRider = getRiderMovedWith(one, change, simultaneous);
                    final CardInstance twoRider = getRiderMovedWith(two, change, simultaneous);

                    final boolean isSecret = info.has(ChangeInfo.Secret.class);
                    final List<CardInstance> swapped = Stream.of(one, oneRider, two, twoRider).filter(Objects::nonNull).toList();
                    final boolean isVisibleToOne = (!isSecret || user.getUser() == SideID.ONE)
                        && swapped.stream().anyMatch(LivingObject::getCommanderOneVis);
                    final boolean isVisibleToTwo = (!isSecret || user.getUser() == SideID.TWO)
                        && swapped.stream().anyMatch(LivingObject::getCommanderTwoVis);

                    // If one card can't move, then neither does.
                    if (isSelectedAgain(change)
                        || isMovedBySimultaneous(effectChange, one) || isMovedBySimultaneous(effectChange, two)
                        || !canSwap(one, oneRider, two, twoRider, activeContinuous)) {
                        addNotResolved(effectChange);
                        eventList.add(GameEvent.of(state, effectChange,
                            EventInfo.FailedSwap(one, two).addSecret(info), isVisibleToOne, isVisibleToTwo));
                        rejoinMount(eventList, effectChange, one, activeContinuous);
                        rejoinMount(eventList, effectChange, two, activeContinuous);
                        continue;
                    }

                    // Everything is found before either moves, since moving one changes what's true for the other.
                    final CardInstance oneMount = getMount(one);
                    final CardInstance twoMount = getMount(two);
                    final Position oneMovesTo = getSwapPosition(one, two);
                    final Position twoMovesTo = getSwapPosition(two, one);
                    moveTogether(eventList, effectChange, one, oneRider, oneMovesTo, activeContinuous);
                    moveTogether(eventList, effectChange, two, twoRider, twoMovesTo, activeContinuous);
                    // What swapped with a rider goes with the mount for the rest of the simultaneous changes, and then has to pay to ride it.
                    if (oneMount != null) { oneMount.setThisCardsRider(two); simultaneousMoves.unpaidMounts.add(oneMount); }
                    if (twoMount != null) { twoMount.setThisCardsRider(one); simultaneousMoves.unpaidMounts.add(twoMount); }

                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.swap(one, oneRider, two, twoRider, oneMovesTo, twoMovesTo)
                            .addSecret(info), isVisibleToOne, isVisibleToTwo));
                }

                case EffectChangeType t when t.getSimultType() == SimultType.Warp -> {
                    final CardInstance toWarp = info.as(CardInstance.class).orElseThrow();
                    // Since the zone to warp to is also a living object
                    if (target != toWarp) continue;

                    final ZoneInstance zone = info.as(ZoneInstance.class).orElseThrow();
                    // Null if nothing is riding it, or something else moves its rider.
                    final CardInstance rider = getRiderMovedWith(toWarp, change, simultaneous);
                    final Position from = toWarp.getInstancePosition();
                    // Keeps its ride state. If it's a rider, then it dismounts after the change.
                    final Position warpTo = Position.field(zone.getInstancePosition().getLane(), zone.getInstancePosition().getFile(),
                        from.getRideState());

                    if (isSelectedAgain(change)
                        || isMovedBySimultaneous(effectChange, toWarp)
                        || !from.getBoardLocation().isField()
                        || !canWarpOnto(toWarp, rider, zone, activeContinuous)) {
                        addNotResolved(effectChange);
                        eventList.add(GameEvent.of(state, effectChange,
                            EventInfo.FailedWarp(toWarp, zone.getInstancePosition()),
                            toWarp.getCommanderOneVis(), toWarp.getCommanderTwoVis()));
                        rejoinMount(eventList, effectChange, toWarp, activeContinuous);
                        continue;
                    }

                    moveTogether(eventList, effectChange, toWarp, rider, warpTo, activeContinuous);
                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.warp(toWarp, rider, from, warpTo),
                        toWarp.getCommanderOneVis(), toWarp.getCommanderTwoVis()));
                }

                case ChangeToAnotherValidTarget -> {
                    ChangeInfo.ChangeTarget i = info.as(ChangeInfo.ChangeTarget.class).orElseThrow();
                    final Position before = i.toChange().getTarget();
                    final int beforeID = i.toChange().getKnownTargetID();
                    i.toChange().setTarget(i.newTarget());
                    i.toChange().setKnownTargetID(i.newID());

                    eventList.add(GameEvent.of(state,
                        effectChange,
                        EventInfo.changeTarget(
                            target,
                            i.toChange(),
                            before,
                            i.newTarget(),
                            beforeID,
                            i.newID()
                        ),
                        target.getCommanderOneVis(),
                        target.getCommanderTwoVis()
                    ));
                }

                // --- Possible Continuous/Duration ---
                // This resolves once when the continuous becomes active by a Living Object.
                // Remaining resolutions for the instanced state of the targets it affects are done in the continuous portion above.
                // Having them here is only for the purpose of including the first log change for the continuous applying.
                case pass -> {
                    ensureMatches(CommanderInstance.class, target)
                        .ifPresent(c -> c.setPassed(true));
                    eventList.add(GameEvent.of(state,
                        effectChange, EventInfo.pass(),
                        user.getCommanderOneVis(), user.getCommanderTwoVis()));
                }

                case Negate, NegateAll -> {
                    if (replaceNegation(effectChange, target, simultaneous, eventList, activeContinuous)) continue;
                    // If not replaced
                    target.setNegated(true);
                    eventList.add(GameEvent.of(state, effectChange,
                        EventInfo.negate(target).addRandom(info),
                        target.getCommanderOneVis(), target.getCommanderTwoVis()));
                }

                case Displace, DisplaceMaterial -> {
                    ensureMatches(CardInstance.class, target).ifPresent(
                        c -> {
                            Position undisplacementPosition = c.getInstancePosition();
                            Position newPosition = state.getCommander(c.getOwnerInstance()).getDisplacedPile().position;
                            effectAbbreviationMove(eventList, effectChange,
                                c, newPosition, undisplacementPosition, activeContinuous);
                        }
                    );
                }

                case Search -> {
                    Optional<CardInstance> searched = ensureMatches(CardInstance.class, target);
                    searched.ifPresent(c -> {
                        c.setSearched(true);
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.target(c).addRandom(info),
                            // Searched cards are visible to both commanders
                            true, true));
                    });
                }

                case Excavate -> {
                    List<CardInstance> excavated = ensureMatches(CommanderInstance.class, target).orElseThrow()
                        .getCardsFromTopOfDeck(info.strengthOr0());
                    excavated.forEach(c -> {
                        c.setExcavated(true);
                        eventList.add(GameEvent.of(state, effectChange, EventInfo.target(c),
                            // Excavated cards are visible to both commanders
                            true, true));
                    });
                }

                case NoShuffleAfterExcavation -> {
                    final CommanderInstance using = info.as(CommanderInstance.class).orElseThrow();
                    // Doesn't do anything initially since it goes at the end of last resolution. Just goes to be set to a duration.
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.noShuffleAfterExcavation(using)),
                            using.getCommanderOneVis(), using.getCommanderTwoVis()
                        )
                    );
                }

                case ExcavateAddSiGNLtoExcavatedCardBeforeShuffle -> {
                    final CommanderInstance using = info.as(CommanderInstance.class).orElseThrow();
                    // Doesn't do anything initially since it goes at the end of last resolution. Just goes to be set to a duration.
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.addSiGNLCountersAtEndResolution(using, info.strengthOr0())),
                            using.getCommanderOneVis(), using.getCommanderTwoVis()
                        )
                    );
                }

                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Choice -> {
                    List<Integer> choices = info.as(ChangeInfo.Nums.class).orElseThrow().nums();
                    target.getDeclaredChoices().addAll(choices);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.choice(choices),
                        target.getCommanderOneVis(), target.getCommanderTwoVis()));
                }

                case DeclareAttribute -> {
                    List<CardAttribute> attributes = info.allAs(CardAttribute.class);
                    target.getDeclaredAttributes().addAll(attributes);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                            EventInfo.declaredAttribute(attributes)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }
                case DeclareOwnPile, DeclareOpponentsPile, DeclareBothPiles -> {
                    List<Pile> piles = info.allAs(Pile.class);
                    target.getDeclaredPiles().addAll(piles);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.declaredPile(piles)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }
                case DeclareDirection -> {
                    List<Direction> direction = info.allAs(Direction.class);
                    target.getDeclaredDirections().addAll(direction);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.declaredDirection(direction)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }
                case DeclareLane, DeclareThisLane, DeclareFile, DeclareThisFile -> {
                    // The getInfoForTargets which makes the choice resolution for declarations uses OnTarget for the things that are declaring.
                    ChangeInfo.OnTarget toDeclare = info.as(ChangeInfo.OnTarget.class).orElseThrow();
                    // The loop is over every living object and the zones to declare are also living objects.
                    if (!toDeclare.target().targets().contains(target)) continue;

                    List<ZoneInstance> declaredZones = toDeclare.payload().allAs(ZoneInstance.class);
                    target.getDeclaredZones().addAll(declaredZones);

                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.declaredZones(declaredZones)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }
                case DeclareName, DeclareNonUniqueName -> {
                    List<String> names = info.allAs(String.class);
                    target.getDeclaredNames().addAll(names);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.declaredName(names)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }
                case DeclareNum -> {
                    List<Integer> nums = info.allAs(ChangeInfo.Strength.class).stream().map(ChangeInfo.Strength::strength).toList();
                    if (nums.isEmpty()) throw new IllegalArgumentException("DeclareNum called without any legal strengths.");
                    target.getDeclaredNums().addAll(nums);
                    eventList.add(GameEvent.of(state, effectChange, EventInfo.onTarget(target,
                                EventInfo.declaredNum(nums)),
                            target.getCommanderOneVis(), target.getCommanderTwoVis()
                        )
                    );
                }

                case IncreaseAttackDamage -> {
                    info.allAs(EffectChangeInstance.class)
                        .forEach(e -> {
                            int originalStrength = e.getStrengthInstance().baseValue;
                            e.setStrengthInstance(e.getStrengthInstance().returnPlus(info.strengthOr0()));
                            int afterStrength = e.getStrengthInstance().baseValue;

                            eventList.add(GameEvent.of(state, effectChange,
                                EventInfo.increaseDamage(originalStrength, afterStrength, EventInfo.effectReference(e)),
                                e.getUser().getCommanderOneVis(), e.getUser().getCommanderTwoVis()));
                        });
                }

                case EffectChangeType t when t.getDetail().has(ChangeDetail.ChangeInstead.class) -> {
                    Supplier<EffectChange> instead = t.getDetail().as(ChangeDetail.ChangeInstead.class).orElseThrow().instead();
                    info.allAs(EffectChangeInstance.class).forEach(toReplace -> {
                        // If the effect from has the thing we're replacing
                        if (toReplace.getEffectFrom().has(toReplace)) {
                            // Create replacement
                            EffectChangeInstance replacingChange = new EffectChangeInstance(instead.get(), // Uses instead as reference to copy from
                                info.as(LivingObject.class).orElseThrow(), // Owner, this targets the card which is being affected
                                effectChange.getEffectID(), state.nextEffectID, toReplace.getEffectFrom());
                            // Replace
                            toReplace.getEffectFrom().replaceEffectChange(toReplace, replacingChange);

                            eventList.add(GameEvent.of(state, effectChange,
                                EventInfo.replaceEffect(toReplace, replacingChange),
                                toReplace.getUser().getCommanderOneVis(), toReplace.getUser().getCommanderTwoVis()));
                        } else {
                            // The effect doesn't have the thing to replace.
                            eventList.add(GameEvent.failed(state, effectChange));
                        }
                    });
                }

                default -> throw new IllegalArgumentException("LivingObject EffectChangeType (" + currentType + ") is not implemented.");
            }
            // Occurs for each target.
            currentType.getDetail().as(ChangeDetail.ToDoAfter.class)
                .ifPresent(a -> effectRecursiveChange(a.type(), user, eventList, a.infoFunction().apply(target)));
            createDuration(effectChange, info, target);
        }
    }

    /**
     * Checks for continuous that would replace {@code negating} negating {@code target} with something else ("... instead"),
     * and resolves one of them instead (CR13.5.3a). If they're all used by the same commander, that commander chooses which.
     * Otherwise, the commander with the first opportunity to play this turn chooses.
     * The replacing change resolves like any other, so it can be replaced too.
     * @return true if the negation was replaced, so {@code target} isn't negated.
     */
    private boolean replaceNegation(ImmutableEffectChangeObject negating, LivingObject target, List<Chooseable.GameChoiceChange> simultaneous,
                                    List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        final List<ContinuousInstance> replacements = activeContinuous.stream()
            .filter(c -> c.effect().getTypeInstance().getDetail().has(ChangeDetail.ChangeInstead.class)
                // On the card being negated,
                && isContinuousTargetingObject(target, c)
                // that replaces this kind of negation (e.g. not by a continuous),
                && isChangeTypeAffectingEffect(c.effect().getTypeInstance(), negating)
                // and, for "if you would negate", negated by the continuous' user.
                && (c.effect().getTypeInstance() != EffectChangeType.YouWouldNegateTargetAddThisCardToHand
                    || c.effect().getUser().getUser() == negating.getUser().getUser()))
            .toList();
        if (replacements.isEmpty()) return false;

        // Who chooses the replacement
        final SideID firstUser = replacements.getFirst().effect().getUser().getUser();
        final SideID chooser = replacements.stream().allMatch(c -> c.effect().getUser().getUser() == firstUser)
            ? firstUser : state.firstOpportunity.getSide();
        final ContinuousInstance replacing = getPlayerChangeChoice(toController(chooser), List.of(replacements.stream()
                .map(c -> new Chooseable.GameChoiceChange(c.effect(), c.info())).toList()))
            .stream().findFirst()
            .flatMap(choice -> replacements.stream().filter(c -> c.effect() == choice.change()).findFirst())
            .orElse(replacements.getFirst()); // A failed choice still has to replace with one of them

        // Made from the continuous, so ReplacementUser targets the continuous' user (e.g. "destroy this card instead")
        final EffectChangeInstance continuousChange = state.getEffectChange(replacing.effect().getEffectID());
        final Supplier<EffectChange> instead = replacing.effect().getTypeInstance().getDetail()
            .as(ChangeDetail.ChangeInstead.class).orElseThrow().instead();
        final EffectChangeInstance replacement = new EffectChangeInstance(instead.get(), continuousChange.getUser(),
            continuousChange.getEffectID(), state.nextEffectID, continuousChange.getEffectFrom());
        eventList.add(GameEvent.of(state, negating,
            EventInfo.replaceEffect(negating instanceof EffectObject replaced ? replaced : continuousChange, replacement),
            target.getCommanderOneVis(), target.getCommanderTwoVis()));
        resolveChanges(List.of(replacement), livingObjects, eventList, null);
        return true;
    }

    /// Performs the consumer for {@code SideID.ONE} and {@code SideID.TWO} simultaneously.
    /// @apiNote The consumer must add information to something outside the consumer, as this function just performs the consumer.
    private void simultaneousSelection(Consumer<SideID> selection) {
        try (ExecutorService executor = Executors.newFixedThreadPool(2)) {
            Callable<Boolean> player1Selection = () -> {
                selection.accept(SideID.ONE);
                return true;
            };
            Callable<Boolean> player2Selection = () -> {
                selection.accept(SideID.TWO);
                return true;
            };
            Future<Boolean> player1Result = executor.submit(player1Selection);
            Future<Boolean> player2Result = executor.submit(player2Selection);
            player1Result.get();
            player2Result.get();

            executor.shutdown();
        } catch (ExecutionException | InterruptedException e) {
            throw new RuntimeException(e);
        }
    }

    /// Doesn't create any duration if the change's duration is instant.
    /// @apiNote There's only one target. Create a new duration for each target since duration
    ///          can end early depending on the state of the target.
    /// @param target May be null for effects which only change the state.
    private void createDuration(ImmutableEffectChangeObject effectChange, ChangeInfo info, LivingObject target) {
        // If the change has a duration
        if (effectChange.getDurationInstance() != null // And it's not Instant (Anything that is INSTANT has the ALWAYS_MET ConditionType)
            && effectChange.getDurationInstance().getTicksOnInstance().getFirst().getTypeInstance() != ConditionType.ALWAYS_MET) {
            ContinuousInstance fullDuration = new ContinuousInstance(effectChange,
                getContinuousInformation(effectChange, target,
                    info.as(ChangeInfo.Strength.class).map(ChangeInfo.Strength::strength).orElse(1),
                    info.as(ChangeInfo.EffectReference.class).map(ChangeInfo.EffectReference::reference).orElse(null), info));
            state.durationContinuous.add(fullDuration);
        }
        // Must do for each target since the continuous duration can be based on the target
    }

    private <T extends ImmutableEffectObject> EffectObject getMutableEffect(T object) {
        return object.getEffectFrom().getEveryEffectInThis().stream().filter(e -> object.getOriginalID() == e.getOriginalID()).findFirst().orElseThrow();
    }

    /**
     * <p>{@code drawNums.get(0)} Commander 1 draws this many cards</p>
     * <p>{@code drawNums.get(1)} Commander 2 draws this many cards</p>
     * <p>Because drawing additional cards than in deck results in damage, all draws must use this function. </p>
     */
    private void effectAbbreviationDraw(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                        List<Integer> drawNums, List<ContinuousInstance> activeContinuous) {
        effectAbbreviationDraw(eventList, effectChange, drawNums, false, activeContinuous);
    }

    /**
     * <p>{@code drawNums.get(0)} Commander 1 draws this many cards</p>
     * <p>{@code drawNums.get(1)} Commander 2 draws this many cards</p>
     * <p>Because drawing additional cards than in deck results in damage, all draws must use this function. </p>
     * @param switchDecks When {@code true}, the draws are given to the opposite commander.
     */
    private void effectAbbreviationDraw(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                        List<Integer> drawNums, boolean switchDecks, List<ContinuousInstance> activeContinuous) {
        for (int x = 0; x < drawNums.size(); x++) {
            int draws = drawNums.get(x);
            if (draws <= 0) continue;
            CommanderInstance commander = state.getCommander(x);
            List<CardInstance> cards = switchDecks ? state.getCommander(commander.getSide().opponentOf()).getCardsFromTopOfDeck(draws)
            : commander.getCardsFromTopOfDeck(draws);
            cards.forEach(c -> effectAbbreviationMove(eventList, effectChange, c, commander.getHand().position,
                commander.getHand().position, activeContinuous));

            // When the number of draws is greater than the number of cards to draw
            final int damageTotal = commander.getDrawDamageInstance() * (draws - cards.size());
            if (damageTotal > 0) {
                final int originalHealth = commander.getHealthInstance();
                final int newHealth = commander.getHealthInstance() - damageTotal;
                commander.setHealthInstance(newHealth);
                eventList.add(GameEvent.of(state, effectChange,
                    EventInfo.onTarget(commander,
                        EventInfo.damage(damageTotal, originalHealth, newHealth, 0)
                    ),
                    commander.getCommanderOneVis(), commander.getCommanderTwoVis()));
            }
        }
    }

    /// Abbreviation for a move whose undisplacement position is the same as where it moves to, which is every move but a displacement.
    private boolean effectAbbreviationMove(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                           CardInstance toMove, Position newPosition, List<ContinuousInstance> activeContinuous) {
        return effectAbbreviationMove(eventList, effectChange, toMove, newPosition, newPosition, activeContinuous, true);
    }

    /// Abbreviation that adds the move event.
    private boolean effectAbbreviationMove(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                           CardInstance toMove, Position newPosition, Position undisplacementPosition,
                                           List<ContinuousInstance> activeContinuous) {
        return effectAbbreviationMove(eventList, effectChange, toMove, newPosition, undisplacementPosition, activeContinuous, true);
    }

    /**
     * Moves a card to {@code newPosition}. Every change that moves a card goes through here, so continuous apply to every move.
     * <p>When a card is sent to a destroyed pile, it loses all of its counters, and resets to its original attribute and name.
     * @param undisplacementPosition Should be the same as newPosition, unless it's a displacement.
     * <p>Fails if another change resolving simultaneously already moved the card, or another card onto the field zone.
     * @param addEvent {@code false} when the change adds its own event for the move instead.
     * @return Whether the card moved.
     */
    private boolean effectAbbreviationMove(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                        CardInstance toMove, Position newPosition, Position undisplacementPosition,
                                        List<ContinuousInstance> activeContinuous, boolean addEvent) {
        return effectAbbreviationMove(eventList, effectChange, toMove, newPosition, undisplacementPosition, activeContinuous, addEvent, true);
    }

    /// @param checkSimultaneous {@code false} for field movement, which resolves every movement a card gets.
    /// @return Whether the move was successful.
    private boolean effectAbbreviationMove(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange,
                                        CardInstance toMove, Position newPosition, Position undisplacementPosition,
                                        List<ContinuousInstance> activeContinuous, boolean addEvent, boolean checkSimultaneous) {
        if (checkSimultaneous) {
            if (isMoveTakenBySimultaneous(eventList, effectChange, toMove, newPosition)) return false;
            if (simultaneousMoves != null) {
                final ImmutableEffectChangeObject owner = simultaneousMoves.owner(effectChange);
                simultaneousMoves.movedBy.put(toMove.getInstanceID(), owner);
                if (newPosition.getBoardLocation().isField()) simultaneousMoves.zonesMovedOnto.add(Map.entry(newPosition, owner));
            }
        }

        final Position oldPosition = toMove.getInstancePosition();
        // A token that would change board location is removed from the game instead, unless it's entering the game.
        if (toMove.isTokenInstance() && oldPosition.getBoardLocation() != BoardLocation.REMOVED_FROM_GAME
            && oldPosition.getBoardLocation() != newPosition.getBoardLocation()) {
            systemRecursiveChange(EffectChangeType.removeFromGame, ChangeInfo.Target(toMove), eventList);
            return false;
        }
        if (newPosition.getBoardLocation().isDestroyedPile()) {
            toMove.getCounters().clear();
            toMove.setAttributeInstance(toMove.original().attribute);
            toMove.setNameInstance(toMove.original().name);
            // The destroyed state is only for a card on the field.
            toMove.setDestroyedState(false);
        }

        // Also updates which cards each zone has.
        state.moveCard(toMove, newPosition, undisplacementPosition);
        int newPriority = toMove.getPriority();
        // If newly moving to the field
        if (newPosition.getBoardLocation().isField() && !oldPosition.getBoardLocation().isField()) {
            newPriority = state.nextPriority.getAndIncrement();
            toMove.setPriority(newPriority);
            updateLivingObjects(); // It's in a new place in the order, and a token wasn't in it at all.
        } else if (oldPosition.getBoardLocation() == BoardLocation.REMOVED_FROM_GAME) updateLivingObjects();
        if (addEvent) eventList.add(GameEvent.of(state,
            effectChange,
            EventInfo.moveCard(toMove, oldPosition, newPosition, undisplacementPosition, newPriority),
            toMove.getCommanderOneVis(), toMove.getCommanderTwoVis()
        ));
        return true;
    }

    /**
     * Moves a card on the field by its change's direction and strength. Every field movement in {@code simultaneous}
     * is worked out together, one zone at a time (CR16.2 - CR16.4), the first time any of them resolves.
     * A card moved by more than one change gets every movement, one after another in {@link #simultaneousOrder()},
     * so each change moves it from where the last one left it. A movement its position doesn't allow fails.
     * A card's rider on the same zone moves with it, unless a change moves the rider itself, in which case only the rider moves.
     */
    private void effectAbbreviationMove(List<GameEvent> eventList, Chooseable.GameChoiceChange change, CardInstance toMove,
                                        List<Chooseable.GameChoiceChange> simultaneous, List<ContinuousInstance> activeContinuous) {
        final ImmutableEffectChangeObject effectChange = change.change();
        final Map<Integer, FieldDestination> byCard = simultaneousMovement
            .computeIfAbsent(simultaneous, s -> getSimultaneousFieldMovement(s, activeContinuous))
            .getOrDefault(change, Map.of());
        final FieldDestination destination = byCard.get(toMove.getInstanceID());
        if (destination != null && destination.followsMount()) return; // Moves when its mount does.
        if (destination == null || destination.position().equalsWithoutRideState(toMove.getInstancePosition())) {
            // The movement was negated.
            eventList.add(GameEvent.of(state,
                effectChange,
                EventInfo.failedMove(toMove, toMove.getInstancePosition()),
                toMove.getCommanderOneVis(), toMove.getCommanderTwoVis()));
            return;
        }
        // Each card keeps its ride state. The resolve after change handles riders and mounts that end up apart or together.
        final CardInstance rider = toMove.getThisCardsRider();
        final FieldDestination riderDestination = rider == null ? null : byCard.get(rider.getInstanceID());
        moveOnField(eventList, effectChange, toMove, destination.position(), activeContinuous);
        // After so the log makes sense.
        if (riderDestination != null && riderDestination.followsMount())
            moveOnField(eventList, effectChange, rider, riderDestination.position(), activeContinuous);
    }

    /// Moves a card on the field to the zone at {@code zonePosition}, keeping its ride state.
    private void moveOnField(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange, CardInstance toMove,
                             Position zonePosition, List<ContinuousInstance> activeContinuous) {
        final Position newPosition = Position.field(zonePosition.getLane(), zonePosition.getFile(), toMove.getInstancePosition().getRideState());
        // A displaced card's undisplacement position stays where it is.
        final Position undisplacementPosition = toMove.getUndisplacementPosition().getBoardLocation().isField()
            ? newPosition : toMove.getUndisplacementPosition();
        effectAbbreviationMove(eventList, effectChange, toMove, newPosition, undisplacementPosition, activeContinuous, true, false);
    }

    /// Where a change's field movement leaves a card.
    /// @param followsMount {@code true} for a rider that moves because its mount does, rather than by its own movement.
    record FieldDestination(Position position, boolean followsMount) {}

    /// The field movement of the group of simultaneous changes resolving, worked out when the first of them resolves.
    /// Keyed by the group's list itself, and removed once the group has resolved.
    private final Map<List<Chooseable.GameChoiceChange>, Map<Chooseable.GameChoiceChange, Map<Integer, FieldDestination>>>
        simultaneousMovement = new IdentityHashMap<>();

    /**
     * Works out where each field movement in {@code simultaneous} leaves the cards it moves.
     * <p>A card moved by more than one change gets all of them, one after another in the order of {@code simultaneous},
     * which is {@link #simultaneousOrder()}: it moves by the first change, then by the next from where it is, and so on.
     * Movement is resolved one zone at a time for every moving card together (CR16.3.1). In each step, a card's movement is negated if:
     * <p>a) the zone is off the field, the card's type can't move onto it, or a continuous prevents it (CR16.1.2, CR16.2.2);
     * <p>b) another card is also moving onto it (CR16.4.2);
     * <p>c) it's occupied by a card that isn't leaving it in this step (CR16.2.1, CR16.4.1),
     *    unless the moving card can ride the one card staying there (CR16.1.3).
     * <p>A negated step still uses up a zone of the movement.
     * @return For each change, each card it moves by instanceID, with where that change's movement leaves it.
     */
    Map<Chooseable.GameChoiceChange, Map<Integer, FieldDestination>> getSimultaneousFieldMovement(
        List<Chooseable.GameChoiceChange> simultaneous, List<ContinuousInstance> activeContinuous) {
        /// One change's movement of a card.
        final class Segment {
            final Chooseable.GameChoiceChange change;
            final Direction direction;
            int remaining;
            /// Where the card is once this movement is done.
            Position end;

            Segment(Chooseable.GameChoiceChange change, Direction direction, int strength) {
                this.change = change;
                this.direction = direction;
                this.remaining = strength;
            }
        }
        final class Mover {
            final CardInstance card;
            /// Every movement the card gets, in order.
            final List<Segment> segments = new ArrayList<>();
            int index = 0;
            Position position;
            ZoneInstance attempt;

            Mover(CardInstance card) {
                this.card = card;
                this.position = card.getInstancePosition();
            }

            /// @return The movement the card is on, finishing those with no zones left. {@code null} once all are done.
            Segment current() {
                while (index < segments.size() && segments.get(index).remaining <= 0) {
                    segments.get(index).end = position;
                    index++;
                }
                return index < segments.size() ? segments.get(index) : null;
            }
        }

        final Map<Integer, Mover> byCard = new LinkedHashMap<>();
        for (Chooseable.GameChoiceChange change : simultaneous) {
            final EffectChangeType type = change.change().getTypeInstance();
            if (type.getSimultType() != SimultType.Move) continue;
            final Optional<ChangeInfo.StrengthInDirection> inDirection = change.info().as(ChangeInfo.StrengthInDirection.class);
            final Direction direction = inDirection
                .map(ChangeInfo.StrengthInDirection::direction)
                .orElseGet(() -> switch (type) {
                    case MoveAllForwards -> Direction.FORWARD;
                    case MoveAllDeclaredDirection -> change.change().getUser().getDeclaredDirections().getFirst();
                    default -> throw new IllegalArgumentException("Movement change (" + type + ") has no direction.");
                });
            // A movement in a chosen direction has its strength with the direction. Moving all has a plain strength.
            final int strength = inDirection.map(ChangeInfo::strengthOr0).orElse(change.info().strengthOr0());
            for (CardInstance card : change.info().allAs(CardInstance.class)) {
                if (!card.getInstancePosition().getBoardLocation().isField()) continue;
                byCard.computeIfAbsent(card.getInstanceID(), id -> new Mover(card))
                    .segments.add(new Segment(change, direction, strength));
            }
        }
        final List<Mover> movers = new ArrayList<>(byCard.values());
        // A rider on the same zone as its moving mount moves with the mount, unless a change moves the rider itself,
        // in which case only the rider moves.
        final Function<Mover, Optional<CardInstance>> riderOf = m -> Optional.ofNullable(m.card.getThisCardsRider())
            .filter(r -> !byCard.containsKey(r.getInstanceID()))
            .filter(r -> r.getInstancePosition().equalsWithoutRideState(m.card.getInstancePosition()));

        // Where every occupying card on the field is as movement resolves.
        final Map<Integer, Position> positions = new HashMap<>();
        state.field.getCards().stream().filter(CardInstance::fieldOccupation)
            .forEach(c -> positions.put(c.getInstanceID(), c.getInstancePosition()));

        while (true) {
            final List<Mover> stepping = movers.stream().filter(m -> m.current() != null).toList();
            if (stepping.isEmpty()) break;
            // a) The zone one step in the direction of the card's current movement
            for (Mover m : stepping) {
                final Segment segment = m.current();
                assert segment != null;
                segment.remaining--;
                final ZoneInstance next = state.field.stepZone(m.card.getUser(), m.position, segment.direction, 1);
                m.attempt = canMoveOnto(m.card, next, activeContinuous) ? next : null;
            }
            // b) Two cards moving onto the same zone
            final Map<ZoneInstance, Long> attempts = stepping.stream().filter(m -> m.attempt != null)
                .collect(Collectors.groupingBy(m -> m.attempt, Collectors.counting()));
            stepping.forEach(m -> { if (m.attempt != null && attempts.get(m.attempt) > 1) m.attempt = null; });
            // c) Occupied zones. Repeated, since a negated movement may block another.
            boolean changed = true;
            while (changed) {
                changed = false;
                final Set<Integer> leaving = new HashSet<>();
                for (Mover m : stepping) {
                    if (m.attempt == null) continue;
                    leaving.add(m.card.getInstanceID());
                    riderOf.apply(m).ifPresent(r -> leaving.add(r.getInstanceID()));
                }
                for (Mover m : stepping) {
                    if (m.attempt == null) continue;
                    final Position zonePosition = m.attempt.getInstancePosition();
                    final List<CardInstance> staying = state.field.getCards().stream()
                        .filter(c -> positions.containsKey(c.getInstanceID()) && !leaving.contains(c.getInstanceID()))
                        .filter(c -> positions.get(c.getInstanceID()).equalsWithoutRideState(zonePosition))
                        .toList();
                    final boolean canRide = staying.size() == 1
                        && !getAvailableRideableContinuous(m.card, staying.getFirst(), activeContinuous, List.of()).isEmpty();
                    if (!staying.isEmpty() && !canRide) {
                        m.attempt = null;
                        changed = true;
                    }
                }
            }
            // Movements that weren't negated happen.
            for (Mover m : stepping) {
                if (m.attempt == null) continue;
                m.position = m.attempt.getInstancePosition();
                positions.put(m.card.getInstanceID(), m.position);
                riderOf.apply(m).ifPresent(r -> positions.put(r.getInstanceID(), m.position));
            }
        }

        final Map<Chooseable.GameChoiceChange, Map<Integer, FieldDestination>> destinations = new IdentityHashMap<>();
        for (Mover m : movers) {
            final Optional<CardInstance> rider = riderOf.apply(m);
            for (Segment segment : m.segments) {
                final Map<Integer, FieldDestination> byChange = destinations.computeIfAbsent(segment.change, c -> new HashMap<>());
                byChange.put(m.card.getInstanceID(), new FieldDestination(segment.end, false));
                rider.ifPresent(r -> byChange.put(r.getInstanceID(), new FieldDestination(segment.end, true)));
            }
        }
        return destinations;
    }

    /// Sets the ride state of a card on the field, without moving it.
    /// Does nothing for a card that isn't on the field (e.g. a rider that was returned to the hand, which then dismounts).
    private static void setRideState(CardInstance card, CardRideState rideState) {
        final Position position = card.getInstancePosition();
        if (!position.getBoardLocation().isField()) return;
        card.setPosition(Position.field(position.getLane(), position.getFile(), rideState));
    }

    /* Swap and Warp */
    /// @return the card that {@code rider} rides, even if it has already moved to another zone. {@code null} if it isn't riding.
    private CardInstance getMount(CardInstance rider) {
        if (rider.getInstancePosition().getRideState() != CardRideState.RIDER) return null;
        return state.field.getCards().stream().filter(c -> c.getThisCardsRider() == rider).findFirst().orElse(null);
    }

    /// @return the rider that moves with {@code mount}. {@code null} if it has none, or if another change
    /// that hasn't resolved yet moves the rider itself.
    private CardInstance getRiderMovedWith(CardInstance mount, Chooseable.GameChoiceChange change, List<Chooseable.GameChoiceChange> simultaneous) {
        final CardInstance rider = mount.getThisCardsRider();
        if (rider == null || simultaneous.stream().anyMatch(s -> s != change
            && !simultaneousMoves.resolved.contains(s) && s.info().hasTarget(CardInstance.class, rider))) return null;
        return rider;
    }

    /// @return where {@code card} moves to when it swaps with {@code with}. It keeps its own rider, and if {@code with} is a rider,
    /// then it takes its place, which is wherever the mount is now.
    private Position getSwapPosition(CardInstance card, CardInstance with) {
        final CardInstance mount = getMount(with);
        final Position to = (mount == null ? with : mount).getInstancePosition();
        final CardRideState rideState = card.getInstancePosition().getRideState() == CardRideState.RODE ? CardRideState.RODE
            : mount != null ? CardRideState.RIDER
            : CardRideState.NORMAL;
        return Position.field(to.getLane(), to.getFile(), rideState);
    }

    /// Abbreviation that checks both cards with their riders.
    private boolean canSwap(LivingObject one, LivingObject two, List<ContinuousInstance> activeContinuous) {
        return one instanceof CardInstance a && two instanceof CardInstance b
            && canSwap(a, a.getThisCardsRider(), b, b.getThisCardsRider(), activeContinuous);
    }

    /// @return true if both cards, and the riders that move with them, can move to each other's position.
    /// Immobile cards can still swap. Cards that aren't rideable can't swap with a card that has a rider.
    private boolean canSwap(CardInstance one, CardInstance oneRider, CardInstance two, CardInstance twoRider, List<ContinuousInstance> activeContinuous) {
        if (!one.getInstancePosition().getBoardLocation().isField() || !two.getInstancePosition().getBoardLocation().isField()) return false;
        return !getSwapPosition(one, two).equalsWithoutRideState(getSwapPosition(two, one)) // On the same zone
            && canTakePlaceOf(one, oneRider, two, activeContinuous)
            && canTakePlaceOf(two, twoRider, one, activeContinuous);
    }

    /// @return true if {@code card} and {@code rider}can move onto the zone of {@code with}.
    private boolean canTakePlaceOf(CardInstance card, CardInstance rider, CardInstance with, List<ContinuousInstance> activeContinuous) {
        final ZoneInstance zone = state.field.getZoneAt(getSwapPosition(card, with));
        if (!canMoveOnto(card, zone, activeContinuous) || (rider != null && !canMoveOnto(rider, zone, activeContinuous))) return false;
        if (with.getThisCardsRider() != null && getRideableChanges(card).isEmpty()) return false;
        // To swap with a rider, it has to be able to ride the mount instead, paying its cost.
        final CardInstance mount = getMount(with);
        return mount == null || canRide(card, mount, activeContinuous);
    }

    /// @return true if {@code card} could ride {@code mount} and pay its cost, if {@code mount} didn't have a rider.
    /// A card that has a rider can't ride (CR13.11.8).
    private boolean canRide(CardInstance card, CardInstance mount, List<ContinuousInstance> activeContinuous) {
        return card != mount && card.getThisCardsRider() == null
            && !getPayableRideableContinuous(card, mount, activeContinuous, state.justHappened).isEmpty();
    }

    /// @return true if {@code card} and the {@code rider} that moves with it can warp onto {@code zone}: one that isn't occupied,
    /// or one whose only card is rideable without a rider, which {@code card} then rides by paying its cost.
    private boolean canWarpOnto(CardInstance card, CardInstance rider, ZoneInstance zone, List<ContinuousInstance> activeContinuous) {
        if (!canMoveOnto(card, zone, activeContinuous) || (rider != null && !canMoveOnto(rider, zone, activeContinuous))) return false;
        final List<CardInstance> occupying = zone.getCards().stream().filter(CardInstance::fieldOccupation).toList();
        return occupying.isEmpty() || (occupying.size() == 1
            && occupying.getFirst().getThisCardsRider() == null
            && canRide(card, occupying.getFirst(), activeContinuous));
    }

    /// @return the rideable changes a card has, even if nothing can pay for them right now.
    /// Unlike {@link #getRideableContinuous}, which only has what can be paid for.
    private static List<EffectChangeInstance> getRideableChanges(CardInstance card) {
        if (card.isNegated()) return List.of();
        return card.getInstancedEffects().stream().filter(e -> !e.isNegated())
            .flatMap(e -> e.getInstanceEffectChanges().stream())
            .filter(c -> c.getTypeInstance() == EffectChangeType.Rideable).toList();
    }

    /// @return true if a simultaneous change from another effect already moved {@code card}.
    private boolean isMovedBySimultaneous(ImmutableEffectChangeObject effectChange, CardInstance card) {
        final ImmutableEffectChangeObject movedBy = simultaneousMoves.movedBy.get(card.getInstanceID());
        return movedBy != null && movedBy != simultaneousMoves.owner(effectChange);
    }

    /// @return true if the same change already resolved with a choice that can't be selected with this one.
    /// It's only possible when there weren't enough different choices left.
    private boolean isSelectedAgain(Chooseable.GameChoiceChange change) {
        return simultaneousMoves.resolved.stream().anyMatch(r -> r.change() == change.change() && Chooseable.isSame(r, change));
    }

    /// The change is then sent back to resolveChanges as not resolved.
    private void addNotResolved(ImmutableEffectChangeObject effectChange) {
        simultaneousMoves.blocked.add(effectChange);
        simultaneousMoves.blocked.add(simultaneousMoves.owner(effectChange));
    }

    /// Moves a card and the rider that goes with it (if not null), without adding an event.
    private void moveTogether(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange, CardInstance toMove, CardInstance rider,
                              Position position, List<ContinuousInstance> activeContinuous) {
        final ImmutableEffectChangeObject owner = simultaneousMoves.owner(effectChange);
        simultaneousMoves.zonesMovedOnto.add(Map.entry(position, owner));
        for (CardInstance card : rider == null ? List.of(toMove) : List.of(toMove, rider)) {
            simultaneousMoves.movedBy.put(card.getInstanceID(), owner);
            final Position newPosition = card == toMove ? position : Position.field(position.getLane(), position.getFile(), CardRideState.RIDER);
            // A displaced card's undisplacement position stays where it is.
            final Position undisplacementPosition = card.getUndisplacementPosition().getBoardLocation().isField()
                ? newPosition : card.getUndisplacementPosition();
            effectAbbreviationMove(eventList, effectChange, card, newPosition, undisplacementPosition, activeContinuous, false, false);
        }
    }

    /// If {@code rider} was left behind by its mount for a change that then failed, it goes with its mount after all.
    private void rejoinMount(List<GameEvent> eventList, ImmutableEffectChangeObject effectChange, CardInstance rider, List<ContinuousInstance> activeContinuous) {
        final CardInstance mount = getMount(rider);
        if (mount != null && !mount.getInstancePosition().equalsWithoutRideState(rider.getInstancePosition()))
            moveOnField(eventList, effectChange, rider, mount.getInstancePosition(), activeContinuous);
    }

    /// @return true if {@code toMove} may move onto {@code zone}, not counting the cards on it (CR16.1.2).
    private boolean canMoveOnto(CardInstance toMove, ZoneInstance zone, List<ContinuousInstance> activeContinuous) {
        return toMove != null && zone != null
            && zone.getType().isField()
            && ZoneType.cardTypeForMovement(toMove.getCardTypeInstance(), zone)
            && !isContinuousOn(zone, EffectChangeType.CannotMoveOntoZone, activeContinuous);
    }

    /**
     * Given a list of every simultaneous event, adds those events to the room's log and the state's justHappened.
     * @param activeContinuous used to update views
     */
    private void resolveLogAdding(List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        if (eventList.isEmpty()) return;
        room.getLog().addEvent(eventList);
        state.justHappened.add(eventList);
        if (!room.usesViews()) return;
        room.getController1().updateView(new FullGameStateView(state, SideID.ONE, activeContinuous, this));
        room.getController2().updateView(new FullGameStateView(state, SideID.TWO, activeContinuous, this));
        room.updateSpectatorView(new FullGameStateView(state, SideID.NEUTRAL, activeContinuous, this));
    }

    /**
     * <p>Resolves effects on the gamestate that occur after each effectChange via systemChange and adds those events to the eventList.
     * <p>{@code a)} Ticking / ending duration which have their condition met, and removing incompatible duration on the same object (keeping recent);
     * <p>{@code b)} Updating the user, controller, and owner; the negation; the name; the effects ; the [instanced attributes];
     * <p>{@code c)} Displacing cards who have more Ethereal Counters than health and destroying cards on the field whose health is <= 0;
     * <p>{@code d)} Moving the position fieldState of rode cards who no longer have a rider to ZONE rather than RODE;
     * <p>{@code e)} Setting CommanderVis per livingObject;
     * All of these happen "simultaneously", but continuous are updated in between.
     */
    void resolveAfterChange(List<GameEvent> eventList) {
        // c, ethereal displacement
        resolveAfterChangeHealth(eventList);

        // d, ride state
        resolveAfterChangeRideState(eventList);

        // Continuous are worked out from the base state each time, so resolving them again only gives something new
        // once a duration has ended or ticked. Each duration ticks at most once for the events in eventList.
        final Set<ContinuousInstance> ticked = new HashSet<>();
        boolean durationsChanged;
        int loops = 0;
        do {
            // b, instanced attributes (including visibility)
            resolveContinuous(eventList);
            // a, duration
            durationsChanged = resolveAfterChangeDuration(eventList, ticked);
            loops++;
            if (durationsChanged && loops == MAX_CONTINUOUS_RESOLUTION_DEPTH) {
                systemRecursiveChange(EffectChangeType.maxResolutionReached, ChangeInfo.Strength(MAX_CONTINUOUS_RESOLUTION_DEPTH), eventList);
                throw new RuntimeException("MAX_CONTINUOUS_RESOLUTION_DEPTH reached.");
            }
        } while (durationsChanged);

        // Check state for being illegal. This throws if so.
        state.checkLegalGamestate();
    }

    /// True while continuous are resolving, so the system changes they make don't resolve continuous again.
    private boolean resolvingContinuous = false;

    /// Whether the current strategic window is between the changes of a cost.
    private boolean payingCost = false;

    /// Whether any change has resolved since every continuous was last applied. Starts as true, since nothing has its base state yet.
    private boolean changedSinceContinuous = true;

    /// @return whether the change only sets the timing point between Effects, which no instanced state depends on.
    private static boolean isOnlySubTiming(EffectChangeType type) {
        return switch (type) {
            case setSubTimingStrategic, setSubTimingUnshroud, setSubTimingLastResolution, resetSubTimingPoint -> true;
            default -> false;
        };
    }

    /**
     * Resets every object to its base state, then applies every active continuous to it (base state -> continuous).
     * Done after each change, and between each SimultType of a change, since each SimultType resolves simultaneously.
     */
    private void resolveContinuous(List<GameEvent> eventList) {
        if (resolvingContinuous) return;
        resolvingContinuous = true;
        try {
            resolveInstancedAttributes(eventList);
            changedSinceContinuous = false;
        } finally {
            resolvingContinuous = false;
        }
    }

    /**
     * Should only be called by resolveContinuous.
     * <p>Each pass resets every object to its base state, then applies every active continuous to it. Applying them can make
     * other continuous active or inactive (e.g. by negating them), so passes repeat until the active continuous are the
     * same as the ones the last pass applied, at which point another pass would give the same state.
     */
    private void resolveInstancedAttributes(List<GameEvent> eventList) {
        Set<ContinuousInstance> applied = null;
        for (int pass = 1; ; pass++) {
            final List<ContinuousInstance> c = getActiveContinuous(List.of(eventList));
            if (new HashSet<>(c).equals(applied)) break;
            if (pass > MAX_CONTINUOUS_RESOLUTION_DEPTH) {
                systemRecursiveChange(EffectChangeType.maxResolutionReached, ChangeInfo.Strength(MAX_CONTINUOUS_RESOLUTION_DEPTH), eventList);
                break;
            }
            resolveBaseGameState();
            // Cards always have a higher priority than zones, which have a higher priority than commanders.
            // Since cards need to be resolved first, this loop is fine.
            for (LivingObject l : livingObjects) {
                // Reset to original state
                resolveBaseLivingState(l, eventList, c);
            }
            for (LivingObject l : livingObjects) {
                // Then to instanced state
                resolveLivingObject(l, eventList, c);
            }
            applied = new HashSet<>(c);
        }
        for (CardInstance l : state.getCards()) {
            // Nothing depends on visibility.
            resolveVisibility(l);
        }
        resolveStateContinuous(eventList, getActiveContinuous(state.justHappened));
    }

    /// Resolves a LivingObject's instanced state.
    private void resolveLivingObject(LivingObject l, List<GameEvent> eventList, List<ContinuousInstance> continuous) {
        resolveNegation(l, eventList, continuous);
        if (l instanceof CardInstance c) resolveCardControlUseOwner(c, eventList, continuous); // Changing control and use
        resolveName(l, eventList, continuous);
        if (resolveLivingContinuous(l, eventList, continuous)) { // Every other continuous and duration on it
            // If the continuous changed things, then redo these checks.
            resolveNegation(l, eventList, continuous);
            if (l instanceof CardInstance c) resolveCardControlUseOwner(c, eventList, continuous);
            resolveName(l, eventList, continuous);
        }
    }

    private void resolveAfterChangeRideState(List<GameEvent> eventList) {
        final List<ContinuousInstance> c = getActiveContinuous(List.of(eventList));
        final Consumer<CardInstance> rideDestroy = card ->
            systemRecursiveChange(EffectChangeType.rideDestruction, ChangeInfo.Target(card), eventList);

        for (ZoneInstance zone : state.getZones()) {
            List<CardInstance> invalidCards = getInvalidZoneCards(zone, c);

            // All cards in invalidCards are illegal. This makes resolution much easier.
            while (!invalidCards.isEmpty()) {
                // What just moved here is what rides, or is destroyed if it can't.
                final CardInstance card = invalidCards.stream()
                    .filter(i -> hasMovedOnto(i, zone, eventList)).min(Comparator.comparing(i -> !getRideableChanges(i).isEmpty()))
                    .orElse(invalidCards.getFirst());
                final List<CardInstance> occupying = zone.getCards().stream().filter(CardInstance::fieldOccupation).toList();
                switch (card.getInstancePosition().getRideState()) {
                    case NORMAL -> {
                        // Prefers riding another card, and otherwise another card that also doesn't belong may ride it.
                        final Optional<Map.Entry<CardInstance, CardInstance>> riderAndRode = Stream.concat(
                            occupying.stream().map(o -> Map.entry(card, o)),
                            invalidCards.stream().filter(o -> o.getInstancePosition().getRideState() == CardRideState.NORMAL).map(o -> Map.entry(o, card))
                        ).filter(e -> e.getKey() != e.getValue()
                            && e.getKey().getThisCardsRider() == null // A card with a rider can't ride (CR13.11.8)
                            && !getAvailableRideableContinuous(e.getKey(), e.getValue(), c, List.of(eventList)).isEmpty()).findFirst();
                        if (riderAndRode.isPresent()) systemRecursiveChange(EffectChangeType.forcedRide, ChangeInfo.DualTarget(
                            riderAndRode.get().getKey(), // Card becoming a rider
                            riderAndRode.get().getValue() // The card forced to ride
                        ), eventList);

                        else rideDestroy.accept(card);
                    }
                    case RIDER -> {
                        // If its mount isn't here anymore, it's no longer a rider. It may then ride another card here (CR13.11.4).
                        if (occupying.stream().noneMatch(o -> o.getThisCardsRider() == card))
                            systemRecursiveChange(EffectChangeType.dismount, ChangeInfo.Target(card), eventList);

                        else rideDestroy.accept(card);
                    }
                    case RODE -> {
                        if (card.getThisCardsRider() == null // Its rider may have already been removed (e.g. it left the field)
                            || !occupying.contains(card.getThisCardsRider())) systemRecursiveChange(EffectChangeType.dismount,
                            card.getThisCardsRider() == null
                                ? ChangeInfo.Target(card)
                                : ChangeInfo.DualTarget(
                                    card.getThisCardsRider(), // Card to dismount and stop being a rider
                                    card // The rode card which has the rider, to remove the rider from its list.
                                ), eventList);

                        else rideDestroy.accept(card);
                    }
                }
                invalidCards = getInvalidZoneCards(zone, c);
            }
        }
    }

    /// @return whether {@code eventList} has {@code card} moving onto {@code zone} by any change.
    private static boolean hasMovedOnto(CardInstance card, ZoneInstance zone, List<GameEvent> eventList) {
        final Position position = zone.getInstancePosition();
        return eventList.stream().map(GameEvent::info).anyMatch(info ->
            info.allAs(EventInfo.MoveCard.class).stream().anyMatch(m -> m.moved() == card && m.newPosition().equalsWithoutRideState(position))
            || info.allAs(EventInfo.Warp.class).stream().anyMatch(w -> w.warped() == card && w.to().equalsWithoutRideState(position))
            || info.allAs(EventInfo.Swap.class).stream().anyMatch(w -> (w.oneMoved() == card && w.oneMovedTo().equalsWithoutRideState(position))
                || (w.twoMoved() == card && w.twoMovedTo().equalsWithoutRideState(position))));
    }

    private void resolveAfterChangeHealth(List<GameEvent> eventList) {
        for (LivingObject l : livingObjects) {
            {
                final int counters = Math.toIntExact(l.getCounters().stream().filter(e -> e == CounterType.Ethereal).count());
                if (counters > l.getHealthInstance()) {
                    if (l instanceof CommanderInstance) {
                        systemRecursiveChange(EffectChangeType.etherealHalve, ChangeInfo.Target(l), eventList);
                    } else {
                        systemRecursiveChange(EffectChangeType.etherealDisplace, ChangeInfo.Target(l), eventList);
                    }
                    // Zones can't gain counters.
                }
            }
            // Destroy if less then 0 health
            if (!(l instanceof ZoneInstance) // Only cards and commanders can be destroyed.
                && l.getHealthInstance() <= 0) {
                systemRecursiveChange(EffectChangeType.Destroy, ChangeInfo.Target(l), eventList);
            }
        }
    }

    /// Returns true if a duration was ticked or removed.
    /// @param ticked The durations that already ticked for the events in eventList, so they don't tick for them again.
    /// @return Whether any duration ended or ticked.
    private boolean resolveAfterChangeDuration(List<GameEvent> eventList, Set<ContinuousInstance> ticked) {
        // For every active duration
        List<ContinuousInstance> c = getActiveContinuous(List.of(eventList));
        List<ContinuousInstance> toRemove = new ArrayList<>();
        List<ContinuousInstance> toTick = new ArrayList<>();
        List<LivingObject> testing = livingObjects;
        for (ContinuousInstance duration : state.durationContinuous) {
            if (!isEffectLegal(duration.effect().getDurationInstance(), c, testing)) {
                // If the duration isn't legal, then remove the duration from the state's list
                toRemove.add(duration);
            } else if (!ticked.contains(duration) && isDurationTick(duration, eventList, c)) {
                // Otherwise, if the duration needs to tick, tick it. Tick removes duration that go to 0.
                toTick.add(duration);
            }
        }
        boolean anyChange = !toRemove.isEmpty() || !toTick.isEmpty();
        ticked.addAll(toTick);
        for (ContinuousInstance remove : toRemove) {
            systemRecursiveChange(EffectChangeType.removeDuration,
                ChangeInfo.ContinuousReference(remove), // References change to remove from state
                eventList);
        }
        for (ContinuousInstance remove : toTick) {
            systemRecursiveChange(EffectChangeType.tickDuration,
                ChangeInfo.ContinuousReference(remove), // References change to remove from state
                eventList);
        }
        return anyChange;
    }

    /// Changes a LivingObject and it's effects based on activeContinuous.
    /// Continuous are ALWAYS applied. Their check for whether they *can* apply is done is change resolution, by the type.
    private boolean resolveLivingContinuous(LivingObject check, List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        boolean changed = false;
        // Continuous that have LivingObject affecting Type.
        for (ContinuousInstance change : getContinuousThatApplyOnObject(check, activeContinuous)) {
            // Check to make sure that none of check's changes were added by them
            int id = change.effect().getEffectID();
            if (check.getInstancedEffects().stream().noneMatch(e -> e.getAddedBy() == id)) {
                // And if so, resolve the change on the object.
                // This will also resolve other, non EffectAdding continuous,
                systemRecursiveChange(change.effect().getTypeInstance(), change.info(), eventList);
                changed = true;
            }
        }

        // Continuous that have change affecting type.
        for (EffectInstance e : check.getInstancedEffects()) {
            for (EffectObject object : e.getEveryEffectInThis()) { // Includes itself.
                if (resolveEffectContinuous(object, eventList, getContinuousThatApplyOnEffect(object, activeContinuous))) changed = true;
            }
        }
        return changed;
    }

    /// Adds / removes effects using activeContinuous from any EffectObject. Should only be called by resolveLivingContinuous.
    /// @param affecting Every continuous which is usable on the change. If it is usable on the change, then it has an change.
    /// @return whether the object was changed.
    private boolean resolveEffectContinuous(EffectObject c, List<GameEvent> eventList, List<ContinuousInstance> affecting) {
        boolean changed = false;
        // Frozen rule. Negated if not a continuous change.
        if (c instanceof EffectInstance e) {
            if (c.getUser().hasCounter(CounterType.Frozen)
                && e.getTypeInstance() != EffectType.Continuous) {
                e.setNegation(true);
                changed = true;
            }
        }
        // If the change from is negated, then whatever's below it is negated.
        if (resolveNegation(c, eventList, affecting)) changed = true;

        // Otherwise resolve the change.
        for (ContinuousInstance change : affecting) {
            systemChange(change.effect().getTypeInstance(),
                    ChangeInfo.AndInfo(ChangeInfo.EffectReference(c), change.info())
            );
            changed = true; // Affecting is only true for those it WOULD change.
        }
        return changed;
    }

    private void resolveStateContinuous(List<GameEvent> eventList, List<ContinuousInstance> affecting) {
        final List<ContinuousInstance> changes = getStateContinuous(affecting);
        for (ContinuousInstance change : changes) {
            systemRecursiveChange(change.effect().getTypeInstance(), change.info(), eventList);
        }
    }

    private void resolveName(LivingObject set, List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        List<String> prefixes = new ArrayList<>();
        ChangeInfo.Name nameSet = null;
        for (ContinuousInstance nameChange : getContinuousThatApplyOnObject(set, activeContinuous,
            e -> e.effect().getTypeInstance().getSimultType() == SimultType.Change_RemoveName)
            .reversed()) { // In order of increasing SimultNum for higher priority to take advantage
            switch(nameChange.effect().getTypeInstance()) {
                case AddDoomedToName -> prefixes.add("Doomed");
                case AddVolcanicToName -> prefixes.add("Volcanic");
                case RemoveName -> nameSet = ChangeInfo.Name("");
                case CopyTargetsName -> {
                    // The target is the name being copied
                    nameSet = nameChange.info().payload().as(ChangeInfo.Name.class).orElse(ChangeInfo.Name(""));
                }
            }
        }
        final String newName;
        if (nameSet == null) newName = resolveName(set.getNameInstance(), prefixes);
        else newName = nameSet.name();
        if (!Objects.equals(set.getNameInstance(), newName)) {
            systemRecursiveChange(EffectChangeType.setName, ChangeInfo.OnTarget(set, ChangeInfo.Name(newName)), eventList);
        }
    }

    private String resolveName(String baseName, List<String> prefixes) {
        StringBuilder builder = new StringBuilder(3); // Probably not more than 3
        for (String string : prefixes) builder.append(string);
        builder.append(baseName);
        return builder.toString();
    }

    private void resolveNegation(LivingObject set, List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        boolean negation = isAnyContinuousOnObjectWith(set, activeContinuous,
            c -> c.effect().getTypeInstance().getSimultType() == SimultType.Negate); // If a negation change is on the object
        if (negation != set.isNegated()) { // If the object isn't negated, negate it.
            systemRecursiveChange(EffectChangeType.Negate, ChangeInfo.Target(set), eventList);
        }
    }

    /** @return whether the change's negation status was changed */
    private boolean resolveNegation(EffectObject set, List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        if (set.getEffectFrom().isNegated()) { set.setNegation(true); return true; }
        boolean negation = activeContinuous.stream().anyMatch(e ->
            e.effect().getTypeInstance().getSimultType() == SimultType.Negate
                // The thing's targeting it.
            && e.info().as(ChangeInfo.EffectReference.class).stream().anyMatch(r -> r.reference().getEffectID() == set.getEffectID()));
        if (negation != set.isNegated()) {
            systemRecursiveChange(EffectChangeType.NegateOneEffect, ChangeInfo.EffectReference(set), eventList);
            return true;
        }
        return false;
    }

    /**
     * <p>Given a LivingObject, updates it's commander 1 and commander 2 visibility according to it's state.
     * <p>Deliberately does not use EffectChange to do this, as this is all that is needed to resolve visibility.
     * Continuous would change the revealed / excavated / searched state on the card itself.
     */
    private void resolveVisibility(CardInstance set) {
        // Sets owner vis to true and opponent vis to false
        Consumer<LivingObject> setOnlyOwnerVis = l -> {
            if (l.getUser() == SideID.ONE) {
                l.setCommanderOneVis(true);
                l.setCommanderTwoVis(false);}
            else {
                l.setCommanderOneVis(false);
                l.setCommanderTwoVis(true);}};

        // Conditions
        if (set.isRevealed() || set.isExcavated() || set.isSearched()) {
            set.setCommanderOneVis(true);
            set.setCommanderTwoVis(true);
        }
        else if (set.getInstancePosition().getBoardLocation().isPublicLocation()) {
            if (set.isShrouded() || !set.isFaceUp()) {
                setOnlyOwnerVis.accept(set);
            }
            else {
                set.setCommanderOneVis(true);
                set.setCommanderTwoVis(true);
            }
        }
        else { // If in the deck, then the owner doesn't know where it is.
            if (set.getInstancePosition().getBoardLocation().isDeck()) {
                set.setCommanderOneVis(false);
                set.setCommanderTwoVis(false);
            }
            // If not in the deck, but isn't a public location (decisive deck / hand) then only the owner sees it.
            else setOnlyOwnerVis.accept(set);
        }
    }

    /** The resolved owner/controller/user of a living object after continuous effects. */
    private record SideResolution(SideID owner, SideID controller, SideID user) { }

    /** Given a CardInstance, updates its owner, control, and use instance state from continuous effects. */
    private void resolveCardControlUseOwner(CardInstance set, List<GameEvent> eventList, List<ContinuousInstance> activeContinuous) {
        final SideResolution r = resolveSides(set, activeContinuous, new HashSet<>());
        if (set.getOriginalOwner() != r.owner()) {
            systemRecursiveChange(EffectChangeType.setOwner,
                ChangeInfo.OnTarget(set, ChangeInfo.Side(r.owner())), eventList);
        }

        if (set.getController() != r.controller()) {
            systemRecursiveChange(EffectChangeType.setController,
                ChangeInfo.OnTarget(set, ChangeInfo.Side(r.controller())), eventList);
        }

        if (set.getUser() != r.user()) {
            systemRecursiveChange(EffectChangeType.setUser,
                ChangeInfo.OnTarget(set, ChangeInfo.Side(r.user())), eventList);
        }
    }

    /** Resolves owner, then controller, then user for one object. */
    private SideResolution resolveSides(LivingObject check, List<ContinuousInstance> activeContinuous, Set<Integer> path) {
        if (!path.add(check.getInstanceID())) {
            final SideID base = check.getOriginalOwner();
            return new SideResolution(base, base, base);
        }
        try {
            final SideID owner = resolveOwner(check, activeContinuous, path);

            if (check.getInstancePosition().getBoardLocation() != BoardLocation.FIELD) {
                // Off field, user is the pile's side, controller is nobody.
                final BoardLocation loc = check.getInstancePosition().getBoardLocation();
                final SideID user = loc.isOne() ? SideID.ONE : loc.isTwo() ? SideID.TWO : SideID.NEUTRAL;
                return new SideResolution(owner, SideID.NEUTRAL, user);
            }

            final SideID controller = resolveController(check, owner, activeContinuous, path);
            return new SideResolution(owner, controller, controller); // on field, user tracks controller
        } finally {
            path.remove(check.getInstanceID()); // leave the path on the way out
        }
    }

    /** Resolves owner for one object. */
    private SideID resolveOwner(LivingObject check, List<ContinuousInstance> activeContinuous, Set<Integer> path) {
        final List<ContinuousInstance> ownerChanges = getContinuousThatApplyOnObject(check, activeContinuous,
            e -> e.effect().getTypeInstance() == EffectChangeType.OwnerBecomesThisCardsUser)
            .stream()
            .sorted(Comparator.comparingInt((ContinuousInstance a) -> a.effect().getUser().getPriority()).reversed())
            .toList();
        if (ownerChanges.isEmpty()) return check.getOriginalOwner();
        // Highest-priority owner-change wins: owner becomes that change's source's user.
        return resolveSides(ownerChanges.getFirst().effect().getUser(), activeContinuous, path).user();
    }

    /** Resolves controller for one object. */
    private SideID resolveController(LivingObject check, SideID owner,
                                     List<ContinuousInstance> activeContinuous, Set<Integer> path) {
        final List<ContinuousInstance> controlChanges = getContinuousThatApplyOnObject(check, activeContinuous,
            e -> e.effect().getTypeInstance() == EffectChangeType.ControllerBecomesThisCardsUser
                || e.effect().getTypeInstance() == EffectChangeType.GainControl)
            .stream()
            .sorted(Comparator.comparingInt((ContinuousInstance a) -> a.effect().getUser().getPriority()).reversed())
            .toList();

        if (controlChanges.isEmpty()) return owner; // no control change, thus it's controlled by owner

        // A ControllerBecomesThisCardsUser change overrides; highest priority wins.
        for (ContinuousInstance c : controlChanges) {
            if (c.effect().getTypeInstance() == EffectChangeType.ControllerBecomesThisCardsUser) {
                return resolveSides(c.effect().getUser(), activeContinuous, path).user();
            }
        }

        // Otherwise tally GainControl effects.
        int tally = 0;
        for (ContinuousInstance c : controlChanges) {
            final SideID side = resolveSides(c.effect().getUser(), activeContinuous, path).user();
            if (side == SideID.ONE) tally++;
            else if (side == SideID.TWO) tally--;
        }
        if (tally > 0) return SideID.ONE;
        if (tally < 0) return SideID.TWO;
        return owner;
    }

    /* --- Base State (Excluding adding and removing effects which aren't removed) ---*/
    /** Sets the state back to its non-instanced state. */
    private void resolveBaseGameState() {
        state.triggerOpportunity = state.firstOpportunity;
        state.phaseOrderInstance = new ArrayList<>(state.originalPhaseOrder);
    }

    /** Sets a living object back to it's base state.
     * *Doesn't* change back the addition / removal of effects from
     * Continuous Instance, unless the continuous no longer applies.
     */
    private void resolveBaseLivingState(LivingObject l, List<GameEvent> eventList, List<ContinuousInstance> continuous) {
        l.setNegated(false);
        l.getDeclaredChoices().clear();
        l.getDeclaredAttributes().clear();
        l.getDeclaredDirections().clear();
        l.getDeclaredZones().clear();
        l.getDeclaredNames().clear();
        l.getDeclaredNums().clear();
        l.getDeclaredPiles().clear();

        // Instanced Effects
        List<ContinuousInstance> affecting = getContinuousThatApplyOnObject(l, continuous);

        switch (l) {
            case CardInstance card -> {
                card.setAttributeInstance(card.original().attribute); // original attribute
                card.setTypeInstance(card.original().type); // original type
                card.setHealthMaxInstance(card.original().health); // original health max
                l.setOwnerInstance(l.getOriginalOwner()); // original owner
                l.setSearched(false);
                l.setExcavated(false);
                l.setRevealed(false);

                // Resolve base faceup/facedown state
                if (card.getInstancePosition().getBoardLocation().isPublicLocation()) {
                    // Don't turn shrouded cards on the field face up
                    if (!card.isShrouded()) card.setFaceUp(true);
                } else card.setFaceUp(false);

                // If not on the field
                if (!card.getInstancePosition().getBoardLocation().isField()) {
                    // Set occupation to true, as a card not on the field should always occupy when getting on the field.
                    card.setZoneOccupation(true);
                    // Set health to max health as a card not on the field doesn't have instance health
                    card.setHealthInstance(card.getHealthMaxInstance());
                }

                if (!isAnyContinuousOnObjectWith(l, continuous, cont ->
                    cont.effect().getTypeInstance().getSimultType() == SimultType.Change_RemoveName)) // If no name changing effects
                    card.setNameInstance(card.original().name); // original name

                // If no position changing continuous
                if (!isAnyContinuousOnObjectWith(l, continuous, c ->
                    EffectChangeType.isPositionChanging(c.effect().getTypeInstance()))) {
                    // If the undisplacement position isn't the same as the current position
                    if (!l.getInstancePosition().equalsWithoutRideState(l.getUndisplacementPosition())) {
                        // If undisplacing onto the field
                        if (l.getUndisplacementPosition().getBoardLocation() == BoardLocation.FIELD) {
                            // And the undisplacement is occupied
                            if (state.field.getZoneAt(l.getUndisplacementPosition()).isOccupied()) {
                                // Displace it until the aftermath phase (Doesn't matter where it comes from)
                                systemRecursiveChange(EffectChangeType.systemDisplace, ChangeInfo.Target(card), EffectDuration.END_AFTERMATH(), eventList);
                            }
                            // Else put position to undisplacement position
                            else systemRecursiveChange(EffectChangeType.systemUndisplace, ChangeInfo.Target(card), eventList);
                        }
                        // Else put position to undisplacement position
                        else systemRecursiveChange(EffectChangeType.systemUndisplace, ChangeInfo.Target(card), eventList);
                    }
                }
                // Ethereal rule, if on field with more ethereal than health
                if (l.getInstancePosition().getBoardLocation() == BoardLocation.FIELD
                && l.getHealthInstance() > 0 // Otherwise it's destroyed instead, and 0 counters would be more than negative health
                && l.getCounterNum(CounterType.Ethereal) > l.getHealthInstance()) {
                    // Displace until end of aftermath
                    systemRecursiveChange(EffectChangeType.systemDisplace, ChangeInfo.Target(card), EffectDuration.END_AFTERMATH(), eventList);
                }

                // Only cards have a place cost.
                // For the place cost, check if it's there.
                if (l.getInstancedPlaceCost() == null) {
                    // If the original place cost is not being targeted
                    if (affecting.stream().noneMatch(a -> a.info().as(ChangeInfo.EffectReference.class)
                        .map(c -> c.reference().getOriginalID()).orElse(0) == l.original().placeCost.getOriginalID()
                        // By a remove change
                        && a.effect().getTypeInstance().getSimultType() == SimultType.RemoveEffect)) {
                        // Add back the place cost
                        l.setInstancedPlaceCost(
                            new EffectInstance(l.original().placeCost, l, 0, state.nextEffectID)
                        );
                    }
                } // The new place cost is already the base
                else resolveBaseEffect(l.getInstancedPlaceCost(), affecting);
            }
            case ZoneInstance zone -> {
                l.setUser(SideID.NEUTRAL); // original user
            }
            case CommanderInstance commander -> {
                l.setHealthMaxInstance(l.original().health); // original health max
                // A commander is destroyed for as long as they're below 1 health, which is checked for at the end of the Aftermath Phase.
                l.setDestroyedState(l.getHealthInstance() <= 0); // destroyed state
                commander.setPassed(false); // passed state
                commander.setBonusCollection(0); // bonus collection
                commander.setMaxHandSizeInstance(CommanderInstance.STARTING_MAX_HAND_SIZE);
                commander.setDrawDamageInstance(CommanderInstance.STARTING_DRAW_DAMAGE);

                // Ethereal rule, if more counters than health
                if (l.getHealthInstance() > 0
                    && l.getCounterNum(CounterType.Ethereal) > l.getHealthInstance()) {
                    // Halve health and remove counters
                    systemRecursiveChange(EffectChangeType.etherealHalve, ChangeInfo.Target(commander), eventList);
                }
            }
            default -> {}
        }

        checkForRemovalAndAddition(EffectInstance.class, null, l,
            l.getInstancedEffects(), l.original().effects, affecting);
    }

    /**
     * Given an EffectInstance, sets the insides of effectInstance back to it's
     * base state, without updating effects which are still given by a continuous.
     * @param affecting a list that holds every ContinuousInstance affecting this object, for {@code getAddedBy()}.
     */
    private void resolveBaseEffect(EffectInstance e, List<ContinuousInstance> affecting) {
        if (e == null) return;
        // Conditions
        resolveBaseEffectObject(e, affecting);

        // Cost portion
        checkForRemovalAndAddition(EffectChangeInstance.class, e, e.getOwner(),
            e.getInstanceCost(), e.original().getCostChanges(), affecting);

        // Effect portion
        checkForRemovalAndAddition(EffectChangeInstance.class, e, e.getOwner(),
            e.getInstanceEffectChanges(), e.original().getEffectChanges(), affecting);
    }

    /// Resets the insides of the ConditionInstance to their base.
    private void resolveBaseCondition(ConditionInstance check, List<ContinuousInstance> affecting) {
        check.setTypeInstance(check.original().getType());
        resolveBaseStipulation(check, affecting);
    }

    /// Resets the insides of the EffectChangeInstance to their base. In comparison to condition, these just also have a duration.
    private void resolveBaseEffectChange(EffectChangeInstance check, List<ContinuousInstance> affecting) {
        check.setTypeInstance(check.original().getType());
        // If it doesn't have a duration
        if (check.getDurationInstance() == null) {
            // If the original duration is not being targeted
            if (affecting.stream().noneMatch(a -> a.info().as(ChangeInfo.EffectReference.class)
                .map(c -> c.reference().getOriginalID()).orElse(0) == check.original().getDuration().getOriginalID()
                // By a remove change
                && a.effect().getTypeInstance().getSimultType() == SimultType.RemoveEffect)) {
                // Add back the duration
                check.setDurationInstance(new EffectDurationInstance(
                    check.original().getDuration(), check.getOwner(), 0, state.nextEffectID, check
                ));
            }
        } // The new duration is already the base.
        else resolveBaseEffectObject(check.getDurationInstance(), affecting);

        resolveBaseStipulation(check, affecting);
    }

    /// Resets the {@code List<TargetType>} and {@code VariableGameNum} strength.
    /// @apiNote Do not use on DurationInstance. Its strength is it's checkNum, and it doesn't have a TargetType.
    private void resolveBaseStipulation(EffectStipulationObject check, List<ContinuousInstance> affecting) {
        // Target and strength aren't stipulation targets (Enum and VariableGameNum), thus can be removed and readded every time.
        // So they now must be.
        check.setTargetInstance(check.getOriginalTargetInstance());
        check.setStrengthInstance(check.getOriginalStrengthInstance());
        resolveBaseEffectObject(check, affecting);
    }

    /// Resets the conditions of an EffectObject.
    private void resolveBaseEffectObject(EffectObject check, List<ContinuousInstance> affecting) {
        check.setNegation(false);
        check.setUser(check.getOwner());
        checkForRemovalAndAddition(ConditionInstance.class, check, check.getOwner(),
            check.getInstanceConditions(), check.getOriginalConditions(), affecting);
    }

    /**
     * There are three options for this function, of the types that are in a list on things that implement EffectObject:
     * <p>{@code 1) EffectInstance.class, List<EffectInstance>, List<Effect>} (changeFrom doesn't matter)
     * <p>{@code 2) EffectChangeInstance.class, List<EffectChangeInstance>, List<EffectChange>} (changeFrom = EffectInstance)
     * <p>{@code 3) ConditionInstance.class, List<ConditionInstance>, List<Condition>} (changeFrom = EffectInstance or EffectChangeInstance)
     * <p>When given something that isn't one of these options, either something will throw or errors will occur.
     */
    @SuppressWarnings("unchecked")
    private <T extends isOriginal, A extends EffectObject> void checkForRemovalAndAddition(Class<A> instanceType, EffectObject changeFrom,
                                                                                           LivingObject owner,
                                                                                           List<A> instance, List<T> originals,
                                                                                           List<ContinuousInstance> affecting) {
        // Check for effects to add
        for (int oi = 0; oi < originals.size(); oi++) {
            T original = originals.get(oi);

            // If present already, continue
            boolean present = instance.stream()
                .anyMatch(e -> e.getAddedBy() == 0 && e.getOriginalID() == original.getOriginalID());
            if (present) continue;

            // If removed by a continuous, continue
            boolean removedByContinuous = affecting.stream().anyMatch(c ->
                c.effect().getTypeInstance().getSimultType() == SimultType.RemoveEffect
                    && c.info().as(ChangeInfo.EffectReference.class)
                    .map(s -> s.reference().getOriginalID()).orElse(0) == original.getOriginalID());
            if (removedByContinuous) continue;

            // Re-add at the position that keeps originals in printed order.
            int insertAt = insertionIndexForOriginal(instance, oi, originals);
            if (instanceType.isInstance(EffectInstance.class)) {
                instance.add(insertAt, (A) new EffectInstance((Effect) original, owner, 0, state.nextEffectID));
            } else if (instanceType.isInstance(EffectChangeInstance.class)) {
                instance.add(insertAt,
                    (A) new EffectChangeInstance((EffectChange) original, owner, 0, state.nextEffectID, (EffectInstance) changeFrom));
            } else if (instanceType.isInstance(ConditionInstance.class)) {
                instance.add(insertAt,
                    (A) new ConditionInstance((Condition) original, owner, 0, state.nextEffectID, changeFrom));
            } else throw new IllegalArgumentException("Class " + instanceType + " not allowed for list removal and addition.");
        }

        // Check for effects to remove
        for (int i = 0; i < instance.size(); i++) {
            A effect = instance.get(i);
            // If the change was added by a continuous
            if (effect.getAddedBy() != 0) {
                // If the continuous that added it is no longer affecting it
                if (!isAnyContinuousOnEffectWith(effect, affecting,
                    c -> c.effect().getTypeInstance().getSimultType() == SimultType.AddEffect)) {
                    // Remove the change
                    removeEffect(owner, effect);
                    i--;
                    continue;
                }
            }
            // Otherwise resolve the base
            if (instanceType.isAssignableFrom(EffectInstance.class)) {
                resolveBaseEffect((EffectInstance) effect, affecting);
            } else if (instanceType.isAssignableFrom(EffectChangeInstance.class)) {
                resolveBaseEffectChange((EffectChangeInstance) effect, affecting);
            } else if (instanceType.isAssignableFrom(ConditionInstance.class)) {
                resolveBaseCondition((ConditionInstance) effect, affecting);
            } else if (!instanceType.isAssignableFrom(EffectDurationInstance.class))
                throw new IllegalArgumentException(instanceType + " not allowed for list removal and addition.");
        }
    }
    /// Helper function for {@code checkForRemovalAndAdditiona}.
    private <T extends isOriginal, A extends EffectObject> int insertionIndexForOriginal(List<A> instances, int originalIdx, List<T> originals) {
        // IDs of originals that come before this one.
        Set<Integer> priorOriginalIds = originals.subList(0, originalIdx).stream()
            .map(hasOriginal::getOriginalID).collect(Collectors.toSet());
        int idx = 0;
        for (int i = 0; i < instances.size(); i++) {
            if (instances.get(i).getAddedBy() == 0 && priorOriginalIds.contains(instances.get(i).getOriginalID())) {
                idx = i + 1;
            }
        }
        return idx;
    }

    /// Given a LivingObject, goes through and removes ANY effectObject it owns matching with the given change.
    /// @throws IllegalArgumentException if it doesn't find the change.
    private void removeEffect(LivingObject l, EffectObject effect) {
        int id = effect.getEffectID();
        // Place cost
        if (l.getInstancedPlaceCost() != null && l.getInstancedPlaceCost().getEffectID() == id) {
            l.setInstancedPlaceCost(null);
            return;
        }
        // Effects
        for (int e = 0; e < l.getInstancedEffects().size(); e++) {
            if (l.getInstancedEffects().get(e).getEffectID() == id) {
                l.getInstancedEffects().remove(e);
                return;
            }
            // It's most likely that it's an change to be removed, so this just runs first.
        }
        for (EffectInstance e : l.getInstancedEffects()) {
            for (int i = 0; i < e.getInstanceConditions().size(); i++) {
                if (e.getInstanceConditions().get(i).getEffectID() == id) {
                    e.getInstanceConditions().remove(i);
                    return;
                }
                if (removeFromCondition(e.getInstanceConditions().get(i), id)) return;
            }
            for (int i = 0; i < e.getInstanceCost().size(); i++) {
                if (e.getInstanceCost().get(i).getEffectID() == id) {
                    e.getInstanceCost().remove(i);
                    return;
                }
                if (removeFromChange(e.getInstanceCost().get(i), id)) return;
            }
            for (int i = 0; i < e.getInstanceEffectChanges().size(); i++) {
                if (e.getInstanceEffectChanges().get(i).getEffectID() == id) {
                    e.getInstanceEffectChanges().remove(i);
                    return;
                }
                if (removeFromChange(e.getInstanceEffectChanges().get(i), id)) return;
            }
        }
        throw new IllegalArgumentException(l + " has no removable Effect Object " + effect);
    }
    /// @param id to remove from the Condition's condition
    private boolean removeFromCondition(ConditionInstance c, int id) {
        return removeFromStipulation(c, id);
    }
    /// @param id to remove from the EffectChange's condition or duration
    private boolean removeFromChange(EffectChangeInstance e, int id) {
        if (e != null && e.getDurationInstance().getEffectID() == id) {
            e.setDurationInstance(null);
            return true;
        }
        return removeFromStipulation(e, id);
    }
    /// @param id to remove from the stipulation's condition
    private boolean removeFromStipulation(EffectStipulationObject s, int id) {
        if (s != null) {
            for (int i = 0; i < s.getInstanceConditions().size(); i++) {
                if (s.getInstanceConditions().get(i).getEffectID() == id) {
                    s.getInstanceConditions().remove(i);
                    return true;
                }
            }
            for (int i = 0; i < s.getInstanceConditions().size(); i++) {
                if (removeFromCondition(s.getInstanceConditions().get(i), id)) return true;
            }
        }
        return false;
    }

    /* --- Legality Functions --- */
    /** @return True if the there is no continuous making {@code check} unaffected by {@code type}. */
    private boolean isAffectedByCounter(LivingObject check, CounterType type, List<ContinuousInstance> activeContinuous) {
        return (!(check instanceof ZoneInstance)) && switch(type) {
            case Flame -> !isAnyContinuousOnObjectWith(check, activeContinuous,
                c -> c.effect().getTypeInstance() == EffectChangeType.UnaffectedByFlameCounters);
            case Frozen -> !isAnyContinuousOnObjectWith(check, activeContinuous,
                c -> c.effect().getTypeInstance() == EffectChangeType.UnaffectedByFrozenCounters);
            default -> true;
        };
    }

    /**
     * @return a list of CardInstance that are the invalid cards in a zone, empty if the zonePlacedOn is legal.
     */
    private List<CardInstance> getInvalidZoneCards(ZoneInstance zone, List<ContinuousInstance> activeContinuous) {
        if (zone == null || zone.getCards().isEmpty() || !zone.getInstancePosition().getBoardLocation().isField()) return List.of();
        final List<CardInstance> occupying = zone.getCards().stream()
            .filter(CardInstance::fieldOccupation)
            .sorted(Comparator.comparingInt(CardInstance::getPriority).reversed()).toList();

        // Attempt to not consider 1 rider and rode pair from occupying (the one with the higher priority rode)
        Map.Entry<List<CardInstance>, Boolean> entry = filterForRiderRode(occupying, zone, activeContinuous);
        if (entry.getValue()) return entry.getKey(); // The remaining cards must be illegal, as a riderRode pair was removed.

        // If the only occupant is a card with the NORMAL card ride state, then the zone is also legal.
        if (occupying.size() == 1 && occupying.getFirst().getInstancePosition().getRideState() == CardRideState.NORMAL) {
            return List.of();
        }
        /*
        If occupying contains any cards, they are illegal.
        This is because a zonePlacedOn's legal states are only as follows:
            0 cards
            1 card with NORMAL ride state
            2 cards, 1 RIDER and 1 RODE whose getThisCardsRider() returns that RIDER
         All 3 have been checked for.
         */
        return occupying;
    }

    /**
     * @return a List CardInstance with 1 rider & Rode pair removed from the given list of zoneCards,
     * or just the given list if no cards were removed.
     * Also @return a boolean for whether a rider rode pair was removed, true if it was.
     * @param zone only used for continuous checks
     */
    private Map.Entry<List<CardInstance>, Boolean> filterForRiderRode(List<CardInstance> zoneCards, ZoneInstance zone, List<ContinuousInstance> activeContinuous) {
        for (CardInstance card : zoneCards) {
            if (card.getInstancePosition().getRideState() == CardRideState.RODE) {
                final CardInstance rider = card.getThisCardsRider();
                final List<CardInstance> riderRodeRemoved = zoneCards.stream()
                    .filter(sel -> !sel.equals(card) && !sel.equals(rider))
                    .toList();
                // If the list didn't change, then the rider is still there
                if (riderRodeRemoved.size() == zoneCards.size() - 2) {
                    return new AbstractMap.SimpleEntry<>(riderRodeRemoved, true);
                }
            }
        }
        // No card was removed.
        return new AbstractMap.SimpleEntry<>(zoneCards, false);
    }

    /** @return if check is usable for placement, only based on activeContinuous. */
    private boolean isUsable(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return !isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == EffectChangeType.NotUsable);
    }

    /** @return true if the given GameChoiceChange resolved, that is, it's conditions were met when it resolved. */
    private boolean isGameChangeResolved(GameEvent check) {
        return !check.info().has(EventInfo.FailedUse.class) && !check.info().has(EventInfo.FailedMove.class)
            && !check.info().has(EventInfo.FailedSwap.class) && !check.info().has(EventInfo.FailedWarp.class);
    }

    /** @return whether the change {@code effectsBack} before the one with the given condition did something the last time it happened. */
    private boolean isPreviousChangeResolved(ConditionInstance condition, int effectsBack) {
        final EffectChangeInstance previous = getPreviousChange(condition, effectsBack);
        if (previous == null) return false;
        // Not just the last thing that happened, since there's a strategic window between changes.
        for (List<GameEvent> simultaneous : state.justHappened.reversed()) {
            final List<GameEvent> ofPrevious = simultaneous.stream()
                .filter(e -> e.getChange().map(c -> c.getEffectID() == previous.getEffectID()).orElse(false)).toList();
            if (!ofPrevious.isEmpty()) return ofPrevious.stream().anyMatch(this::isGameChangeResolved);
        }
        return false;
    }

    /**
     * True if the card can move at least 1 zone in the given Direction.
     * Doesn't check whether the zone is occupied, since the card there may move at the same time.
     * Movement into an occupied zone is negated when it resolves instead (CR16.2.1).
     */
    private boolean isAbleToMoveAnyDirection(LivingObject choice, Direction direction, List<ContinuousInstance> activeContinuous) {
        final Position movesFrom = choice.getInstancePosition();
        if (movesFrom.getBoardLocation() != BoardLocation.FIELD) return false;
        return choice instanceof CardInstance c
            && canMoveOnto(c, state.field.stepZone(c.getUser(), movesFrom, direction, 1), activeContinuous);
    }

    /** Abbreviation for isEffectLegal that sets usedByEffectID to 0.
     * @param toTest should just be livingObjects unless looking at a target from ChangeInfo.
     */
    private boolean isEffectLegal(EffectInstance effect, List<ContinuousInstance> activeContinuous, List<LivingObject> toTest) {
        return isEffectLegal(effect, activeContinuous, toTest, 0);
    }

    /**
     * @apiNote This returns an absolute list. For example, if it is the build phase, only
     * the opportunity of the commander *with the opportunity* are legal.
     * @return {@code true} if the given EffectInstance is legal to use.
     * <p>(All Conditions of the Effect and EffectChange in the cost must
     * be legal, and one EffectChangeInstance in the change must be legal.)
     * <p>Limits on using the same Effect again before Just Happened is cleared (which ends the trigger chain):
     * <p>- Triggers and Placed Effects can only be used once per trigger chain, whatever happens after (CR13.2.2, CR14.2.1).
     * <p>- Strategic triggers can only be used once per End Of Last Resolution (CR13.2.2a). After it, only what has happened since
     * their last use can make them legal again, so they never respond to the same event twice.
     * <p>- Unshroud Effects need the card to have unshrouded again.
     * @param toTest should just be livingObjects unless looking at a target from ChangeInfo.
     */
    private boolean isEffectLegal(EffectInstance effect, List<ContinuousInstance> activeContinuous, List<LivingObject> toTest, int usedByEffectID) {
        // No Effect is currently usable from the deck, which is most of the cards, so nothing else has to be checked for them.
        if (effect.getUser().getInstancePosition().getBoardLocation().isDeck()) return false;

        final int lastResponse = switch (effect.getTypeInstance()) {
            case Trigger, Placed, Unshroud -> getLastResponse(effect);
            default -> -1;
        };
        if (lastResponse == -1) return isEffectLegalNow(effect, activeContinuous, toTest, usedByEffectID);

        if (effect.getTypeInstance() != EffectType.Unshroud) {
            if (!effect.isUsableBetweenEffectsInstance()) return false; // Not Strategic, so once per trigger chain
            if (!isLastResolutionEndedSince(lastResponse)) return false;
            // A phase timing point lasts for one trigger chain, so a Strategic trigger already responded to it.
            if (effect.getInstanceConditions().stream().anyMatch(c -> isPhaseTiming(c.getTypeInstance()))) return false;
        }
        // Check it as if only what happened since its last response just happened.
        final List<List<GameEvent>> justHappened = state.justHappened;
        state.justHappened = new ArrayList<>(justHappened.subList(lastResponse + 1, justHappened.size()));
        try {
            return isEffectLegalNow(effect, activeContinuous, toTest, usedByEffectID);
        } finally {
            state.justHappened = justHappened;
        }
    }

    /** @return the index in the state's justHappened where {@code effect} was last used or declined, or -1 if it wasn't. */
    private int getLastResponse(EffectInstance effect) {
        for (int i = state.justHappened.size() - 1; i >= 0; i--) {
            if (state.justHappened.get(i).stream().anyMatch(e -> e.getChange().isEmpty()
                && e.info().as(EffectInstance.class).map(effect::equals).orElse(false))) return i;
        }
        return -1;
    }

    /** @return whether the End Of Last Resolution window happened after the given index in the state's justHappened. */
    private boolean isLastResolutionEndedSince(int index) {
        return justOccursInGameEvents(e -> e.info().as(EventInfo.NewSubTiming.class)
            .map(t -> t.equals(EventInfo.newSubTiming(SubTimingPoint.L0))).orElse(false),
            state.justHappened.subList(index + 1, state.justHappened.size()));
    }

    /** @return whether the condition is met by reaching the beginning or end of a phase. */
    private static boolean isPhaseTiming(ConditionType type) {
        return switch (type) {
            case DrawPhaseBegins, DrawPhaseEnds, BuildPhaseBegins, BuildPhaseEnds, CombatPhaseBegins, CombatPhaseEnds,
                 AftermathPhaseBegins, AftermathPhaseEnds, PhaseBegins, PhaseEnds -> true;
            default -> false;
        };
    }

    /** Should only be called by isEffectLegal, which limits what the state's justHappened has for Effects that already responded to it. */
    private boolean isEffectLegalNow(EffectInstance effect, List<ContinuousInstance> activeContinuous, List<LivingObject> toTest, int usedByEffectID) {
        EffectType type = effect.getTypeInstance();
        LivingObject user = effect.getUser();
        // Preconditions
        // If between effects or at the end of a resolution or turn, and the Effect can't be used there. Continuous aren't used at a timing point, so they stay active.
        if (state.subTimingPoint != SubTimingPoint.NONE && type != EffectType.Continuous && !effect.isUsableBetweenEffectsInstance()) return false;
        // A card unshrouded by a cost uses its Unshroud in the unshroud window, which is after the whole cost is paid (TP-U0).
        if (state.subTimingPoint == SubTimingPoint.S0 && type == EffectType.Unshroud && payingCost) return false;
        // If in the unshroud timing and change isn't Unshroud
        if (state.subTimingPoint == SubTimingPoint.U0 && type != EffectType.Unshroud && type != EffectType.Continuous) return false;

        // Conditions to *use* effects, which don't apply to the changes of each change after its use.
        // Since the condition to be in the selected
        if (type == EffectType.Action && // If action
            (state.selectedLane == null || user.getInstancePosition().getLane() != state.selectedLane // And not in selected lane
            || justHappenedThisPhase(e -> e.getChange() // Or already used action this phase
                .map(o -> o.getEffectID() == effect.getEffectID()).orElse(false)))) return false;

        return areConditionsMet(effect, c -> isEffectLegal(c, activeContinuous, toTest, usedByEffectID));
    }

    /// @return whether the conditions of the Effect and its changes are met, and nothing else. So it ignores whether it can be used now,
    /// such as the timing point, the user being negated, or an Unshroud whose card wasn't just unshrouded.
    private boolean isBaseEffectLegal(EffectInstance effect, List<ContinuousInstance> activeContinuous, List<LivingObject> toTest) {
        return areConditionsMet(effect, c -> isBaseEffectLegal(c, effect.getUser(), activeContinuous, toTest, 0));
    }

    /// @return whether every condition on the Effect and its cost is met, and every condition on at least one change in its effect portion.
    private static boolean areConditionsMet(EffectInstance effect, Predicate<ConditionInstance> isMet) {
        return effect.getInstanceConditions().stream().allMatch(isMet)
            && effect.getInstanceCost().stream().flatMap(c -> c.getInstanceConditions().stream()).allMatch(isMet)
            && effect.getInstanceEffectChanges().stream().anyMatch(c -> c.getInstanceConditions().stream().allMatch(isMet));
    }

    /**
     * Abbreviation for isEffectLegal that sets the user to the user of the {@code effect} and {@code usedByEffectID} to 0 (not checking for use).
     * @return true if an EffectStipulation Object (ConditionInstance, EffectChangeInstance, EffectDurationInstance) is legal to use.
     */
    private boolean isEffectLegal(ImmutableEffectStipulationObject effect, List<ContinuousInstance> activeConstantContinuous, List<LivingObject> toTest) {
        return isEffectLegal(effect, activeConstantContinuous, toTest, 0);
    }

    /**
     * Abbreviation for isEffectLegal that sets the user to the user of the {@code effect}.
     * @return true if an EffectStipulation Object (ConditionInstance, EffectChangeInstance, EffectDurationInstance) is legal to use.
     */
    private boolean isEffectLegal(ImmutableEffectStipulationObject effect,
                                  List<ContinuousInstance> activeConstantContinuous,
                                  List<LivingObject> toTest,
                                  int usedByEffectID) {
        return isEffectLegal(effect, effect.getUser(), activeConstantContinuous, toTest, usedByEffectID);
    }

    /**
     * @return true if an EffectStipulation Object (ConditionInstance, EffectChangeInstance, EffectDurationInstance) is legal to use.
     * @apiNote This is the ONLY way that effects are checked for legality right before resolution.
     */
    private boolean isEffectLegal(ImmutableEffectStipulationObject effect,
                                  LivingObject user,
                                  List<ContinuousInstance> activeConstantContinuous,
                                  List<LivingObject> toTest,
                                  int usedByEffectID) {
        if (!state.gameGoing) return false;

        // In the interest of time, since no card currently has an effect which is usable from the deck,
        if (user.getInstancePosition().getBoardLocation().isDeck()) return false;

        final EffectType type = effect.getEffectFrom().getTypeInstance();

        // --- Preconditions based on type ---
        if (user.getUser() == SideID.NEUTRAL) return false; // NEUTRAL is only applicable to zones who don't have a user, so those zones cannot use effects.
        if (user.isNegated() || effect.isNegated()) return false; // If negated
        // If the user isn't faceUp, and it's NOT because its shrouded. However, a place cost is paid from the hand or decisive deck, where cards are face down.
        if (!user.isFaceUp() && !user.isShrouded() && type != EffectType.PlaceCost) return false;
        if (user.isShrouded() && !effect.getEffectFrom().isUsableWhileShroudedInstance()) return false; // If shrouded, the effect must be able to be used while shrouded

        // Preconditions based on effectType that apply while the change is going on (Must be true for each effectChange of the change during the change)
        if (user.getInstancePosition().getBoardLocation() != BoardLocation.FIELD) switch(type) {
            case Placed, Unshroud, Action -> {
                return false; // Must be on the field (an off field position requirement doesn't make any sense for these)
            }
        }

        // Preconditions to use the effect. A duration is from an effect that was already used, so it lasts even when that effect can't be used again.
        if (!isOfDuration(effect)) {
            if (state.isInTriggerChain) switch (type) {
                case Activatable, Opportunity, Action -> {
                    return false; // Cannot be used in a trigger chain
                }
            }

            if (type == EffectType.Placed && (!justHappened(e -> e.getChange().isPresent() && e.info().hasTarget(user)
                && e.getChange().get().getTypeInstance().getSimultType() == SimultType.Place) // Must have just been placed
            )) return false;

            if ((type == EffectType.Activatable || type == EffectType.Opportunity)
                && state.opportunityHolder.getOriginalOwner() != user.getUser() // Must have the opportunity
            ) return false;

            if (type == EffectType.Unshroud && (!justHappened(e -> e.getChange().isPresent() && e.info().hasTarget(user)
                && e.getChange().get().getTypeInstance().getSimultType() == SimultType.Unshroud) // Must have just unshrouded
            )) return false;
        }

        // --- Conditions based on game rules ---
        if (user.getCounters().contains(CounterType.Frozen)
            && type != EffectType.Continuous) return false;

        return isBaseEffectLegal(effect, user, activeConstantContinuous, toTest, usedByEffectID);
    }

    /// @return whether the written conditions are met, without anything else that isEffectLegal checks first.
    private boolean isBaseEffectLegal(ImmutableEffectStipulationObject effect,
                                      LivingObject user,
                                      List<ContinuousInstance> activeConstantContinuous,
                                      List<LivingObject> toTest,
                                      int usedByEffectID) {
        // If every condition on a condition is true, then the condition itself is true, without checking it.
        if (effect instanceof ConditionInstance condition) {
            boolean ConditionOnConditionTrue =
                // Starts as true when the condition has conditions
                !condition.getInstanceConditions().isEmpty();
            for (ConditionInstance upperCondition : condition.getInstanceConditions()) {
                int checkVal = upperCondition.getStrengthInstance().getValue(this, toController(user.getUser()), condition, user, activeConstantContinuous);
                if ((!upperCondition.getInstanceConditions().isEmpty() // Has conditions of its own
                    && !isBaseEffectLegal(upperCondition, upperCondition.getUser(), activeConstantContinuous, toTest, usedByEffectID)) // And isn't legal
                    // Doesn't have it's own conditions and isn't legal
                    || !checkCondition(condition, checkVal, toTest, activeConstantContinuous, usedByEffectID, true)) {
                    // Set to false if the condition isn't legal
                    ConditionOnConditionTrue = false;
                }
            }
            if (ConditionOnConditionTrue) return true;
            else return checkCondition(condition,
                condition.getStrengthInstance().getValue(this, toController(user.getUser()), condition, user, activeConstantContinuous),
                toTest, activeConstantContinuous, usedByEffectID, true);
        }

        for (ConditionInstance condition : effect.getInstanceConditions()) {
            if (!isBaseEffectLegal(condition, condition.getUser(), activeConstantContinuous, toTest, usedByEffectID)) return false;
        }
        return true;
    }

    /// @return whether the conditions of {@code card}'s Unshroud are met, or would be after it's placed.
    /// A card that isn't on the field is checked as if it's on a zone it can be placed on, since an Unshroud needs its card to be on the field.
    private boolean hasPossibleLegalUnshroud(CardInstance card, List<ContinuousInstance> activeContinuous) {
        final List<EffectInstance> unshrouds = card.getInstancedEffects().stream()
            .filter(e -> e.getTypeInstance() == EffectType.Unshroud).toList();
        if (unshrouds.isEmpty()) return false;
        // A token isn't in the game until it's placed.
        final List<LivingObject> toTest = livingObjects.contains(card) ? livingObjects
            : Stream.concat(Stream.of(card), livingObjects.stream()).toList();
        final Supplier<Boolean> isLegal = () -> unshrouds.stream().anyMatch(e -> isBaseEffectLegal(e, activeContinuous, toTest));

        final Position position = card.getInstancePosition();
        if (position.getBoardLocation().isField()) return isLegal.get();
        try {
            for (ZoneInstance zone : getPlaceableZones(card, activeContinuous)) {
                card.setPosition(zone.getInstancePosition());
                if (isLegal.get()) return true;
            }
            return false;
        } finally {
            card.setPosition(position);
        }
    }

    /** @return whether {@code effect} is a duration, or a condition for how long a duration lasts. */
    private static boolean isOfDuration(ImmutableEffectStipulationObject effect) {
        if (effect instanceof EffectDurationInstance) return true;
        return effect instanceof ConditionInstance condition
            && condition.getEffectChangeFrom() != null
            && condition.getEffectChangeFrom().getDurationInstance() != null
            && condition.getEffectChangeFrom().getDurationInstance().getInstanceConditions().contains(condition);
    }

    /** EffectChanges that are resolving are checked for legality here. */
    private boolean checkChangeConditions(Chooseable.GameChoiceChange gameChange, List<ContinuousInstance> activeContinuous, int usedByEffectID) {
        final EffectChangeType type = gameChange.change().getTypeInstance();
        final ImmutableEffectObject change = gameChange.change();
        final List<? extends LivingObject> changeTargets = gameChange.info().allAs(LivingObject.class);

        if (change.isNegated()) return false;
        // If an change (that doesn't target the gamestate) has no target, then it can't be performed.
        if ((changeTargets == null || changeTargets.isEmpty())
            && !type.getAffectingType().contains(AffectingType.State)) return false;

        final LivingObject user = change.getUser();
        final Controller controller = toController(user.getUser());
        final List<LivingObject> objects = livingObjects;
        // Conditions that are stated in the change itself are checked for here.
        for (ConditionInstance condition : change.getInstanceConditions()) {
            if (changeTargets != null) {
                for (LivingObject target : changeTargets) {
                    int checkVal = condition.getStrengthInstance().getValue(this, controller, condition, target, activeContinuous);
                    if (!checkCondition(condition, checkVal, objects, activeContinuous, usedByEffectID, false)) return false;
                    if (condition.getTypeInstance() == ConditionType.Optional) break; // Only asked once, not once per target.
                }
            }
            else {
                int checkVal = condition.getStrengthInstance().getValue(this, controller, condition, activeContinuous);
                if (!checkCondition(condition, checkVal, objects, activeContinuous, usedByEffectID, false)) return false;
            }
        }

        return true;
    }

    /** @return true if the given condition is met with the given checkValue for the given targets. */
    private boolean checkCondition(ConditionInstance condition,
                                   int checkVal,
                                   List<LivingObject> available,
                                   List<ContinuousInstance> activeContinuous,
                                   int usedByEffectID,
                                   boolean checkingForEffectLegality) {
        return checkCondition(condition, checkVal, available, state.justHappened, activeContinuous, usedByEffectID, checkingForEffectLegality);
    }

    /** @return True if the condition is met with the checkValue for the given targets for the given events that have just happened.
     * @param justHappened isn't instanced because it can also be List lastSimultaneous, rather than the whole justHappened.
     * @param checkingForEffectLegality When true, conditions which provide selections to the user return true rather than selecting.
     *                                  (e.g. {@code Optional}, {@code Choose(x)}).
     *                                  {@code Target} is also anything that could be targeted (see {@link #getPossiblePreviousTargets}).
     */
    private boolean checkCondition(ConditionInstance condition,
                                   int checkVal,
                                   List<? extends LivingObject> available,
                                   List<List<GameEvent>> justHappened,
                                   List<ContinuousInstance> activeContinuous,
                                   int usedByEffectID,
                                   boolean checkingForEffectLegality) {
        if (condition.isNegated()) return false;
        final LivingObject user = condition.getUser();
        // Which of the possible targets will be targeted isn't known yet, so there may not be more than the maximum.
        if (checkingForEffectLegality && condition.getTargetInstance().contains(TargetType.Target)
            && (condition.getTypeInstance() == ConditionType.MaxThings || condition.getTypeInstance() == ConditionType.MaxHealth)) return true;
        switch (condition.getTypeInstance()) {
            case ALWAYS_MET -> {
                return true;
            }

            case NOT_MET -> {
                return false;
            }

            case MinHealth -> {
                for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality)) checkVal -= check.getHealthMaxInstance();
                return checkVal <= 0;
            }

            case MaxHealth -> {
                for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality)) checkVal -= check.getHealthMaxInstance();
                return checkVal >= 0;
            }

            case MinMaterial -> {
                checkVal = discountedMaterial(condition.getEffectFrom(), checkVal);
                for (CommanderInstance check : getCommanderChoices(condition, available, activeContinuous, justHappened)) checkVal -= check.getMaterial();
                return checkVal <= 0;
            }

            case MinPrecision -> {
                for (CommanderInstance check : getCommanderChoices(condition, available, activeContinuous, justHappened)) {
                    if (check.getPrecision() < checkVal) return false;
                }
                return true;
            }

            case HigherThan0Strength -> {
                return checkVal > 0;
            }

            case AvailableAttackPlacementSpace -> {
                for (CommanderInstance check : getCommanderChoices(condition, available, activeContinuous, justHappened)) {
                    for (ZoneInstance zoneInstance : state.field.getPlayerAttackZones(check.getSide())) {
                        if (zoneInstance.isEmpty()) checkVal--;
                    }
                }
                return checkVal <= 0;
            }

            case AvailableProductionPlacementSpace -> {
                for (CommanderInstance check : getCommanderChoices(condition, available, activeContinuous, justHappened)) {
                    for (ZoneInstance zoneInstance : state.field.getPlayerProductionZones(check.getSide())) {
                        if (zoneInstance.isEmpty()) checkVal--;
                    }
                }
                return checkVal <= 0;
            }

            case MinThings -> {
                checkVal -= getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality).size();
                return checkVal <= 0;
            }

            case MaxThings -> {
                checkVal -= getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality).size();
                return checkVal >= 0;
            }

            case MaxEffectPerTurn -> {
                // The log has the change or Effect that was used, never the condition limiting it.
                final ImmutableEffectObject limited = condition.getEffectChangeFrom() != null
                    ? condition.getEffectChangeFrom() : condition.getEffectFrom();
                checkVal -= getTimesUsedThisTurn(limited, activeContinuous);
                return checkVal > 0;
            }

            case ExclusivePerTurn -> {
                // It's a condition on an effect change
                if (condition.getEffectChangeFrom() != null) {
                    final EffectChangeInstance changeFrom = condition.getEffectChangeFrom();
                    for (EffectChangeInstance change : getInstancedEffects().stream().flatMap(e -> e.getInstanceEffectChanges().stream()).filter(e -> e.equals(changeFrom)).toList()) {
                        checkVal -= Math.toIntExact(room.getLog().getLog(state.turn).stream()
                            .filter(g ->
                                g.stream().anyMatch(e -> e.getChange().isPresent()
                                    && e.getChange().get().getEffectChangeFrom().equals(change)))
                            .count());
                    }
                } // It's a condition on an Effect
                else for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality)) {
                    final EffectInstance effectFrom = condition.getEffectFrom();
                    // For every effect instance used
                    for (EffectInstance effect : getInstancedEffects().stream().filter(e -> e.equals(effectFrom)).toList()) {
                        checkVal -= Math.toIntExact(room.getLog().getLog(state.turn).stream()
                            .filter(g ->
                                g.stream().anyMatch(e -> e.info().as(EffectInstance.class)
                                    .map(effect::equals).orElse(false)))
                            .count());
                    }
                } // (A Condition would never have exclusive as it's Condition)
                return checkVal > 0;
            }

            case MinCounters -> {
                for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality))
                    checkVal -= check.getCounters().size();
                return checkVal <= 0;
            }

            case MinEchoCounters -> {
                for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality))
                    checkVal -= check.getCounters().stream()
                    .filter(CounterType::isEchoCounter)
                    .toList().size();
                return checkVal <= 0;
            }

            case ConditionType t when t.getCounter() != null -> {
                final CounterType counter = t.getCounter();
                for (LivingObject check : getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality)) {
                    checkVal -= check.getCounters().stream()
                        .filter(c -> c == counter)
                        .toList().size();
                }
                return checkVal <= 0;
            }

            case IfLastChangeResolved -> {
                return isPreviousChangeResolved(condition, 1);
            }

            case IfSecondLastChangeResolved -> {
                return isPreviousChangeResolved(condition, 2);
            }

            // --- GameState conditions ---
            case DrawPhaseBegins, DrawPhaseEnds,
                 BuildPhaseBegins, BuildPhaseEnds,
                 CombatPhaseBegins, CombatPhaseEnds,
                 AftermathPhaseBegins, AftermathPhaseEnds -> {
                return state.mainTimingPoint == switch (condition.getTypeInstance()) {
                    case DrawPhaseBegins -> MainTimingPoint.D0;
                    case DrawPhaseEnds -> MainTimingPoint.D1;
                    case BuildPhaseBegins -> MainTimingPoint.B0;
                    case BuildPhaseEnds -> MainTimingPoint.B3; // B2 is after each opportunity
                    case CombatPhaseBegins -> MainTimingPoint.C0;
                    case CombatPhaseEnds -> MainTimingPoint.C4;
                    case AftermathPhaseBegins -> MainTimingPoint.A0;
                    case AftermathPhaseEnds -> MainTimingPoint.A2;
                    default -> throw new IllegalArgumentException("How did we get here?");
                };
            }

            case EndOfResolution -> {
                return state.subTimingPoint == SubTimingPoint.L0;
            }

            case EndOfTurn -> {
                return state.subTimingPoint == SubTimingPoint.E0;
            }

            case PhaseBegins -> {
                return switch(state.mainTimingPoint) {
                    case D0, B0, C0, A0 -> true;
                    default -> false;
                };
            }

            case PhaseEnds -> {
                return switch(state.mainTimingPoint) {
                    case D1, B3, C4, A2 -> true;
                    default -> false;
                };
            }

            // --- Selected Conditions ---
            // Optional may only be used for EffectChange Conditions.
            case Optional -> {
                return checkingForEffectLegality ||
                    getPlayerOption(toController(user.getUser()), Chooseable.GameChoiceChange.OPTIONAL(condition.getEffectChangeFrom()));
            }

            case Choice -> {
                return checkingForEffectLegality ||
                    condition.getUser().getDeclaredChoices().contains(checkVal);
            }

            // --- Cards that Use cards conditions ---
            case MaterialAvailable -> {
                return canMakeExactSum(
                    getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality).stream() // Used object must be used by the checked usedByEffectID AND it cannot be the card that is being placed
                        .filter(o ->  o.getUsedByEffectID().contains(usedByEffectID) && o.getInstanceID() != condition.getUser().getInstanceID())
                        .map(c -> getMaterialPlaceCost(c, activeContinuous).getValue(this, toController(condition.getUser().getUser()), condition, condition.getUser(), activeContinuous))
                        .toList(),
                    checkVal);
            }

            case CountersAvailable -> {
                return getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality).stream()
                    .filter(o -> o.getUsedByEffectID().contains(usedByEffectID) && o.getInstanceID() != condition.getUser().getInstanceID())
                    .map(LivingObject::getCounters)
                    .flatMap(List::stream)
                    .toList()
                    .size() >= checkVal;
            }

            case HealthAvailable -> {
                return getLivingChoices(condition, available, activeContinuous, justHappened, checkingForEffectLegality).stream()
                    .filter(o -> o.getUsedByEffectID().contains(usedByEffectID) && o.getInstanceID() != condition.getUser().getInstanceID() && o.getInstancePosition().getBoardLocation() == BoardLocation.FIELD)
                    .mapToInt(LivingObject::getHealthMaxInstance)
                    .sum() >= checkVal;
            }

            default -> throw new IllegalArgumentException("Condition type (" + condition.getTypeInstance() + ") is not implemented.");
        }
    }

    /** @return if a commander can pay the given material, which is being asked for by ImmutableEffectObject check. */
    private boolean isMaterialPayable(int materialToPay, CommanderInstance commander, ImmutableEffectObject check, List<ContinuousInstance> activeContinuous) {
        // Effect and activeContinuous checks to be added when continuous may affect this.
        return (commander.getMaterial() >= materialToPay);
    }

    /**
     * @param check the EffectInstance or EffectChangeInstance being used (not a condition on it).
     * @return the number of times the object was used, based on applicable continuous.
     */
    private int getTimesUsedThisTurn(ImmutableEffectObject check, List<ContinuousInstance> activeContinuous) {
        int totalRemoved = 0;
        for (ContinuousInstance affecting :
            getContinuousThatApplyOnEffect(check, activeContinuous,
                c -> switch(c.effect().getTypeInstance()) {
                    case LowerTimesUsed, ResetTimesUsed -> true;
                    default -> false;
                })) {
            if (affecting.effect().getTypeInstance() == EffectChangeType.ResetTimesUsed) return 0;
            else totalRemoved += affecting.info().strengthOr0();
        }
        return Math.toIntExact(room.getLog().getLog(state.turn).stream()
                // Once per simultaneous
            .filter(l -> l.stream()
                .anyMatch(e ->
                    // The change referenced by the effect choice equals check
                    (e.getChange().isPresent() && (e.getChange().get().equals(check)))
                    // The EffectInstance referenced by the effect choice equals check.
                    // An Effect that was declined is also referenced, but wasn't used.
                || (e.info().as(EffectInstance.class).map(ei -> ei.equals(check)).orElse(false)
                    && !e.info().has(EventInfo.NotUsed.class))))
            .count() - totalRemoved);
    }

    /* Player Input Functions */
    /** @return the numbers a commander chooses from a list of Integer. */
    private List<Integer> getCommanderNumber(Controller controller, List<List<Integer>> choices) {
        return controller.setChoice(Chooseable.Num.class,
            (choices.stream().map(i -> i.stream().map(Chooseable.Num::new).toList()).toList()))
            .stream().map(Chooseable.Num::num).toList();
    }

    /** @return the choices a commander chooses from a {@code List<List<Chooseable.GameChoice>> legalChoices},
     * whose size is {@code legalChoices.size()}. Duplicate choices across each {@code List<Chooseable.GameChoice>} cannot be chosen.
     *  @apiNote You must include a "Pass" option for this choice to be passed. */
    private List<Chooseable.GameChoice> getPlayerChoice(Controller controller, List<List<Chooseable.GameChoice>> legalChoices) {
        List<List<Chooseable.GameChoice>> controllerChoices = legalChoices.stream()
            .map(g -> g.stream() // Filter each list for the GameChoice user being the same.
                .filter(e -> e.effect() == null || e.effect().getUser().getUser() == toSideID(controller)).toList())
            .toList();
        // If the only choice is to not use anything, there's nothing to ask.
        if (controllerChoices.size() == 1 && controllerChoices.getFirst().size() == 1
            && controllerChoices.getFirst().getFirst().effect() == null) return controllerChoices.getFirst();
        return controller.setChoice(Chooseable.GameChoice.class, controllerChoices);
    }

    /**
     * @return the choices a commander chooses from a {@code List<List<Chooseable.GameChoiceChange>> legalChoices},
     * whose size is legalChoices.size(). Duplicate choices across each {@code List<Chooseable.GameChoiceChange>} cannot be chosen.
     */
    private List<Chooseable.GameChoiceChange> getPlayerChangeChoice(Controller controller, List<List<Chooseable.GameChoiceChange>> legalChoices) {
        if (legalChoices.isEmpty()) { return List.of(); }
        if (legalChoices.size() == 1 && legalChoices.getFirst().size() == 1) { return List.of(legalChoices.getFirst().getFirst()); }
        return controller.setChoice(Chooseable.GameChoiceChange.class, legalChoices);
    }

    /** @return whether the player chose to use the choice. Running out of time counts as not using it. */
    private boolean getPlayerOption(Controller controller, Chooseable.GameChoice yesChoice) {
        return controller.setChoice(Chooseable.GameChoice.class,
                List.of(List.of(
                    yesChoice,
                    Chooseable.GameChoice.NOT_USED(yesChoice)
                )
            )).getFirst().equals(yesChoice);
    }

    /** @return whether the player chose to use the choiceChange. Running out of time counts as not using it. */
    private boolean getPlayerOption(Controller controller, Chooseable.GameChoiceChange yesChoice) {
        return controller.setChoice(Chooseable.GameChoiceChange.class,
                List.of(List.of(
                    yesChoice,
                    Chooseable.GameChoiceChange.NOT_USED(yesChoice.change())
                ))
            ).getFirst().equals(yesChoice);
    }

    /** Makes a RandomControllerInstance. Use to make random choices. */
    private RandomControllerInstance getPlayerRandom(Controller chooser) {
        return new RandomControllerInstance(chooser.getRoom(), chooser.getCommander(), random);
    }

    /* --- Choice Resolution Functions (Makes all player choices) --- */
    /**
     * Given a list of EffectInstance and a chooser, creates GameChoice with a preview of options for that choice.
     * Filters by legalEffects which can be used by the chooser.
     * @param notSelecting The GameChoice for not using any of the Effects, like passing. Added if every Effect the chooser can use
     *                     is optional, including when they have none. {@code null} if it should never be added.
     */
    List<Chooseable.GameChoice> getGameChoices(CommanderInstance chooser, List<EffectInstance> legalEffects,
                                               List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous,
                                               Chooseable.GameChoice notSelecting) {
        final List<EffectInstance> usable = legalEffects.stream()
            .filter(e -> state.getCommander(e.getUser().getUser()) == chooser)
            .toList();
        final List<Chooseable.GameChoice> choices = new ArrayList<>(usable.stream()
            .map(e -> getGameChoice(e, activeConstantContinuous, lastSimultaneous))
            .toList());
        if (notSelecting != null && usable.stream().allMatch(EffectInstance::isOptionalInstance)) choices.add(notSelecting);
        return choices;
    }

    /** Given an EffectInstance and activeConstantContinuous, creates a GameChoice with a preview of options for that choice. */
    private Chooseable.GameChoice getGameChoice(EffectInstance checkEffect, List<ContinuousInstance> activeConstantContinuous,
                                                List<List<GameEvent>> lastSimultaneous) {
        Set<LivingObject> costTarget = new HashSet<>();
        for (EffectChangeInstance effectChange : checkEffect.getInstanceCost()) {
            costTarget.addAll(getLivingChoices(effectChange, activeConstantContinuous, lastSimultaneous));
        }
        Set<LivingObject> effectTarget = new HashSet<>();
        for (EffectChangeInstance effectChange : checkEffect.getInstanceCost()) {
            effectTarget.addAll(getLivingChoices(effectChange, activeConstantContinuous, lastSimultaneous));
        }
        // Eventually update EventInfo.none() to be based on the given effect.
        return new Chooseable.GameChoice(checkEffect, EventInfo.effectInfo(costTarget.stream().toList(), effectTarget.stream().toList(), EventInfo.none()));
    }

    /**
     * Abbreviation for getChoices that targets all the change's choices and automatically generates information.
     * This should be the base one used.
     */
    private List<List<Chooseable.GameChoiceChange>> getChoiceChanges(EffectChangeInstance change, List<ContinuousInstance> activeContinuous,
                                                                     List<List<GameEvent>> lastSimultaneous) {
        return getChoiceChanges(change, livingObjects, activeContinuous, lastSimultaneous);
    }
    /**
     * Given an EffectChangeInstance and information, converts that change into a {@code List<List<GameChoiceChange>>}
     * that represents every possible change for that change in the order that they're done, with the given information.
     * Does not convert any effectChangeType that is used by the system.
     */
    private List<List<Chooseable.GameChoiceChange>> getChoiceChanges(ImmutableEffectChangeObject change,
                                                                     List<? extends LivingObject> wantedTargets,
                                                                     List<ContinuousInstance> activeContinuous,
                                                                     List<List<GameEvent>> lastSimultaneous) {
        return getChoiceChanges(change, change.getUser(), wantedTargets, activeContinuous, lastSimultaneous);
    }

    /**
     * Extension of getChoiceChanges that allows the user to be set.
     */
    private List<List<Chooseable.GameChoiceChange>> getChoiceChanges(ImmutableEffectChangeObject change, LivingObject setUser,
                                                                     List<? extends LivingObject> wantedTargets,
                                                                     List<ContinuousInstance> activeContinuous,
                                                                     List<List<GameEvent>> lastSimultaneous) {
        final List<List<Chooseable.GameChoiceChange>> choiceList = new ArrayList<>();

        final Controller controller = toController(change.getUser().getUser());
        final List<LivingObject> availableTargets =
            findChoicesFromList(LivingObject.class, ensureMatches(LivingObject.class, wantedTargets),
                change.getTargetInstance(), setUser, change, activeContinuous, lastSimultaneous);
        final int strength;
        strength = change.getStrengthInstance().getValue(this, toController(setUser.getUser()), change, activeContinuous);

        setChoices(choiceList, change, change.getTypeInstance(), controller, setUser, availableTargets, strength, activeContinuous, lastSimultaneous);

        return choiceList;
    }

    /// Helper function for getChoices. Adds {@code List<GameChoiceChange} to choiceList based on instance type of the given change.
    /// @param choiceList Possible are added to this given {@code list}
    /// @apiNote Using {@link Engine#getPlayerChangeChoice(Controller, List)} on choiceList after this returns a {@code List<GameChoiceChange>}
    /// which is one change. This list only contains non-matching GameChoiceChange, which is determined by identity or by an Equals ChangeInfo in the change.
    private void setChoices(List<List<Chooseable.GameChoiceChange>> choiceList,
                            ImmutableEffectChangeObject change,
                            EffectChangeType currentType,
                            Controller controller,
                            LivingObject user,
                            List<? extends LivingObject> availableTargets,
                            int strength,
                            List<ContinuousInstance> activeContinuous,
                            List<List<GameEvent>> lastSimultaneous) {
        switch (currentType) {
            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Random(EffectChangeType toRandom) -> {
                List<List<Chooseable.GameChoiceChange>> random = new ArrayList<>();
                setChoices(random, change, toRandom, getPlayerRandom(controller), user, availableTargets, strength, activeContinuous, lastSimultaneous);
                choiceList.add(getPlayerChangeChoice(getPlayerRandom(controller), random)
                    // Add random to the info of the change.
                    .stream().map(g ->
                        new Chooseable.GameChoiceChange(g.change(), ChangeInfo.AndInfo(ChangeInfo.Random(), g.info()))).toList());
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.OpponentControls(EffectChangeType toOpponent) -> {
                List<List<Chooseable.GameChoiceChange>> choices = new ArrayList<>();
                final Controller opponent = toController(toSideID(controller).opponentOf());
                setChoices(choices, change, toOpponent, opponent, user, availableTargets, strength, activeContinuous, lastSimultaneous);
                choiceList.add(getPlayerChangeChoice(opponent, choices)
                    .stream().map(g -> new Chooseable.GameChoiceChange(g.change(), g.info())).toList());
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Secretly(EffectChangeType toSecret) -> {
                List<List<Chooseable.GameChoiceChange>> choices = new ArrayList<>();
                setChoices(choices, change, toSecret, controller, user, availableTargets, strength, activeContinuous, lastSimultaneous);
                for (List<Chooseable.GameChoiceChange> choice : choices) {
                    // Add secret to the info of the change.
                    choiceList.add(choice.stream().map(g ->
                        new Chooseable.GameChoiceChange(g.change(), ChangeInfo.AndInfo(ChangeInfo.Secret(), g.info()))).toList());
                }
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceShrouded(EffectChangeType fromPlacement) -> {
                if (fromPlacement.getSimultType() != SimultType.Place)
                    throw new IllegalArgumentException("Placement replacement " + t + " with nonPlacement effect " + fromPlacement);
                // The filtering is done by setSinglePlacementChoice.
                setChoices(choiceList, change, fromPlacement, controller, user, availableTargets, strength, activeContinuous, lastSimultaneous);
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceFaceUp(EffectChangeType fromPlacement) -> {
                if (fromPlacement.getSimultType() != SimultType.Place)
                    throw new IllegalArgumentException("Placement replacement " + t + " with nonPlacement effect " + fromPlacement);
                // The filtering is done by setSinglePlacementChoice.
                setChoices(choiceList, change, fromPlacement, controller, user, availableTargets, strength, activeContinuous, lastSimultaneous);
            }

            // --- Effects which can only be done on one of the available targets ---
            // Don't need payload information other than their strength.
            case Damage -> {
                for (LivingObject l : availableTargets) {
                    if (isDamageable(l, activeContinuous)) choiceList.add(List.of(
                        new Chooseable.GameChoiceChange(
                            change,
                            ChangeInfo.OnTarget(
                                l,
                                ChangeInfo.Strength(strength)
                            )
                        )
                    ));
                }
            }

            case Restore -> {
                for (LivingObject l : availableTargets) {
                    if (isRestorable(l, activeContinuous))
                        choiceList.add(List.of(
                            new Chooseable.GameChoiceChange(
                                change,
                                ChangeInfo.OnTarget(
                                    l,
                                    ChangeInfo.Strength(strength)
                                )
                            )
                        )
                    );
                }
            }

            case CopyTargetsName -> {
                for (LivingObject l : availableTargets) {
                    if (isNameChangeable(l, activeContinuous)) {
                        choiceList.add(List.of(
                            new Chooseable.GameChoiceChange(
                                change,
                                ChangeInfo.OnTarget(
                                    l,
                                    ChangeInfo.Name(getWhatThisTargets(user).stream()
                                        .filter(o -> !(o instanceof ZoneInstance))
                                        .map(LivingObject::getNameInstance)
                                        .collect(Collectors.joining(" ")))
                                )
                            )
                        ));
                    }
                }
            }

            case MoveForwards, MoveBackwards, MoveLeft, MoveRight, MoveLeftOrRight, MoveForwardsOrBackwards,
                 MoveAnyDirection, MoveDeclaredDirection -> {
                choiceList.add(getMovementChoice(availableTargets, change, activeContinuous, strength,
                switch (currentType) {
                    case MoveForwards -> List.of(Direction.FORWARD);
                    case MoveBackwards -> List.of(Direction.BACKWARD);
                    case MoveLeft -> List.of(Direction.LEFT);
                    case MoveRight -> List.of(Direction.RIGHT);
                    case MoveLeftOrRight -> List.of(Direction.LEFT, Direction.RIGHT);
                    case MoveForwardsOrBackwards -> List.of(Direction.FORWARD, Direction.BACKWARD);
                    case MoveAnyDirection -> List.of(Direction.FORWARD, Direction.BACKWARD, Direction.LEFT, Direction.RIGHT);
                    case MoveDeclaredDirection -> user.getDeclaredDirections();
                    default -> throw new IllegalArgumentException("How did we get here?");
                }));
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.AddCounters(CounterType type) -> {
                // Adds counters to one card only.
                List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
                // Generates one choice. The strength of effect determines the number of counters that one choice gets.
                for (LivingObject choice : getLivingChoices(change, activeContinuous, state.justHappened)
                    .stream().filter(l -> isAffectedByCounter(l, type, activeContinuous)).toList()) {
                    choices.add(new Chooseable.GameChoiceChange(
                        change,
                        ChangeInfo.OnTarget(choice, ChangeInfo.Strength(strength))
                    ));
                }
                choiceList.add(choices);
            }

            // --- Effects which are done on every available target ---
            case DamageAll, RestoreAll, TargetAll, DisplaceAll, MoveAllForwards, MoveAllDeclaredDirection, ShroudAll,
                 UnshroudAll -> {
                choiceList.add(List.of(
                    new Chooseable.GameChoiceChange(
                        change,
                        ChangeInfo.OnTargets(
                            availableTargets.stream().filter(l -> switch(currentType) {
                                case DamageAll -> isMatchingTargetType(l, TargetType.isDamageable, user, change, activeContinuous, lastSimultaneous);
                                case RestoreAll -> isMatchingTargetType(l, TargetType.isRestorable, user, change, activeContinuous, lastSimultaneous);
                                case TargetAll -> isMatchingTargetType(l, TargetType.isTargetable, user, change, activeContinuous, lastSimultaneous);
                                case ShroudAll -> isMatchingTargetType(l, TargetType.isShroudable, user, change, activeContinuous, lastSimultaneous);
                                case UnshroudAll -> isMatchingTargetType(l, TargetType.isUnshroudable, user, change, activeContinuous, lastSimultaneous);
                                case DisplaceAll -> isMatchingTargetType(l, TargetType.isDisplaceable, user, change, activeContinuous, lastSimultaneous);
                                case MoveAllForwards -> isAbleToMoveAnyDirection(l, Direction.FORWARD, activeContinuous);
                                case MoveAllDeclaredDirection -> user.getDeclaredDirections().stream().anyMatch(d -> isAbleToMoveAnyDirection(l, d, activeContinuous));
                                default -> throw new IllegalArgumentException("How did we get here?");
                            }).toList(),

                            ChangeInfo.Strength(strength)
                        )
                    )
                ));
            }

            case DeclareName -> {
                List<CardDefinition> playableAndToken = CardDefinition.getPlayableCardsAndTokens().stream().toList();
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, playableAndToken.size(), true,
                    i -> ChangeInfo.DeclaredName(List.of(playableAndToken.get(i).name))));
            }

            case DeclareNonUniqueName -> {
                List<CardDefinition> playableAndToken = CardDefinition.getPlayableCardsAndTokens().stream().toList();
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, playableAndToken.size(), false,
                    i -> ChangeInfo.DeclaredName(List.of(playableAndToken.get(i).name))));
            }

            case DeclareAttribute -> {
                List<CardAttribute> attributes = CardAttribute.getCopyable().stream().toList();
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, attributes.size(), true,
                    i -> ChangeInfo.DeclaredAttribute(List.of(attributes.get(i)))));
            }

            case DeclareOwnPile -> {
                List<Pile> piles = state.getCommander(user.getUser()).getPiles();
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, piles.size(), true,
                    i -> ChangeInfo.DeclaredPile(List.of(piles.get(i)))));
            }

            case DeclareDirection -> {
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, Direction.values().length, true,
                    i -> ChangeInfo.DeclaredDirection(List.of(Direction.values()[i]))));
            }

            case DeclareLane -> {
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, state.field.getMaxLane(), true,
                    i -> ChangeInfo.DeclaredZones(state.field.getLane(i + 1))));
            }

            case DeclareThisLane -> {
                if (user.getInstancePosition().isOffField()) return;
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, 1, true,
                    i -> ChangeInfo.DeclaredZones(state.field.getLane(user.getInstancePosition().getLane()))));
            }

            case DeclareFile -> {
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, state.field.getMaxFile(), true,
                    i -> ChangeInfo.DeclaredZones(state.field.getFile(i + 1))));
            }

            case DeclareThisFile -> {
                if (user.getInstancePosition().isOffField()) return;
                choiceList.addAll(getInfoForTargets(change, availableTargets, strength, 1, true,
                    i -> ChangeInfo.DeclaredZones(state.field.getFile(user.getInstancePosition().getFile()))));
            }


            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Choice(int selectionOptions) -> {
                // The user is the target, since it's what has the declared choices. A change without a target can't resolve.
                // If there are more choices to make than options
                if (strength > selectionOptions) {
                    // Add the single selection for every choice
                    choiceList.add(List.of(new Chooseable.GameChoiceChange(
                        change, ChangeInfo.OnTarget(user, ChangeInfo.Nums(1, selectionOptions))
                    )));
                } else {
                    List<Chooseable.Num> nums =
                        VariableGameNum.getRange(1, selectionOptions, l -> true).stream()
                            .map(Chooseable.Num::new).toList();

                    List<List<Chooseable.Num>> numsList = new ArrayList<>();
                    // Add one choice for each strength.
                    // Duplicate nums cannot be selected.
                    for (int i = 0; i < strength; i++) {
                        numsList.add(nums);
                    }
                    // Get choices
                    List<Integer> choices = controller.setChoice(Chooseable.Num.class, numsList).stream().map(Chooseable.Num::num).toList();
                    // Add the final choice
                    choiceList.add(List.of(new Chooseable.GameChoiceChange(change, ChangeInfo.OnTarget(user, ChangeInfo.Nums(choices)))));
                }
            }

            case pass -> {
                choiceList.add(List.of(new Chooseable.GameChoiceChange(change, ChangeInfo.NoLegalityCheck(ChangeInfo.Target(state.getCommander(user.getUser()))))));
            }

            // --- Effects which are done on a number of available targets, as determined by strength ---
            case Reveal, ShuffleCard, SendToDiscard, SendToDestroyed, Destroy, SendToDecisiveDeck,
                 AddToHand, AddToHandWith1Rage, Discard, aftermathDiscard, Displace, Search, PutOnTopOfDeck,
                 Shroud, Unshroud -> {
                // Multiple unique targets
                // Information for these choices is an empty list - there is no strength per target.
                choiceList.addAll(getChoicePerTarget(change, strength, availableTargets, true, ChangeInfo::Target));
            }

            case HalveHealthRoundedUp, HalveHealthRoundedDown -> {
                choiceList.addAll(getChoicePerTarget(change, strength, availableTargets.stream()
                    .filter(l -> isDamageable(l, activeContinuous) && l.getInstancePosition().getBoardLocation() == BoardLocation.FIELD)
                    .toList(), true, ChangeInfo::Target));
            }

            case UniqueTarget -> {
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true, null));
            }

            case AdjacentTarget -> {
                // Can target anything adjacent to any previous target (just anything if it's the first target)
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true,
                    o -> o.stream().allMatch(
                        l -> o.getFirst().equals(l) || // Is the first target
                            o.stream().anyMatch( // Adjacent to one target
                                a -> l.getInstancePosition().isAdjacent(a.getInstancePosition())))));
            }

            case NonAdjacentTarget -> {
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true,
                    o -> o.stream().allMatch(l ->
                            o.stream().noneMatch( // No target can be adjacent
                                a -> l.getInstancePosition().isAdjacent(a.getInstancePosition())))));
            }

            case AdjacentToOriginalTarget -> {
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true,
                    o -> o.stream().allMatch(
                        l -> o.getFirst().equals(l) || // is the first target
                            // Or is adjacent to first target
                            l.getInstancePosition().isAdjacent(o.getFirst().getInstancePosition()))));
            }

            case SameLaneTarget -> {
                // Targets two+ cards in the same lane, but the first one is chosen normally.
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true,
                    o -> o.stream().allMatch( // All must be in the same file
                        l -> l.getInstancePosition().getFile() == o.getFirst().getInstancePosition().getFile())));
            }

            case SameFileTarget -> {
                // Targets two+ cards in the same file, but the first target is chosen normally.
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, true,
                    o -> o.stream().allMatch( // All must be in the same lane
                        l -> l.getInstancePosition().getLane() == o.getFirst().getInstancePosition().getLane())));
            }

            // --- Multiple things in one choice, including multiple times on the same target ---
            case MultiTarget -> {
                choiceList.addAll(getTargetChoice(controller, availableTargets, change, strength, activeContinuous, user, false, null));
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.RemoveCounters(CounterType counterToRemove) -> {
                // Removes counters from any combination of targets
                var choices = getSelectionChoiceOfChoices(change, strength, availableTargets,
                    l -> ChangeInfo.OnTargets(l, ChangeInfo.Strength(1)), // Each living in list is removed from once
                    o -> new HashSet<>(o).stream().allMatch(
                        l -> l.hasCounter(counterToRemove)
                        && l.getCounters().stream().filter(type -> type == counterToRemove).count() // o's counters
                        - o.stream().filter(a -> l.equals(a)).count() // minus the number of times o was chosen to be removed from
                        > 0)); // Cannot go below 0
                choiceList.addAll(choices);
            }

            // --- Effects which have no option for user input once used (only targets commander) ---
            case Draw, DrawFromOpponentsDeck, GainMaterial, LoseMaterial, PayMaterial -> {
                for (CommanderInstance commander : ensureMatches(CommanderInstance.class, availableTargets)) // Done on every commander target.
                    choiceList.add(
                        List.of(new Chooseable.GameChoiceChange(
                            change,
                            ChangeInfo.OnTarget(
                                commander,
                                ChangeInfo.Strength(strength)
                            )
                        ))
                    );
            }

            case Excavate -> {
                // Target is the commander who's being excavated from, which is then converted to cards to excavate.
                List<LivingObject> toExcavate = new ArrayList<>();
                for (CommanderInstance commander : ensureMatches(CommanderInstance.class, availableTargets)) {
                    toExcavate.addAll(commander.getCardsFromTopOfDeck(strength));
                }

                // Converted to a single choice of the cards being excavated
                choiceList.add(List.of(new Chooseable.GameChoiceChange(
                    change, ChangeInfo.Targets(toExcavate)
                )));
            }

            // --- Effects which have no option for user input once used and that don't target anything (target the state) ---
            case AddDrawPhase, AddBuildPhase, AddCombatPhase, AddAftermathPhase, SkipCurrentPhase,
                 RemoveDrawPhase, RemoveBuildPhase, RemoveCombatPhase, RemoveAftermathPhase -> {
                choiceList.add(List.of(new Chooseable.GameChoiceChange(
                    change,
                    ChangeInfo.Strength(strength)
                )));
            }

            // --- Placement ---
            case Place -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, strength,
                    true, activeContinuous,
                    z -> true,
                    c -> true)
                );
            }

            case PlaceAdjacentToThisCard -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, strength,
                    true, activeContinuous,
                    z -> z.getInstancePosition().isAdjacent(user.getInstancePosition()), // Filters for adjacent zones
                    c -> true)
                );
            }

            case PlaceOnTarget -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, strength,
                    true, activeContinuous,
                    z -> user.getTarget().stream().anyMatch(t -> t.isTarget(z)), // Filters for targeted zones
                    c -> true)
                );
            }

            case PlaceWithNoCost, PlaceWithNoCostShrouded -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, strength,
                    false, activeContinuous,
                    z -> true,
                    c -> true)
                );
            }

            case PlaceWithNoCostOnTarget -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, strength,
                    false, activeContinuous,
                    z -> user.getTarget().stream().anyMatch(t -> t.isTarget(z)),  // Filters for targeted zones
                    c -> true)
                );
            }

            case PlaceUsingYourCardsOnField, PlaceUsingHand, PlaceUsingDestroyed, PlaceUsingDiscard, PlaceUsingDisplaced,
                 PlaceUsingDeck, PlaceUsingDecisivePile, PlaceUsingTarget, PlaceUsingCardsOnField, PlaceUsingOpponentsCardsOnField,
                 PlaceUsingZonesYouControl -> {
                choiceList.add(getUsedPlacementChoice(controller, availableTargets, change, strength, activeContinuous,
                    z -> true,
                    c -> true,
                    u -> true));
            }

            case PlaceUsingHandOrWithEffect -> {
                choiceList.add(getUsedOrWithMaterialPlacementChoice(controller, availableTargets, change, strength, activeContinuous,
                    z -> true,
                    c -> true,
                    u -> true));
            }

            case PlaceMinusStrengthMaterialMin0 -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, 1, true, activeContinuous,
                    z -> true,
                    c -> true,
                    m -> -strength,
                    l -> l < 0 ? 0 : l)); // Min 0
            }

            case PlaceMinusStrengthMaterialNoMin -> {
                choiceList.add(getPlacementChoice(controller, availableTargets, change, 1, true, activeContinuous,
                    z -> true,
                    c -> true,
                    m -> -strength,
                    l -> l)); // No min
            }

            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceToken(String token) -> {
                final List<ZoneInstance> zoneTargets = ensureMatches(ZoneInstance.class, availableTargets);
                choiceList.add(getTokenPlacementChoice(controller, change, strength, activeContinuous,
                    zoneTargets::contains, // The zones to place on must be in the target of the placement change.
                    c -> true,
                    u -> true));
            }

            case PlaceAnyAmount -> {
                List<LivingObject> toTest = livingObjects;
                final List<ZoneInstance> zonesToPlace = getPlacementZones(change, activeContinuous);
                final CommanderInstance placingCommander = state.getCommander(change.getUser().getUser());
                List<Chooseable.GameChoiceChange> placements = new ArrayList<>();
                int totalMaterialPaid = 0;
                List<CardInstance> remainingCardsToPlace;

                // While things can still be placed
                while (isPlaceableCardInList((remainingCardsToPlace = availableTargets.stream()
                        // Cards already placed excluded
                        .filter(l -> placements.stream().noneMatch(g ->
                            ensureMatches(CardInstance.class, l).map(v -> g.info().hasTarget(CardInstance.class, v)).orElse(false)))
                        .map(l -> ensureMatches(CardInstance.class, l).stream().toList())
                        .flatMap(List::stream).toList())
                    , getPlaceDiscount(change), activeContinuous, toTest)
                    // And the player wants to place
                    && getPlayerOption(toController(change.getUser().getUser()),
                    new Chooseable.GameChoiceChange(change, ChangeInfo.KeepPlacing()))
                ) { // Option targets previous cards placed
                    final List<Chooseable.GameChoiceChange> options =
                        addSinglePlacement(placements, controller, remainingCardsToPlace,
                            List.of(), change, true, false,
                            totalMaterialPaid, activeContinuous, zonesToPlace, placingCommander,
                            c -> true,
                            u -> true,
                            m -> -1 * strength, // Subtracts strength from material cost of each card
                            l -> l < 0 ? 0 : l) // Always min 0
                            // Filter if must place shrouded or face up.
                            .stream().filter(g -> switch (g.change().getTypeInstance()) {
                                // Filter based on the type of the
                                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceShrouded ->
                                    g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                                case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceFaceUp ->
                                    !g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                                default -> true;
                            }).toList();
                    if (options.isEmpty()) break; // Nothing else can be paid for with what's left
                    // Make a choice for where the player wants to place
                    Chooseable.GameChoiceChange choice = getPlayerChangeChoice(controller, List.of(options)).getFirst();
                    ChangeInfo.Placement info = choice.info().as(ChangeInfo.Placement.class).orElseThrow();
                    placements.add(choice);
                    totalMaterialPaid += info.actualMaterial() + info.materialIncrease();
                }
                choiceList.add(placements);
                // Adding the one placements means there's only one choice for the placement, which is the remaining placements, which is chosen automatically.
            }

            case selfPlacementEffect -> {
                choiceList.add(List.of(new Chooseable.GameChoiceChange(change, ChangeInfo.Target(user))));
            }

            // --- Ride ---
            case ThisCardRides, ThisCardRidesNoCost, ThisCardRidesNoCostWithRestrictions -> {
                if (user instanceof CardInstance card) {
                    choiceList.addAll(getRideableChoice(change, strength, List.of(card), ensureMatches(CardInstance.class, availableTargets), activeContinuous, lastSimultaneous));
                }
            }

            case TargetRides, TargetRidesNoCost, TargetRidesNoCostWithRestrictions -> {
                choiceList.addAll(getRideableChoice(change, strength, ensureMatches(CardInstance.class, getWhatThisTargets(user)),
                    ensureMatches(CardInstance.class, availableTargets), activeContinuous, lastSimultaneous));
            }

            case RideAdjacent, RideAdjacentNoCost, RideAdjacentNoCostWithRestrictions -> {
                // Gets ride choices
                List<List<Chooseable.GameChoiceChange>> rideChoices = new ArrayList<>();
                for (CardInstance card : ensureMatches(CardInstance.class, availableTargets)) {
                    rideChoices.addAll(getRideableChoice(change, 1, List.of(card),
                        findChoicesFromList(CardInstance.class, state.field.getCards(), List.of(TargetType.CardsAdjacentToThisCard),
                            card, change, activeContinuous, lastSimultaneous), activeContinuous, lastSimultaneous));
                }
                // Puts it into one selection
                List<Chooseable.GameChoiceChange> rideList = rideChoices.stream().flatMap(List::stream).toList();
                for (int i = 0; i < strength; i++) {
                    // Multiplies selection for each strength (Fine because the rideable choice has an equals num)
                    choiceList.add(rideList);
                }
            }

            // --- Swap ---
            case SwapSelf -> {
                // For every target that can also move here, make the choice
                choiceList.addAll(getChoicePerTarget(change, strength,
                    availableTargets.stream().filter(l -> canSwap(user, l, activeContinuous)).toList(), true,
                    l -> ChangeInfo.EqualsNum(l.getInstanceID(), ChangeInfo.DualTarget(user, l))));
                if (choiceList.isEmpty()) choiceList.add(List.of()); // Nothing can be swapped with, so it can't resolve.
            }

            case SwapTarget -> {
                final List<CardInstance> thisTargets = ensureMatches(CardInstance.class, getWhatThisTargets(user));

                // For every target
                List<Chooseable.GameChoiceChange> choices = ensureMatches(CardInstance.class, availableTargets)
                    .stream().map(l ->
                        // For everything this targets that can swap with it
                        thisTargets.stream().filter(t -> canSwap(t, l, activeContinuous))
                            .map(t ->
                                // Make a choice to swap this card's target(s) with the card. Cannot swap the same target twice.
                                new Chooseable.GameChoiceChange(change,
                                    // Cannot select any future change whose info contains cards on positions of the swap.
                                    ChangeInfo.EqualsExclusion(info -> info.allAs(LivingObject.class).stream().anyMatch(a ->
                                            a.getInstancePosition().equalsWithoutRideState(t.getInstancePosition())
                                                || a.getInstancePosition().equalsWithoutRideState(l.getInstancePosition())),
                                        ChangeInfo.DualTarget(t, l))))
                            .toList()).flatMap(List::stream).toList();
                // Each swap needs its own target and 2 different positions.
                final int distinctPositions = (int) Stream.of(thisTargets, availableTargets).flatMap(List::stream)
                    .map(LivingObject::getInstancePosition)
                    .map(p -> List.of(p.getLane(), p.getFile()))
                    .distinct().count();
                final int distinctChoices = Math.min(thisTargets.size(), distinctPositions / 2);

                for (int i = 0; i < Math.min(strength, distinctChoices); i++) {
                    choiceList.add(choices);
                }
            }

            case Swap2From -> {
                List<List<Chooseable.GameChoiceChange>> choices = getUniqueSelectionChoiceOfChoices(change, 2, availableTargets,
                    c -> { // Cannot select any future change whose info contains cards on positions of the swap.
                        final List<Position> positions = c.stream().map(LivingObject::getInstancePosition).toList();
                        return ChangeInfo.EqualsExclusion(info -> info.allAs(LivingObject.class).stream()
                                .anyMatch(a -> positions.stream().anyMatch(p -> p.equalsWithoutRideState(a.getInstancePosition()))),
                            ChangeInfo.Targets(c));
                    },
                    // Both targets must be able to move onto each other.
                    l -> canSwap(l.getFirst(), l.get(1), activeContinuous));
                if (choices.isEmpty()) choiceList.add(List.of()); // No two can swap, so it can't resolve.
                final int distinctChoices = availableTargets.size() / 2;
                for (int i = 0; i < Math.min(strength, distinctChoices); i++) {
                    choiceList.addAll(choices);
                }
            }

            // --- Warp ---
            case WarpSelf -> {
                choiceList.addAll(getChoicePerTarget(change, 1, ensureMatches(ZoneInstance.class, availableTargets).stream()
                        .filter(z -> user instanceof CardInstance c && canWarpOnto(c, c.getThisCardsRider(), z, activeContinuous)).toList(), true,
                        z -> ChangeInfo.DualTarget(user, z)));
                if (choiceList.isEmpty()) choiceList.add(List.of()); // Nowhere to warp to, so it can't resolve.
            }

            case WarpTarget -> {
                final List<CardInstance> thisTargets = ensureMatches(CardInstance.class, getWhatThisTargets(user));
                final List<ZoneInstance> availableZones = ensureMatches(ZoneInstance.class, availableTargets);
                // For every target
                List<Chooseable.GameChoiceChange> choices = thisTargets.stream().map(t -> availableZones
                    // For every zone that the target can warp onto
                    .stream().filter(z -> canWarpOnto(t, t.getThisCardsRider(), z, activeContinuous))
                    .map(z ->
                        // Make a choice to warp onto
                        new Chooseable.GameChoiceChange(change,
                            // Cannot select future choices which warp the same card, or warp onto the same zone.
                            ChangeInfo.EqualsExclusion(info -> info.hasTarget(CardInstance.class, t) || info.hasTarget(ZoneInstance.class, z),
                                ChangeInfo.DualTarget(t, z))
                        )).toList()).flatMap(List::stream).toList();

                for (int i = 0; i < Math.min(strength, Math.min(thisTargets.size(), availableZones.size())); i++) {
                    choiceList.add(choices);
                }
            }

            // --- Effects which take some Effect Reference ---
            case IncreaseAttackDamage -> {
                choiceList.addAll(getChoicePerTarget(change, strength, availableTargets, true,
                    target -> {
                    List<ChangeInfo.EffectReference> toIncrease = target.getInstancedEffects().stream()
                        // Get damaging changes
                        .filter(Engine::isAttack)
                        .map(e -> e.getChangesIn(null, eChange -> eChange.getTypeInstance().getDetail().has(ChangeDetail.DirectDamage.class)))
                        // Convert to EffectReference
                        .flatMap(List::stream).map(ChangeInfo.EffectReference::new).toList();
                    // References every change of the target that's increasing.
                    if (!toIncrease.isEmpty()) {
                        return ChangeInfo.AndInfo(
                            toIncrease // Need to cast it for AndInfo to work.
                                .stream().map(c -> c.as(ChangeInfo.class).orElseThrow()).toList(),
                            ChangeInfo.Strength(strength));
                    } else {
                        return ChangeInfo.FailedUse();
                    }
                }));
            }

            case ThisGainsActionOf -> {
                choiceList.addAll(getChoicePerTarget(change, strength, availableTargets, true,
                    target -> {
                    List<ChangeInfo.EffectReference> actions = target.getInstancedEffects().stream()
                        // Get actions
                        .filter(e -> e.getTypeInstance() == EffectType.Action)
                        // Convert to EffectReference
                        .map(ChangeInfo.EffectReference::new).toList();
                    if (!actions.isEmpty()) {
                        // Return
                        return ChangeInfo.EffectReferences(actions);
                    } else {
                        // No actions to target, somehow, so failed use.
                        return ChangeInfo.FailedUse();
                    }
                }));
            }

            // --- Other ---
            case ChangeToAnotherValidTarget -> {
                List<LivingObject> toTest = livingObjects;
                // "One of the targets in ..." only means the ones that made it available, not everything else it targets.
                final List<TargetType> targetedTypes = change.getTargetInstance().stream()
                    .map(TargetType::getDetail)
                    .filter(TargetDetail.IsTargeting.class::isInstance)
                    .map(d -> ((TargetDetail.IsTargeting) d).target())
                    .toList();
                final List<LivingObject> changeable = targetedTypes.isEmpty() ? toTest
                    : getLivingChoicesOf(targetedTypes, change, activeContinuous, lastSimultaneous);

                final List<Chooseable.GameChoiceChange> options = new ArrayList<>();
                int numberOfDifferentTargets = 0;
                // For every target of every available target
                for (LivingObject targeting : availableTargets) {
                    for (TargetInstance t : targeting.getTarget()) {
                        if (t.getFrom() == null || changeable.stream().noneMatch(t::isTarget)) continue;
                        // For every possible target that isn't already that target
                        final List<LivingObject> different = getAllPossibleTargets(List.of(t.getFrom()), toTest, activeContinuous, lastSimultaneous)
                            .stream().filter(l -> !t.isTarget(l)).toList();
                        if (different.isEmpty()) continue;
                        numberOfDifferentTargets++;
                        for (LivingObject l : different) {
                            options.add(new Chooseable.GameChoiceChange(change,
                                ChangeInfo.EqualsNum(t.hashCode(), // The same target cannot be changed twice.
                                ChangeInfo.OnTarget(targeting,
                                    ChangeInfo.ChangeTarget(t, TargetInstance.to(targeting, l, t.getFrom()))))));
                        }
                    }
                }
                // One choice for each strength (cannot be more than the number of different targets)
                for (int i = 0; i < Math.min(strength, numberOfDifferentTargets); i++) choiceList.add(options);
                if (choiceList.isEmpty()) choiceList.add(List.of()); // Nothing to change, so it can't resolve
            }

            default -> throw new IllegalArgumentException("Choice resolution for " + currentType + " doesn't exist. " +
                "It is either not implemented, only used by other effects during resolution, or can only be called by the System.");
        }
    }

    /// @return every rideable choice the {@code rider} can use to ride the {@code targets}.
    /// @param strength Determines the number of times different riders can ride an available rode. Multiple riders cannot ride the same card, however.
    private List<List<Chooseable.GameChoiceChange>> getRideableChoice(ImmutableEffectChangeObject change,
                                                                      int strength,
                                                                      List<CardInstance> riders,
                                                                      List<CardInstance> availableTargets,
                                                                      List<ContinuousInstance> activeContinuous,
                                                                      List<List<GameEvent>> lastSimultaneous) {
        if (change.getTypeInstance().getSimultType() != SimultType.Ride)
            throw new IllegalArgumentException("Cannot get rideable choice of non-ride effect (" + change + ")");
        if (availableTargets.isEmpty()) return List.of();
        List<Chooseable.GameChoiceChange> rideList = new ArrayList<>();
        riders.forEach(rider -> {
            rideList.addAll(availableTargets.stream()
                .map(rode -> switch (change.getTypeInstance()) {
                    case EffectChangeType t when t.getDetail() instanceof ChangeDetail.RideNoCost(boolean withRestriction) ->
                        getRideableContinuous(rode, activeContinuous).stream()
                            .filter(e -> !withRestriction // Doesn't care about ride target restriction
                                // Or just is a target of the ride effect
                                || isTargetedBy(rider, e.effect(), activeContinuous, lastSimultaneous))
                            .toList();
                    // But if it does ride with cost, then it must be a target and be able to pay the rideable cost.
                    default -> getAvailableRideableContinuous(rider, rode, activeContinuous, lastSimultaneous);
                })
                .flatMap(List::stream)
                .map(c -> new Chooseable.GameChoiceChange(change,
                    // Set equals num to the instanceID of the user so no two cards can ride the same card, if the strength is higher than 1.
                    // Only the payload (the cost) of the rideable is used. With its ContinuousInfo, the ride would resolve as a continuous.
                    ChangeInfo.EqualsNum(c.effect().getUser().getInstanceID(), ChangeInfo.OnTargets(List.of(rider, c.effect().getUser()),
                        change.getTypeInstance().getDetail() instanceof ChangeDetail.RideNoCost ? ChangeInfo.None() : c.info().payload()))))
                .toList());
        });
        List<List<Chooseable.GameChoiceChange>> choiceList = new ArrayList<>();
        for (int i = 0; i < strength; i++) choiceList.add(rideList);
        return choiceList;
    }

    /// @return each target choice for the given target, removing the proper targets which are already declared.
    /// @param unique When {@code true}, the same thing can't be targeted twice.
    /// @param targetFilter Which combinations of targets can be chosen, or {@code null} if any can.
    /// When given, the choice is one choice of a whole combination of targets, rather than one choice per target.
    /// @param controller A RandomControllerInstance chooses right away. Otherwise, the choices are returned for the player to make.
    private List<List<Chooseable.GameChoiceChange>> getTargetChoice(Controller controller,
                                                                    List<? extends LivingObject> availableTargets,
                                                                    ImmutableEffectChangeObject change,
                                                                    int strength,
                                                                    List<ContinuousInstance> activeContinuous,
                                                                    LivingObject user, boolean unique,
                                                                    Predicate<List<? extends LivingObject>> targetFilter) {
        if (change.getTypeInstance().getSimultType() != SimultType.Target)
            throw new IllegalArgumentException("Cannot call getTargetChoice without a Target change (" + change.getTypeInstance() + ")");
        List<List<Chooseable.GameChoiceChange>> choices = new ArrayList<>(setDeclaredTargets(user, strength, change));
        final int remaining = strength - choices.size();
        final List<List<Chooseable.GameChoiceChange>> toChoose = targetFilter == null
            ? getChoicePerTarget(change, remaining, availableTargets, unique, l -> ChangeInfo.OnTarget(l, ChangeInfo.Strength(1))) // Each target is targeted once
            : unique ? getUniqueSelectionChoiceOfChoices(change, remaining, availableTargets, l -> ChangeInfo.OnTargets(l, ChangeInfo.Strength(1)), targetFilter)
                     : getSelectionChoiceOfChoices(change, remaining, availableTargets, l -> ChangeInfo.OnTargets(l, ChangeInfo.Strength(1)), targetFilter);
        if (controller instanceof RandomControllerInstance) {
            // Chosen randomly now, rather than by the player.
            getPlayerChangeChoice(controller, toChoose).forEach(choice -> choices.add(List.of(choice)));
        } else choices.addAll(toChoose);
        return choices;
    }

    /// Helper function for {@code getTargetChoice}.
    private List<List<Chooseable.GameChoiceChange>> setDeclaredTargets(LivingObject user, int strength, ImmutableEffectChangeObject change) {
        List<List<Chooseable.GameChoiceChange>> choiceList = new ArrayList<>();
        // For every target
        for (int i = 0; i < strength && !user.getDeclaredTarget().isEmpty(); i++) {
            // Add it to the choice list
            choiceList.add(List.of(new Chooseable.GameChoiceChange(change,
                ChangeInfo.TargetEffect(user.getDeclaredTarget().getFirst()))));
            // Then remove the declared target used
            user.getDeclaredTarget().removeFirst();
        }
        return choiceList;
    }

    /** @return a list of all usable EffectInstance that aren't continuous. */
    List<EffectInstance> getAvailableEffects(List<ContinuousInstance> activeConstantContinuous) {
        final List<EffectInstance> usableEffects = new ArrayList<>();

        List<LivingObject> testing = livingObjects;
        for (EffectInstance effect : getInstancedEffects()) {
            if (effect.getTypeInstance() != EffectType.Continuous) {
                if (isEffectLegal(effect, activeConstantContinuous, testing)) {
                    usableEffects.add(effect);
                }
            }
        }
        return usableEffects;
    }

    /* --- Choice Resolution Function Helpers --- */
    private boolean isTargetable(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return !isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == EffectChangeType.NotTargetable);
    }

    /// @return whether {@code check} is something whose health can change: a commander, or a card on the field.
    private static boolean hasHealth(LivingObject check) {
        return check instanceof CommanderInstance || check instanceof CardInstance && check.location().isField();
    }

    private boolean isDamageable(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return hasHealth(check) && !isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == EffectChangeType.NotDamageable);
    }

    private boolean isRestorable(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return hasHealth(check) && !isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == EffectChangeType.NotRestoreable);
    }

    private boolean isNameChangeable(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return !isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == EffectChangeType.NameCannotChange);
    }

    /**
     * @param strength just used to provide info for the strength in the direction given.
     * @return each movement choice in 1 direction from the given direction that are available.
     */
    private List<Chooseable.GameChoiceChange> getMovementChoice(List<? extends LivingObject> availableTargets,
                                                                ImmutableEffectChangeObject change,
                                                                List<ContinuousInstance> activeContinuous,
                                                                int strength,
                                                                List<Direction> directions) {
        List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
        for (LivingObject choice : availableTargets) {
            for (Direction direction : directions) {
                if (isAbleToMoveAnyDirection(choice, direction, activeContinuous)) {
                    choices.add(new Chooseable.GameChoiceChange(
                        change,
                        ChangeInfo.OnTarget(choice,
                            ChangeInfo.StrengthInDirection(
                                strength,
                                direction
                            )
                        )
                    ));
                }
            }
        }
        return choices;
    }

    /** @return the placement choice(s) a commander chooses that places Tokens, following other params. */
    private List<Chooseable.GameChoiceChange> getTokenPlacementChoice(Controller controller,
                                                                      ImmutableEffectChangeObject change,
                                                                      int strength,
                                                                      List<ContinuousInstance> activeContinuous,
                                                                      Predicate<ZoneInstance> zoneFilter,
                                                                      Predicate<CardInstance> cardFilter,
                                                                      Predicate<LivingObject> usedFilter) {
        final List<CardInstance> tokens = new ArrayList<>();
        for (int i = 0; i < strength; i++) {
            // Change the modifier to the modifier of the card making the token, if the creator is a card.
            if (change.getUser() instanceof CardInstance c) {
                tokens.add(CardInstance.token(state.getCommander(change.getUser().getUser()),
                    CardDefinition.getTokenID(change.getTypeInstance()), c.getModifier(), state.nextLivingID, state.nextEffectID));
            }
            else tokens.add(CardInstance.token(state.getCommander(change.getUser().getUser()),
                CardDefinition.getTokenID(change.getTypeInstance()), CardModifier.NORMAL, state.nextLivingID, state.nextEffectID));
        }

        // As I plan to have tokens that are placed using cards...
        final List<? extends LivingObject> usedThings = getUsableList(change.getTypeInstance(), change.getUser(), activeContinuous);

        // Sets "Being Used By" for each usedCard
        // This is unset by resolveAfterEffect.
        for (LivingObject beingUsed : usedThings) {
            final List<Integer> alreadyBeingUsedBy = new ArrayList<>(beingUsed.getUsedByEffectID()); // List of card's current "Used By"
            alreadyBeingUsedBy.add(change.getEffectID()); // Adds this change's "Used By"
            beingUsed.setUsedByEffectID(alreadyBeingUsedBy);
        }

        final List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
        setSinglePlacementChoice(choices, controller, tokens, usedThings, change, strength, true, null,
            activeContinuous, zoneFilter, cardFilter, usedFilter, m -> 0, l -> l);
        return choices;
    }

    /** @return the placement choice(s) a commander chooses that can place cards without using OR uses cards from the given availableTargets, following other params. */
    private List<Chooseable.GameChoiceChange> getUsedOrWithMaterialPlacementChoice(Controller controller,
                                                                                   List<? extends LivingObject> availableTargets,
                                                                                   ImmutableEffectChangeObject change,
                                                                                   int strength,
                                                                                   List<ContinuousInstance> activeContinuous,
                                                                                   Predicate<ZoneInstance> zoneFilter,
                                                                                   Predicate<CardInstance> cardFilter,
                                                                                   Predicate<LivingObject> usedFilter) {
        return getUsedOrWithMaterialPlacementChoice(controller, availableTargets, change, strength, activeContinuous,
            zoneFilter, cardFilter, usedFilter, m -> 0, l -> l);
    }

    /** @return the placement choice(s) a commander chooses that can place cards without using OR uses cards from the given availableTargets, following other params. */
    private List<Chooseable.GameChoiceChange> getUsedOrWithMaterialPlacementChoice(Controller controller,
                                                                                   List<? extends LivingObject> availableTargets,
                                                                                   ImmutableEffectChangeObject change,
                                                                                   int strength,
                                                                                   List<ContinuousInstance> activeContinuous,
                                                                                   Predicate<ZoneInstance> zoneFilter,
                                                                                   Predicate<CardInstance> cardFilter,
                                                                                   Predicate<LivingObject> usedFilter,
                                                                                   Function<LivingObject, Integer> materialReduction,
                                                                                   Function<Integer, Integer> materialLimit) {
        final List<? extends LivingObject> usedThings = getUsableList(change.getTypeInstance(), change.getUser(), activeContinuous);

        // Sets "Being Used By" for each usedCard first
        // This is unset by resolveAfterEffect.
        for (LivingObject beingUsed : usedThings) {
            final List<Integer> alreadyBeingUsedBy = new ArrayList<>(beingUsed.getUsedByEffectID()); // List of card's current "Used By"
            alreadyBeingUsedBy.add(change.getEffectID()); // Adds this change's "Used By"
            beingUsed.setUsedByEffectID(alreadyBeingUsedBy);
        }

        final List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
        setSinglePlacementChoice(choices, controller, ensureMatches(CardInstance.class, availableTargets), usedThings, change, strength,
            true, null, activeContinuous, zoneFilter, cardFilter, usedFilter, materialReduction, materialLimit);
        return choices;
    }

    /** @return the placement choice(s) a commander chooses that uses cards from the given availableTargets, without changing the material cost, following other params. */
    private List<Chooseable.GameChoiceChange> getUsedPlacementChoice(Controller controller,
                                                                     List<? extends LivingObject> availableTargets,
                                                                     ImmutableEffectChangeObject change,
                                                                     int strength,
                                                                     List<ContinuousInstance> activeContinuous,
                                                                     Predicate<ZoneInstance> zoneFilter,
                                                                     Predicate<CardInstance> cardFilter,
                                                                     Predicate<LivingObject> usedFilter) {
        return getUsedPlacementChoice(controller, availableTargets, change, strength, activeContinuous,
            zoneFilter, cardFilter, usedFilter, m -> 0, l -> l);
    }

    /** @return the placement choice(s) a commander chooses that uses cards from the given availableTargets, following other params. */
    private List<Chooseable.GameChoiceChange> getUsedPlacementChoice(Controller controller,
                                                                     List<? extends LivingObject> availableTargets,
                                                                     ImmutableEffectChangeObject change,
                                                                     int strength,
                                                                     List<ContinuousInstance> activeContinuous,
                                                                     Predicate<ZoneInstance> zoneFilter,
                                                                     Predicate<CardInstance> cardFilter,
                                                                     Predicate<LivingObject> usedFilter,
                                                                     Function<LivingObject, Integer> materialReduction,
                                                                     Function<Integer, Integer> materialLimit) {
        final List<? extends LivingObject> usedThings = getUsableList(change.getTypeInstance(), change.getUser(), activeContinuous);

        // Sets "Being Used By" for each usedCard first
        // This is unset by resolveAfterEffect.
        for (LivingObject beingUsed : usedThings) {
            final List<Integer> alreadyBeingUsedBy = new ArrayList<>(beingUsed.getUsedByEffectID()); // List of card's current "Used By"
            alreadyBeingUsedBy.add(change.getEffectID()); // Adds this change's "Used By"
            beingUsed.setUsedByEffectID(alreadyBeingUsedBy);
        }

        final List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
        setSinglePlacementChoice(choices, controller, ensureMatches(CardInstance.class, availableTargets), usedThings, change, strength,
            true, true, activeContinuous, zoneFilter, cardFilter, usedFilter, materialReduction, materialLimit);
        return choices;
    }

    /** @return the placement choice(s) a commander chooses from the given availableTargets, without any material change or used cards, following other params. */
    private List<Chooseable.GameChoiceChange> getPlacementChoice(Controller controller,
                                                                 List<? extends LivingObject> availableTargets,
                                                                 ImmutableEffectChangeObject change,
                                                                 int strength,
                                                                 boolean payingCost,
                                                                 List<ContinuousInstance> activeContinuous,
                                                                 Predicate<ZoneInstance> zoneFilter,
                                                                 Predicate<CardInstance> cardFilter) {
        return getPlacementChoice(controller, availableTargets, change, strength, payingCost, activeContinuous,
            zoneFilter, cardFilter, m -> 0, l -> l);
    }

    /** @return the placement choice(s) a commander chooses from the given availableTargets, without any using cards, following other params. */
    private List<Chooseable.GameChoiceChange> getPlacementChoice(Controller controller,
                                                                 List<? extends LivingObject> availableTargets,
                                                                 ImmutableEffectChangeObject change,
                                                                 int strength,
                                                                 boolean payingCost,
                                                                 List<ContinuousInstance> activeContinuous,
                                                                 Predicate<ZoneInstance> zoneFilter,
                                                                 Predicate<CardInstance> cardFilter,
                                                                 Function<LivingObject, Integer> materialReduction,
                                                                 Function<Integer, Integer> materialLimit) {
        List<Chooseable.GameChoiceChange> choices = new ArrayList<>();
        setSinglePlacementChoice(choices, controller, ensureMatches(CardInstance.class, availableTargets),
            List.of(), change, strength, payingCost, false, activeContinuous,
            zoneFilter,
            cardFilter,
            u -> true,
            materialReduction,
            materialLimit);
        return choices;
    }

    /**
     * Standardizes placement choices. Adds to the given placements List the placement choices made.
     * "Used By" must be set before using this function, if placing cards that use cards.
     * Leaves placements empty if there aren't enough legal placements.
     * @param strength the number of cards to be placed
     * @param payingCost whether the card must use its material cost
     * @param usingPlacement whether the placement is allowed to use cards, null if it could or could not use cards
     * @param zoneFilter which zones the placement change could place the card
     * @param cardFilter which cards could be placed by the change
     * @param usedFilter which cards can be used by the change (usually in a specific pile)
     * @param materialReduction how much the material of a specific placement is changed by (increased or reduced, added to baseMaterial)
     * @param materialLimit applied after materialReduction, usually to limit the minimum of materialReduction. Can also multiply.
     */
    private void setSinglePlacementChoice(List<Chooseable.GameChoiceChange> placements,
                                          Controller controller,
                                          List<CardInstance> availableTargets,
                                          List<? extends LivingObject> usedThings,
                                          ImmutableEffectChangeObject change,
                                          int strength,
                                          boolean payingCost,
                                          Boolean usingPlacement,
                                          List<ContinuousInstance> activeContinuous,
                                          Predicate<ZoneInstance> zoneFilter,
                                          Predicate<CardInstance> cardFilter,
                                          Predicate<LivingObject> usedFilter,
                                          Function<LivingObject, Integer> materialReduction,
                                          Function<Integer, Integer> materialLimit) {
        final List<ZoneInstance> zonesToPlace = getPlacementZones(change, activeContinuous)
            .stream().filter(zoneFilter).toList();
        final CommanderInstance placingCommander = state.getCommander(change.getUser().getUser());
        int totalMaterialPaid = 0;
        // If there's only 1 thing to place, then add every option to the list so the player can go back on their choice.
        if (strength == 1) {
            placements.addAll(addSinglePlacement(placements, controller,
                availableTargets, usedThings, change, payingCost, usingPlacement,
                totalMaterialPaid, activeContinuous, zonesToPlace, placingCommander, cardFilter, usedFilter,
                materialReduction, materialLimit)
                .stream().filter(g -> switch (g.change().getTypeInstance()) {
                    // Filter shroud/faceup based on the type of the detail
                    case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceShrouded ->
                        g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                    case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceFaceUp ->
                        !g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                    default -> true;
                }).toList());
        }
        // Otherwise, must get each player choice sequentially, since they can't pay more material than they have.
        // For the number of things to be placed
        else for (int i = 0; i < strength; i++) {
            final List<Chooseable.GameChoiceChange> options = addSinglePlacement(placements, controller,
                availableTargets, usedThings, change, payingCost, usingPlacement,
                totalMaterialPaid, activeContinuous, zonesToPlace, placingCommander, cardFilter, usedFilter,
                materialReduction, materialLimit)
                .stream().filter(g -> switch (g.change().getTypeInstance()) {
                    // Filter shroud/faceup based on the type of the detail
                    case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceShrouded ->
                        g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                    case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceFaceUp ->
                        !g.info().as(ChangeInfo.Placement.class).orElseThrow().shrouded();
                    default -> true;
                }).toList();
            // If it can't place as many cards as it must, then none are placed (CR12.4.5).
            if (options.isEmpty()) {
                placements.clear();
                return;
            }
            Chooseable.GameChoiceChange choice = getPlayerChangeChoice(controller, List.of(options)).getFirst();
            placements.add(choice);
            ChangeInfo.Placement info = choice.info().as(ChangeInfo.Placement.class).orElseThrow();
            totalMaterialPaid += info.actualMaterial() + info.materialIncrease();
        }
    }

    /** Helper function for setSinglePlacementChoice.
     * @apiNote Do not use directly (use {@link Engine#setSinglePlacementChoice}) unless you need control over strength.
     * @return Every choice for one placement.
     */
    private List<Chooseable.GameChoiceChange> addSinglePlacement(List<Chooseable.GameChoiceChange> previousPlacements,
                                                                 Controller controller,
                                                                 List<CardInstance> availableTargets,
                                                                 List<? extends LivingObject> usedThings,
                                                                 ImmutableEffectChangeObject change,
                                                                 boolean payingCost,
                                                                 Boolean usingPlacement,
                                                                 int previousMaterialPaid,
                                                                 List<ContinuousInstance> activeContinuous,
                                                                 List<ZoneInstance> zonesToPlace,
                                                                 CommanderInstance payingCommander,
                                                                 Predicate<CardInstance> cardFilter,
                                                                 Predicate<LivingObject> usedFilter,
                                                                 Function<LivingObject, Integer> materialFunction,
                                                                 Function<Integer, Integer> materialLimit) {
        List<LivingObject> testing = livingObjects;
        final List<Chooseable.GameChoiceChange> onePlacement = new ArrayList<>();
        // For every card that can be placed
        for (CardInstance card : availableTargets.stream() // Matches cardFilter, cannot have been selected for placement before, and placement conditions met
            .filter(c -> cardFilter.test(c) && previousPlacements.stream()
                .noneMatch(g -> g.info().as(LivingObject.class)
                    .map(LivingObject::getInstanceID).orElse(0) == c.getInstanceID())
                && (!payingCost || isPlaceCostLegal(c, m -> materialLimit.apply(m + materialFunction.apply(c)),
                    activeContinuous, testing, change.getEffectID()))).toList()) {

            final VariableGameNum baseMaterial = getMaterialPaymentNum(card, activeContinuous);
            // If the placement can be face up
            final boolean canBeFaceUp = isMatchingTargetType(card, TargetType.CanBePlacedFaceUp,
                change.getUser(), change, activeContinuous, state.justHappened);
            // If the card has a legal unshroud and is shroudable
            final boolean canBeShrouded = isMatchingTargetType(card, TargetType.ShroudableCardsWithPossibleLegalUnshroud,
                change.getUser(), change, activeContinuous, state.justHappened);
            // For every zone it can be placed
            for (ZoneInstance zone : getPlaceableZones(card, zonesToPlace, activeContinuous)) {
                final int baseMaterialNum = payingCost ? baseMaterial == null ? 0 : baseMaterial // 0 if not paying cost or baseMaterial = null
                    .getValue(this, controller, change, zone, activeContinuous) // GetValue targets the zone the card will be placed on.
                    : 0;
                final int actualMaterialNum = materialLimit.apply(baseMaterialNum + materialFunction.apply(card));

                // Adds possible face up and shrouded choices.
                BiConsumer<Integer, List<? extends LivingObject>> setChoices = (materialIncrease, used) -> {
                    Function<Boolean, Chooseable.GameChoiceChange> placement =
                        shrouded -> new Chooseable.GameChoiceChange(
                            change,
                            ChangeInfo.Placement(
                                card, // card to be placed
                                zone, // Zone to place on
                                baseMaterialNum, // Base material cost of the card, 0 if the card doesn't have a base material cost
                                actualMaterialNum, // Actual material cost paid
                                materialIncrease, // Total material cost increase based on cards used
                                shrouded, // Whether the card is shrouded
                                used // All used things
                            )
                        );

                    if (canBeFaceUp) onePlacement.add(placement.apply(false));
                    if (canBeShrouded) onePlacement.add(placement.apply(true));
                };

                // If cards are used to place the card
                if (payingCost && (usingPlacement == null ? isPlacedUsingCards(card) : usingPlacement)) {
                    // For every combination of used cards that match the filter and match the card's material cost
                    for (List<? extends LivingObject> usableThings : getUsedMaterialCombinations(change,
                        usedThings.stream().filter(usedFilter).toList(), zone, card, activeContinuous)) {

                        final VariableGameNum materialPerUsed = getMaterialPaymentNum(card, activeContinuous);
                        final int materialMulti = materialPerUsed == null ?
                            0 : materialPerUsed.getValue(this, toController(card.getUser()), change, activeContinuous);
                        final int materialIncrease = usableThings.size() * materialMulti;
                        // If the number of used cards doesn't cost too much material to let the card be placed
                        if (isMaterialPayable(previousMaterialPaid + actualMaterialNum + materialIncrease, payingCommander, change, activeContinuous)) {
                            // Add placement with the used
                            setChoices.accept(materialIncrease, usableThings);
                        }
                    }
                }
                // If no cards are used to place the card
                else {
                    // If the card being placed wouldn't exceed the placement material doesn't cost too much material to let the card be placed
                    if (isMaterialPayable(previousMaterialPaid + actualMaterialNum, payingCommander, change, activeContinuous)) {
                        // Add placement with nothing used
                        setChoices.accept(0, List.of());
                    }
                }
            }
        }
        return onePlacement;
    }

    /// @return Abbreviation for getUsedCombinations that requires the material cost of cards to add up to the given card's material cost.
    private List<List<? extends LivingObject>> getUsedMaterialCombinations(ImmutableEffectChangeObject change,
                                                                           List<? extends LivingObject> usedThings,
                                                                           ZoneInstance toPlaceOn,
                                                                           CardInstance toPlace,
                                                                           List<ContinuousInstance> activeContinuous) {
        return getUsedCombinations(
            usedThings, toPlaceOn.getInstancePosition(),
            getMaterialPlaceCost(toPlace, activeContinuous).getValue(this, toController(toPlace.getUser()), change, toPlace, activeContinuous),
            z -> getMaterialPlaceCost(z, activeContinuous).getValue(this, toController(z.getUser()), change, change.getUser(), activeContinuous)
        );
    }

    /**
     * @return Every unique combination that can be made of the given list of LivingObject whose {@code usedCheck} value adds to the given {@code to}.
     */
    private List<List<? extends LivingObject>> getUsedCombinations(List<? extends LivingObject> usable,
                                                                   Position placementPosition,
                                                                   int to,
                                                                   Function<LivingObject, Integer> usedCheck) {
        List<List<? extends LivingObject>> result = new ArrayList<>();
        final List<CardInstance> placementBlockingCards = state.field.getZoneAt(placementPosition)
            .getCards().stream().filter(CardInstance::fieldOccupation).toList();
        final int n = usable.size();
        if (n == 0) return result;
        // Check, first, if everything in usable can just be used.
        if (placementBlockingCards.isEmpty() || new HashSet<LivingObject>(usable).containsAll(placementBlockingCards)) {
            int totalValue = 0;
            for (LivingObject used : usable) {
                totalValue += usedCheck.apply(used);
                if (totalValue > to) break;
            }
            if (totalValue == to) return List.of(usable);
        }

        int[] c = new int[n];
        int k = 0;

        while (k < n) {
            if (c[k] < k) {
                int swapIndex = k % 2 == 0 ? 0 : c[k];

                Collections.swap(usable, swapIndex, k);

                // Combination must contain every card in the position to place
                if (placementBlockingCards.isEmpty() || new HashSet<LivingObject>(usable).containsAll(placementBlockingCards)) {
                    // Combination must add exactly to material needed
                    int totalValue = 0;
                    for (int i = 0; i < n; i++) {
                        totalValue += usedCheck.apply(usable.get(i));
                        if (totalValue > to) break;
                    }
                    // Add it if so
                    if (totalValue == to) result.add(usable);
                }
                c[k]++;
                k = 0; // Reset k to generate new permutations
            } else {
                // Reset counter and move to next index
                c[k] = 0;
                k++;
            }
        }

        return result;
    }

    /**
     * For effects whose targets do not change, but whose info for them does. Usually declarations.
     * @param targets Are the targets for every returned choice.
     * @param numOfSelections The number of times the info list is duplicated, getting the number of choices.
     * @param max The maximum number of things that the info function is used on.
     * @param info Applied for 0 <= n < max for all n to get the info that changes.
     * @param unique When {@code false}, for numOfSelections higher than 1, multiple of the same declaration can be selected.
     * @return the choices, or an empty list if max is 0.
     */
    private List<List<Chooseable.GameChoiceChange>> getInfoForTargets(ImmutableEffectChangeObject change,
                                                                      List<? extends LivingObject> targets,
                                                                      int numOfSelections,
                                                                      int max,
                                                                      boolean unique,
                                                                      Function<Integer, ChangeInfo> info) {
        if (numOfSelections == 0 || max == 0) return List.of();
        final Supplier<List<Chooseable.GameChoiceChange>> options = () -> {
            List<Chooseable.GameChoiceChange> choices = new ArrayList<>(max);
            for (int i = 0; i < max; i++) {
                choices.add(new Chooseable.GameChoiceChange(change, ChangeInfo.OnTargets(targets, info.apply(i))));
            }
            return choices;
        };
        final List<List<Chooseable.GameChoiceChange>> choices = new ArrayList<>(numOfSelections);
        if (unique) {
            // If unique make 1 shared list
            final List<Chooseable.GameChoiceChange> shared = options.get();
            for (int i = 0; i < numOfSelections; i++) choices.add(shared);
        } // Otherwise make a new choice for each, so that multiple of the same can be selected.
        else for (int i = 0; i < numOfSelections; i++) choices.add(options.get());
        return choices;
    }

    /**
     * For effects whose strength is the number of things chosen. Makes {@code targets.size()} choices for each list, with one target each.
     * @param numOfTargets The size of the returned {@code List<List<Chooseable.GameChoiceChange>>}. The first list is duplicated for amount greater than 1.
     * @param unique When {@code true}, every different choice list is given the same option objects, so the controller doesn't allow
     *               the same target to be chosen twice. Otherwise, each choice gets its own options, so it can.
     * @param resolutionInfo Added to each GameChoiceChange, based on its target.
     *                       Should add ChangeInfo.FailedUse if the targets are somehow not allowed after the filter.
     * @return the choices, or an empty list if there aren't enough targets.
     */
    private <T extends LivingObject> List<List<Chooseable.GameChoiceChange>> getChoicePerTarget(ImmutableEffectChangeObject change,
                                                                       int numOfTargets,
                                                                       List<T> targets,
                                                                       boolean unique,
                                                                       Function<T, ChangeInfo> resolutionInfo) {
        if (numOfTargets <= 0 || targets.isEmpty() || (unique && targets.size() < numOfTargets)) return List.of();
        final Supplier<List<Chooseable.GameChoiceChange>> options = () -> targets.stream()
            .map(target -> new Chooseable.GameChoiceChange(change, resolutionInfo.apply(target)))
            .filter(g -> !g.info().has(ChangeInfo.FailedUse.class))
            .toList();
        final List<List<Chooseable.GameChoiceChange>> choices = new ArrayList<>(numOfTargets);
        if (unique) {
            // If unique make 1 shared list
            final List<Chooseable.GameChoiceChange> shared = options.get();
            for (int i = 0; i < numOfTargets; i++) choices.add(shared);
        } // Otherwise make a new choice for each, so that multiple of the same can be selected.
        else for (int i = 0; i < numOfTargets; i++) choices.add(options.get());
        return choices;
    }

    /// Abbreviation for {@link Engine#getUniqueSelectionChoiceOfChoices(ImmutableEffectChangeObject, int, List, Function, Predicate)}
    /// that only requires distinct elements per list and doesn't filter further.
    private <T extends LivingObject> List<List<Chooseable.GameChoiceChange>> getUniqueSelectionChoiceOfChoices(ImmutableEffectChangeObject change,
                                                                                      int numOfTargets,
                                                                                      List<? extends T> targets,
                                                                                      Function<List<? extends T>, ChangeInfo> resolutionInfo) {
        return getSelectionChoiceOfChoices(change, numOfTargets, targets, resolutionInfo,
            l -> l.stream().distinct().toList().equals(l));
    }

    /// <p> Abbreviation for {@link Engine#getSelectionChoiceOfChoices(ImmutableEffectChangeObject, int, List, Function, Predicate)}
    /// that doesn't allow multiple of the same target to be selected, in addition to the given Predicate.
    private <T extends LivingObject> List<List<Chooseable.GameChoiceChange>> getUniqueSelectionChoiceOfChoices(ImmutableEffectChangeObject change,
                                                                                      int numOfTargets,
                                                                                      List<? extends T> targets,
                                                                                      Function<List<? extends T>, ChangeInfo> resolutionInfo,
                                                                                      Predicate<List<? extends T>> filter) {
        return getSelectionChoiceOfChoices(change, numOfTargets, targets, resolutionInfo,
            l -> l.stream().distinct().toList().equals(l) && filter.test(l));
    }

    /**
     * For effects whose strength determines the number of targets that can be selected, and whose targets have to
     * be checked together. (e.g. each target must be adjacent to the first)
     * @param numOfTargets number of targets in each combination.
     * @param filter determines which combinations of targets can be selected by the player.
     * @param resolutionInfo info added to the GameChoiceChange, based on every target which matches the filter.
     *                       Should add ChangeInfo.FailedUse if the targets are somehow not allowed after the filter.
     * @return A list of size 1, whose options are every combination of targets, or an empty list if there are none.
     */
    private <T extends LivingObject> List<List<Chooseable.GameChoiceChange>> getSelectionChoiceOfChoices(ImmutableEffectChangeObject change,
                                                                                int numOfTargets,
                                                                                List<? extends T> targets,
                                                                                Function<List<? extends T>, ChangeInfo> resolutionInfo,
                                                                                Predicate<List<? extends T>> filter) {
        // Generate every choice of n targets, filtered by the filter.
        // This returns multiple copies of the same thing, if not filtered for.
        List<List<? extends T>> choices =
            getNInList(targets, numOfTargets, filter);
        // Turn each choice into GameChoiceChange
        List<Chooseable.GameChoiceChange> selections = new ArrayList<>();
        for (List<? extends T> options : choices) {
            ChangeInfo info = resolutionInfo.apply(options);
            if (!info.has(ChangeInfo.FailedUse.class))
                selections.add(new Chooseable.GameChoiceChange(change, info));
        }
        return selections.isEmpty() ? List.of() : List.of(selections);
    }

    /* --- TargetType Resolution Functions --- */
    /** Abbreviation to find zones specifically. */
    private List<ZoneInstance> getZoneChoices(ImmutableEffectStipulationObject usingEffect, List<ContinuousInstance> activeConstantContinuous,
                                              List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(ZoneInstance.class, state.getZones(), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /**
     * @return The zones a placing change lets cards be placed on. A change that targets zones (e.g. "place a card on target zone")
     * limits them to those, while one that only targets the cards to place (like the commander's opportunity) allows every zone.
     * Either way, each card's own selfPlacementEffect then decides where it can go (see {@link #getPlaceableZones}).
     */
    private List<ZoneInstance> getPlacementZones(ImmutableEffectStipulationObject placingChange, List<ContinuousInstance> activeContinuous) {
        final boolean targetsZones = placingChange.getTargetInstance().stream()
            .anyMatch(t -> ZoneInstance.class.isAssignableFrom(t.getLivingType()));
        return targetsZones ? getZoneChoices(placingChange, activeContinuous, state.justHappened) : state.getZones();
    }

    /** Abbreviation to find zones specifically. */
    private List<ZoneInstance> getZoneChoices(ImmutableEffectStipulationObject usingEffect, List<? extends LivingObject> targets,
                                              List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(ZoneInstance.class, ensureMatches(ZoneInstance.class, targets), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Abbreviation to find commanders specifically. */
    private List<CommanderInstance> getCommanderChoices(ImmutableEffectStipulationObject usingEffect, List<ContinuousInstance> activeConstantContinuous,
                                                        List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(CommanderInstance.class, state.getCommanders(), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Abbreviation to find commanders specifically. */
    private List<CommanderInstance> getCommanderChoices(EffectStipulationObject usingEffect, List<? extends LivingObject> targets,
                                                        List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(CommanderInstance.class, ensureMatches(CommanderInstance.class, targets), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Abbreviation to find cards specifically. */
    private List<CardInstance> getCardChoices(ImmutableEffectStipulationObject usingEffect, List<ContinuousInstance> activeConstantContinuous,
                                              List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(CardInstance.class, state.getCards(), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Abbreviation to find cards specifically. */
    private List<CardInstance> getCardChoices(ImmutableEffectStipulationObject usingEffect, List<? extends LivingObject> targets,
                                              List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(CardInstance.class, ensureMatches(CardInstance.class, targets), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Finds every LivingObject that matches the target. */
    private List<LivingObject> getLivingChoices(ImmutableEffectStipulationObject usingEffect, List<ContinuousInstance> activeConstantContinuous,
                                                List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(LivingObject.class, livingObjects, usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Finds every LivingObject that matches the target. */
    private List<LivingObject> getLivingChoices(ImmutableEffectStipulationObject usingEffect, List<? extends LivingObject> targets,
                                                List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(LivingObject.class, ensureMatches(LivingObject.class, targets), usingEffect, activeConstantContinuous, lastSimultaneous);
    }

    /** Finds every LivingObject that matches the target. {@code checkingForEffectLegality} is explained in {@link #findChoicesFromList}. */
    private List<LivingObject> getLivingChoices(ImmutableEffectStipulationObject usingEffect, List<? extends LivingObject> targets,
                                                List<ContinuousInstance> activeConstantContinuous, List<List<GameEvent>> lastSimultaneous,
                                                boolean checkingForEffectLegality) {
        return findChoicesFromList(LivingObject.class, ensureMatches(LivingObject.class, targets), usingEffect.getTargetInstance(),
            usingEffect.getUser(), usingEffect.getUser(), usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality);
    }

    /**
     * @return Everything {@code user} could be targeting once {@code usingEffect} resolves: every choice of every Target change before it
     * in its Effect. If there are none, then what the user is already targeting.
     */
    private List<LivingObject> getPossiblePreviousTargets(LivingObject user, ImmutableEffectStipulationObject usingEffect,
                                                          List<LivingObject> wantedTargets, List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        final EffectInstance effect = usingEffect.getEffectFrom();
        final EffectChangeInstance changeFrom = usingEffect.getEffectChangeFrom();
        // A condition on the Effect itself is checked before anything is targeted.
        if (effect == null || changeFrom == null) return getWhatThisTargets(user);
        final List<? extends ImmutableEffectChangeObject> targetChanges = Stream.of(effect.getInstanceCost(), effect.getInstanceEffectChanges())
            .flatMap(List::stream)
            .takeWhile(c -> c.getEffectID() != changeFrom.getEffectID()) // Only the changes before it, which also stops this from recurring forever
            .filter(c -> c.getTypeInstance().getSimultType() == SimultType.Target)
            .toList();
        if (targetChanges.isEmpty()) return getWhatThisTargets(user);

        return getAllPossibleTargets(targetChanges, wantedTargets, activeContinuous, lastSimultaneous);
    }

    /// @return Everything that matches the given target types, rather than the ones of {@code usingEffect}.
    private List<LivingObject> getLivingChoicesOf(List<TargetType> targetTypes, ImmutableEffectStipulationObject usingEffect,
                                                  List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(LivingObject.class, livingObjects, targetTypes, usingEffect.getUser(), usingEffect.getUser(),
            usingEffect, activeContinuous, lastSimultaneous, false);
    }

    /// @return Every zone {@code user} could have declared once {@code usingEffect} resolves, by the changes before it in its Effect.
    /// If there are none, then what the user has already declared. Like {@link #getPossiblePreviousTargets}, but for declared zones.
    private Collection<ZoneInstance> getPossibleDeclaredZones(LivingObject user, ImmutableEffectStipulationObject usingEffect) {
        final EffectInstance effect = usingEffect.getEffectFrom();
        final EffectChangeInstance changeFrom = usingEffect.getEffectChangeFrom();
        if (effect == null || changeFrom == null) return user.getDeclaredZones();
        final List<EffectChangeType> declares = Stream.of(effect.getInstanceCost(), effect.getInstanceEffectChanges())
            .flatMap(List::stream)
            .takeWhile(c -> c.getEffectID() != changeFrom.getEffectID())
            .map(EffectChangeInstance::getTypeInstance)
            .filter(t -> switch (t) {
                case DeclareLane, DeclareThisLane, DeclareFile, DeclareThisFile -> true;
                default -> false;
            }).toList();
        if (declares.isEmpty()) return user.getDeclaredZones();

        final Set<ZoneInstance> zones = new HashSet<>();
        for (EffectChangeType declare : declares) {
            final Position position = user.getInstancePosition();
            switch (declare) {
                case DeclareThisLane -> { if (!position.isOffField()) zones.addAll(state.field.getLane(position.getLane())); }
                case DeclareThisFile -> { if (!position.isOffField()) zones.addAll(state.field.getFile(position.getFile())); }
                default -> zones.addAll(state.getZones()); // Any lane or file could be declared
            }
        }
        return zones;
    }

    private List<LivingObject> getAllPossibleTargets(List<? extends ImmutableEffectChangeObject> targetChanges, List<LivingObject> wantedTargets,
                                                     List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        // Targets on the field are by position, and everything else is the specific thing (see TargetInstance)
        final Set<Position> positions = new HashSet<>();
        final Set<Integer> instanceIDs = new HashSet<>();
        for (ImmutableEffectChangeObject change : targetChanges) {
            Map.Entry<Set<Position>, Set<Integer>> result = getPossibleTarget(change, wantedTargets, activeContinuous, lastSimultaneous);
            positions.addAll(result.getKey());
            instanceIDs.addAll(result.getValue());
        }
        return wantedTargets.stream().filter(l -> positions.contains(l.getInstancePosition()) || instanceIDs.contains(l.getInstanceID())).toList();
    }

    /// Returns a List which contains Positions and InstanceID (depending whether it's on on/off field target) for the given target change.
    private Map.Entry<Set<Position>, Set<Integer>> getPossibleTarget(ImmutableEffectChangeObject targetChange, List<LivingObject> wantedTargets,
                                                                     List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        if (targetChange.getTypeInstance().getSimultType() != SimultType.Target)
            throw new IllegalArgumentException("Attempted to find possible targets of non-target change " + targetChange);
        final Set<Position> positions = new HashSet<>();
        final Set<Integer> instanceIDs = new HashSet<>();
        for (LivingObject choice : getLivingChoices(targetChange, wantedTargets, activeContinuous, lastSimultaneous, true)) {
            if (!isTargetable(choice, activeContinuous)) continue;
            if (choice.location().isFieldOrCommander()) positions.add(choice.getInstancePosition());
            else instanceIDs.add(choice.getInstanceID());
        }
        return Map.entry(positions, instanceIDs);
    }

    /** @return Every LivingObject {@code check} is targeting. Can return multiple of the same object if the same thing is targeted multiple times. */
    private List<LivingObject> getWhatThisTargets(LivingObject check) {
        if (check.getTarget().isEmpty()) return List.of();
        List<LivingObject> found = new ArrayList<>();
        for (LivingObject object : livingObjects) {
            check.getTarget().stream().filter(t -> t.isTarget(object)).forEach(t -> found.add(object));
        }
        return found;
    }

    /** @return whether {@code check} is targeted by the given type. */
    public boolean isTargetedBy(LivingObject check,
                                 List<TargetType> targetTypes,
                                 LivingObject user,
                                 ImmutableEffectStipulationObject usingEffect,
                                 List<ContinuousInstance> activeContinuous,
                                 List<List<GameEvent>> lastSimultaneous,
                                 boolean checkingForEffectLegality) {
        return !findChoicesFromList(LivingObject.class, List.of(check), targetTypes, user, user,
            usingEffect, activeContinuous, lastSimultaneous, checkingForEffectLegality).isEmpty();
    }

    /** @return whether {@code check} is targeted by the given type. */
    public boolean isTargetedBy(LivingObject check,
                                 TargetType targetType,
                                 LivingObject user,
                                 ImmutableEffectStipulationObject usingEffect,
                                 List<ContinuousInstance> activeContinuous,
                                 List<List<GameEvent>> lastSimultaneous) {
        return isTargetedBy(check, List.of(targetType), user, usingEffect, activeContinuous, lastSimultaneous, false);
    }

    /** @return whether {@code check} is targeted by the given effectStipulation. */
    public boolean isTargetedBy(LivingObject check,
                                 TargetType targetType,
                                 ImmutableEffectStipulationObject usingEffect,
                                 List<ContinuousInstance> activeContinuous,
                                 List<List<GameEvent>> lastSimultaneous) {
        return isTargetedBy(check, List.of(targetType), usingEffect.getUser(), usingEffect, activeContinuous, lastSimultaneous, false);
    }

    /** @return whether {@code check} is targeted by the given effectStipulation. */
    public boolean isTargetedBy(LivingObject check,
                                 ImmutableEffectStipulationObject usingEffect,
                                 List<ContinuousInstance> activeContinuous,
                                 List<List<GameEvent>> lastSimultaneous) {
        return isTargetedBy(check, usingEffect.getTargetInstance(), usingEffect.getUser(), usingEffect, activeContinuous, lastSimultaneous, false);
    }

    /// @return {@code true} if {@code check} is a target of the given TargetType.
    private boolean isMatchingTargetType(LivingObject check, TargetType targetTypes, LivingObject user, ImmutableEffectStipulationObject change,
                                      List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        return isMatchingTargetType(check, List.of(targetTypes), user, change, activeContinuous, lastSimultaneous);
    }

    /// @return {@code true} if {@code check} is a target of every given TargetType.
    private boolean isMatchingTargetType(LivingObject check, List<TargetType> targetTypes, LivingObject user, ImmutableEffectStipulationObject change,
                                      List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        return !findChoicesFromList(LivingObject.class, List.of(check), targetTypes, user, change, activeContinuous, lastSimultaneous).isEmpty();
    }

    /** Abbreviation for findChoicesFromList that uses the TargetTypes from the usingEffect.
     * Should almost always be used in preference to findChoiceFromList with arbitrary TargetTypes and User,
     * unless the change specifically needs some TargetType. */
    private <T extends LivingObject> List<T> findChoicesFromList(Class<T> type,
                                                                 List<T> list,
                                                                 ImmutableEffectStipulationObject usingEffect,
                                                                 List<ContinuousInstance> activeConstantContinuous,
                                                                 List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(type, list, usingEffect.getTargetInstance(), usingEffect.getUser(), usingEffect, activeConstantContinuous, lastSimultaneous);
    }
    /**
     * Finds every available living thing (card, commander, or zonePlacedOn) that fits the
     * described target, for the information provided by the usingEffect.
     */
    private <T extends LivingObject> List<T> findChoicesFromList(Class<T> type,
                                                                 List<T> list,
                                                                 List<TargetType> targetTypes,
                                                                 LivingObject user,
                                                                 ImmutableEffectStipulationObject usingEffect,
                                                                 List<ContinuousInstance> activeConstantContinuous,
                                                                 List<List<GameEvent>> lastSimultaneous) {
        return findChoicesFromList(type, list, targetTypes, user, user, usingEffect, activeConstantContinuous, lastSimultaneous, false);
    }

    /**
     * Finds every available living thing (card, commander, or zonePlacedOn) that fits the
     * described target, for the information provided by the usingEffect.
     * @param originalUser Only used for SelfThroughTargetHas.
     * @param checkingForEffectLegality When true, {@code Target} is everything the usingEffect's user could target with the Target changes
     *                                  before it (see {@link #getPossiblePreviousTargets}), since they haven't been targeted yet.
     */
    private <T extends LivingObject> List<T> findChoicesFromList(Class<T> type,
                                                                 List<T> list,
                                                                 List<TargetType> targetTypes,
                                                                 LivingObject user,
                                                                 LivingObject originalUser,
                                                                 ImmutableEffectStipulationObject usingEffect,
                                                                 List<ContinuousInstance> activeConstantContinuous,
                                                                 List<List<GameEvent>> lastSimultaneous,
                                                                 boolean checkingForEffectLegality) {
        if (targetTypes == null || targetTypes.contains(TargetType.Gamestate)) return List.of();
        if (targetTypes.isEmpty()) return list;
        // A FromTarget's user isn't the one using the effect, so what it already targets is always used.
        final Supplier<List<LivingObject>> targets = () -> checkingForEffectLegality && usingEffect != null && user.equals(usingEffect.getUser())
            ? getPossiblePreviousTargets(user, usingEffect, livingObjects, activeConstantContinuous, lastSimultaneous)
            : getWhatThisTargets(user);

        int i = 0;
        final List<T> availableChoices = switch(targetTypes.getFirst()) {
            // These are checked first and/or used by themselves, which lets the list be set to it.
            case Self, OriginalSelf, All, OwningCommander, UsingCommander, OpponentCommander, Target, ReplacementUser -> {
                i++;
                yield ensureMatches(type, switch (targetTypes.getFirst()) {
                    case Self -> List.of(user);
                    case OriginalSelf -> List.of(originalUser);
                    case All -> list;
                    case OwningCommander -> List.of(state.getCommander(user.getOwnerInstance()));
                    case UsingCommander -> List.of(state.getCommander(user.getUser()));
                    case OpponentCommander -> List.of(state.getCommander(user.getUser().opponentOf()));
                    case Target -> targets.get();
                    case ReplacementUser -> List.of(state.getEffectChange(usingEffect.getAddedBy()).getUser());
                    default -> throw new IllegalArgumentException("How did we get here?");
                }).stream().filter(candidate -> targetTypes.getFirst().getLivingType().isInstance(candidate))
                    .collect(Collectors.toCollection(ArrayList::new)); // Must be mutable, since the rest of the target types remove from it
            }
            default -> new ArrayList<>(list);
        };

        // Pattern target check, which are always at the beginning of the list.
        // The pattern is from the position of the user, which isn't always the user of the effect (e.g. FromTarget uses each "from").
        if (targetTypes.stream().anyMatch(TargetType::isPatternTarget)) {
            // There's no pattern from something that isn't on the field.
            if (user.getInstancePosition().getBoardLocation() != BoardLocation.FIELD) return new ArrayList<>();
            final List<TargetType> patternTarget = new ArrayList<>(6); // usually actions don't have more than 6 params
            while (i < targetTypes.size() && TargetType.isPatternTarget(targetTypes.get(i))) {
                patternTarget.add(targetTypes.get(i));
                i++;
            }
            // convert to a list of position based on the user's position
            final List<Position> targetPositions = new ArrayList<Position>(patternTarget
                .stream()
                .map(target -> patternTargetToPosition(user.getUser(), target, user.getInstancePosition(), activeConstantContinuous))
                .toList());

            availableChoices.removeIf(candidate ->
                // Pattern targets may only affect things on the field and commanders.
                switch(candidate.getInstancePosition().getBoardLocation()) {
                    case FIELD, COMMANDER_ONE, COMMANDER_TWO -> false;
                    default -> true; }
                // Remove if the candidate isn't in the targeted positions
                || !targetPositions.contains(candidate.getInstancePosition()));
        }

        // Written targets
        while (i < targetTypes.size()) {
            final TargetType currentType = targetTypes.get(i);
            // Only the class of LivingObject the target type is for, checked before the rest.
            availableChoices.removeIf(candidate -> !currentType.getLivingType().isInstance(candidate));
            switch(currentType) {
                case None -> availableChoices.clear();
                case All -> { }

                case TargetType t when t.getDetail() instanceof TargetDetail.Abbreviation(TargetType[] from) -> {
                    // Each target type's matches are found once, not once per candidate.
                    for (TargetType target : from) {
                        if (availableChoices.isEmpty()) break;
                        availableChoices.retainAll(new HashSet<>(
                            findChoicesFromList(type, availableChoices, List.of(target), user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality)));
                    }
                }

                case TargetType t when t.getDetail() instanceof TargetDetail.Compound(TargetType[] or) -> {
                    final Set<T> matchesAny = new HashSet<>();
                    for (TargetType target : or) {
                        matchesAny.addAll(
                            findChoicesFromList(type, availableChoices, List.of(target), user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality));
                    }
                    availableChoices.retainAll(matchesAny);
                }

                // Any possible target may be the one that isn't targeted.
                case TargetType t when checkingForEffectLegality
                    && t.getDetail() instanceof TargetDetail.Reverse(TargetType from) && from == TargetType.Target -> { }

                case TargetType t when t.getDetail() instanceof TargetDetail.Reverse(TargetType from) -> {
                    availableChoices.removeAll(new HashSet<>(
                        findChoicesFromList(type, availableChoices, List.of(from), user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality)));
                    // Every zone reverse has the zone class to not also target cards in the hand and such, since they aren't on any zone.
                    // They, however, should include the cards on the zone that they're referring to. This adds back the cards on the zones.

                    // If this is a Zone specific target,
                    if (currentType.getLivingType().isAssignableFrom(ZoneInstance.class)
                        // and the reverse wasn't also just zones,
                    && !from.getLivingType().isAssignableFrom(ZoneInstance.class)) {
                        final int beforeIndex = i;
                        // add back every card instance on the zones
                        availableChoices.addAll(
                            ensureMatches(type,
                                ensureMatches(ZoneInstance.class, availableChoices).stream()
                                .map(ZoneInstance::getCards)
                                .flatMap(List::stream)
                                    // Make sure the added targets match for previous TargetType
                                    .filter(c -> isMatchingTargetType(c,
                                        targetTypes.subList(0, beforeIndex), user, usingEffect, activeConstantContinuous, lastSimultaneous))
                                .toList()
                            )
                        );
                    }
                }

                case TargetType t when t.getDetail() instanceof TargetDetail.FromTarget(TargetType from, TargetType to) -> {
                    List<LivingObject> living = livingObjects;
                    Set<LivingObject> targetsTo =
                    // Find the targets from
                        // (Any LivingObject, since they may not be the type being looked for. e.g. zones in front of cards)
                        findChoicesFromList(LivingObject.class, living, List.of(from), user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality)
                            // Find the targets to, using every from
                            .stream().map(target ->
                                findChoicesFromList(LivingObject.class, living, List.of(to), target, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality))
                            .flatMap(List::stream)
                            .collect(Collectors.toSet());
                    // Remove all that aren't targets
                    availableChoices.removeIf(candidate -> !targetsTo.contains(candidate));
                }

                // Only checks for having the type of effect, not whether it's legal.
                case TargetType t when t.getDetail() instanceof TargetDetail.HasEffect(EffectType effectType) ->
                    availableChoices.removeIf(candidate -> candidate.getInstancedEffects().stream()
                        .noneMatch(e -> e.getTypeInstance() == effectType));

                case TargetType t when t.getDetail() instanceof TargetDetail.TargetHas(int num, TargetType[] has) ->
                    availableChoices.removeIf(candidate ->
                        findChoicesFromList(type, new ArrayList<>(availableChoices), Arrays.asList(has), candidate, originalUser,
                            usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality)
                            .size() < num);

                case TargetType t when t.getDetail() instanceof TargetDetail.IsTargeting(TargetType target) -> {
                    final List<LivingObject> mustTarget =
                        findChoicesFromList(LivingObject.class, livingObjects, List.of(target), user, originalUser, usingEffect,
                            activeConstantContinuous, lastSimultaneous, checkingForEffectLegality);
                    availableChoices.removeIf(candidate -> mustTarget.stream()
                        // For every thing that must be targeted, if none of them
                        .noneMatch(l -> candidate.getTarget().stream()
                            // Are a target of any of the candidates targets, remove it
                            .anyMatch(checkTarget -> checkTarget.isTarget(l))));
                }


                // While these are implemented above, they can also not be used first.
                case Self -> availableChoices.removeIf(candidate -> !candidate.equals(user));
                case OriginalSelf -> availableChoices.removeIf(candidate -> !candidate.equals(originalUser));
                case ReplacementUser -> { LivingObject replacement = state.getEffectChange(usingEffect.getAddedBy()).getUser();
                    availableChoices.removeIf(candidate -> !candidate.equals(replacement)); }
                case YouOwn -> availableChoices.removeIf(candidate -> !candidate.getOwnerInstance().equals(user.getUser()));
                case YouControl -> availableChoices.removeIf(candidate -> !candidate.getController().equals(user.getUser()));
                case YouUse -> availableChoices.removeIf(candidate -> !candidate.getUser().equals(user.getUser()));

                // This is also checked for above, but may also be checked after.
                case Target -> {
                    final List<LivingObject> targeted = targets.get();
                    // Remove if not a target
                    availableChoices.retainAll(new HashSet<>(ensureMatches(type, targeted)));
                    // Add remaining cards to the list again for duplicate targets.
                    new ArrayList<>(availableChoices).forEach(candidate -> {
                        for (int a = 1; a < Collections.frequency(targeted, candidate); a++) availableChoices.add(candidate);
                    });
                }

                case ThisDurationTarget -> {
                    int targetID = state.durationContinuous.stream().filter(
                        d -> d.effect() == usingEffect).findFirst().map(
                            e -> e.info().as(LivingObject.class)
                                .map(LivingObject::getInstanceID).orElse(0)
                    ).orElse(0);
                    availableChoices.removeIf(candidate -> candidate.getInstanceID() != targetID);
                }

                case DeclaredName ->
                    availableChoices.removeIf(candidate -> user.getDeclaredNames().stream().noneMatch(s -> candidate.original().name.equals(s)));

                case DeclaredAttribute ->
                    availableChoices.removeIf(candidate -> user.getDeclaredAttributes().stream().noneMatch(a -> a == candidate.getInstanceAttribute()));

                case DeclaredPile ->
                    availableChoices.removeIf(candidate -> user.getDeclaredPiles().stream().noneMatch(a -> candidate.getInstancePosition().getBoardLocation() != a.position.getBoardLocation()));

                case InDeclaredDirectionFromSelf -> {
                    for (Direction d : user.getDeclaredDirections()) {
                        switch (d) {
                            case FORWARD -> {
                                final int file = user.getInstancePosition().getFile();
                                availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                    candidate.getInstancePosition().getFile() < file
                                    : candidate.getInstancePosition().getFile() > file);
                            }
                            case RIGHT -> {
                                final int lane = user.getInstancePosition().getLane();
                                availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                    candidate.getInstancePosition().getLane() < lane
                                    : candidate.getInstancePosition().getLane() > lane);
                            }
                            case BACKWARD -> {
                                final int file = user.getInstancePosition().getFile();
                                availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                    candidate.getInstancePosition().getFile() > file
                                    : candidate.getInstancePosition().getFile() < file);
                            }
                            case LEFT -> {
                                final int lane = user.getInstancePosition().getLane();
                                availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                    candidate.getInstancePosition().getLane() > lane
                                    : candidate.getInstancePosition().getLane() < lane);
                            }
                        }
                    }
                }

                case WithMoreHealthThanOriginal -> {
                    availableChoices.removeIf(l -> l.getHealthInstance() <= l.original().health);
                }

                case WithMoreEffectsThanOriginal -> {
                    availableChoices.removeIf(l -> l.getInstancedEffects().size() <= l.original().effects.size());
                }

                case HasOtherAvailableTargets -> {
                    availableChoices.removeIf(candidate ->
                        // Only true for cards already targeting
                        candidate.getTarget().isEmpty()
                            // For every possible target of the candidate
                            || getAllPossibleTargets(
                                candidate.getTarget().stream().map(TargetInstance::getFrom).toList(),
                            livingObjects, activeConstantContinuous, lastSimultaneous)
                            // That isn't already a target of the candidate
                            .stream().filter(l -> candidate.getTarget().stream().noneMatch(t -> t.isTarget(l)))
                            // If none exist, remove it
                            .findFirst().isEmpty());
                }

                case TargetingThisDeclaredZones -> {
                    availableChoices.removeIf(candidate -> user.getDeclaredZones().stream()
                        .noneMatch(z -> isTargetedBy(candidate, usingEffect, activeConstantContinuous, lastSimultaneous)));
                }

                // --- Commander Targets ---
                case Commanders -> { } // Only its class
                case PassedCommanders -> availableChoices.removeIf(candidate -> !((CommanderInstance) candidate).isPassed());
                case CommandersWithExcavatedCardsThatCanGainSiGNLCounters ->
                    availableChoices.removeIf(candidate -> findChoicesFromList(CardInstance.class, ((CommanderInstance) candidate).getDeck().contents,
                        List.of(TargetType.ExcavatedCards, TargetType.CanGainSiGNLCounters), user, originalUser, usingEffect,
                        activeConstantContinuous, lastSimultaneous, checkingForEffectLegality).isEmpty());

                case Revealed ->
                    availableChoices.removeIf(candidate -> !candidate.isRevealed());

                // --- Zone targets. These also include the cards on the zones, unless the target type is only for Zone. ---
                case ZonesOnly -> { } // Only its class
                case FieldZones -> keepOnZones(availableChoices, zone -> true);
                case OccupiedZones -> keepOnZones(availableChoices, ZoneInstance::isOccupied);
                case ZonesOnYourSide -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getFile() < 3 : zone.getInstancePosition().getFile() > 3);
                case ZonesOnYourOpponentsSide -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getFile() > 3 : zone.getInstancePosition().getFile() < 3);
                case ZonesYouControl -> keepOnZones(availableChoices, zone -> zone.getController() == user.getUser());
                case OpenFieldZones -> keepOnZones(availableChoices, zone -> zone.getType() == ZoneType.OPEN_FIELD);
                case AttackZones -> keepOnZones(availableChoices, zone -> zone.getType().isAttackZone());
                case FrontlineZones -> keepOnZones(availableChoices, zone -> zone.getType() == ZoneType.FRONTLINE);
                case BacklineZones -> keepOnZones(availableChoices, zone -> zone.getType() == ZoneType.BACKLINE);
                case ProductionZones -> keepOnZones(availableChoices, zone -> zone.getType().isProductionZone());
                case CloseProductionZones -> keepOnZones(availableChoices, zone -> zone.getType() == ZoneType.CLOSE_PRODUCTION);
                case FarProductionZones -> keepOnZones(availableChoices, zone -> zone.getType() == ZoneType.FAR_PRODUCTION);
                case ThisZone -> keepOnZones(availableChoices, zone -> zone.getInstancePosition().equalsWithoutRideState(user.getInstancePosition()));
                case ZonesAdjacentToThis -> keepOnZones(availableChoices, zone -> zone.getInstancePosition().isAdjacent(user.getInstancePosition()));
                case ZonesInThisLane -> keepOnZones(availableChoices, zone -> zone.getInstancePosition().getLane() == user.getInstancePosition().getLane());
                case ZonesInThisFile -> keepOnZones(availableChoices, zone -> zone.getInstancePosition().getFile() == user.getInstancePosition().getFile());
                case ZonesToTheRightOfThis -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getLane() > user.getInstancePosition().getLane()
                    : zone.getInstancePosition().getLane() < user.getInstancePosition().getLane());
                case ZonesToTheLeftOfThis -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getLane() < user.getInstancePosition().getLane()
                    : zone.getInstancePosition().getLane() > user.getInstancePosition().getLane());
                case ZonesInFrontOfThis -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getFile() > user.getInstancePosition().getFile()
                    : zone.getInstancePosition().getFile() < user.getInstancePosition().getFile());
                case ZonesBehindThis -> keepOnZones(availableChoices, zone -> user.getUser() == SideID.ONE
                    ? zone.getInstancePosition().getFile() < user.getInstancePosition().getFile()
                    : zone.getInstancePosition().getFile() > user.getInstancePosition().getFile());
                case ZonesAdjacentToThisLane -> keepOnZones(availableChoices,
                    zone -> Math.abs(zone.getInstancePosition().getLane() - user.getInstancePosition().getLane()) == 1);
                case ZonesAdjacentToThisFile -> keepOnZones(availableChoices,
                    zone -> Math.abs(zone.getInstancePosition().getFile() - user.getInstancePosition().getFile()) == 1);
                case ZonesAdjacentTo2PlusShroudedCards -> keepOnZones(availableChoices,
                    zone -> findChoicesFromList(CardInstance.class, state.field.adjacent(zone.getInstancePosition()).stream()
                        .map(ZoneInstance::getCards).flatMap(List::stream).toList(), List.of(TargetType.ShroudedCards),
                        user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality).size() >= 2);
                case ThisCouldMoveOnto -> keepOnZones(availableChoices, zone ->
                    canMoveOnto(ensureMatches(CardInstance.class, user).orElse(null), zone, activeConstantContinuous));
                case DeclaredZones -> {
                    final Collection<ZoneInstance> declared = checkingForEffectLegality && usingEffect != null && user.equals(usingEffect.getUser())
                        ? getPossibleDeclaredZones(user, usingEffect) : user.getDeclaredZones();
                    keepOnZones(availableChoices, declared::contains);
                }

                // --- Card targets. Only cards get here, by their class. ---
                case Cards -> { } // Only its class
                case ThisCard -> availableChoices.removeIf(candidate -> !candidate.equals(user));
                case CardsYouOwn -> availableChoices.removeIf(candidate -> candidate.getOwnerInstance() != user.getUser());
                case CardsYouControl -> availableChoices.removeIf(candidate -> candidate.getController() != user.getUser());
                case CardsYouUse -> availableChoices.removeIf(candidate -> candidate.getUser() != user.getUser());
                case AttackCards -> availableChoices.removeIf(candidate -> candidate.getCardTypeInstance() != CardType.ATTACK);
                case ProductionCards -> availableChoices.removeIf(candidate -> candidate.getCardTypeInstance() != CardType.PRODUCTION);
                case DecisiveCards -> availableChoices.removeIf(candidate -> !candidate.isDecisiveInstance());
                case TokenCards -> availableChoices.removeIf(candidate -> !candidate.isTokenInstance());
                case CardsWithTheSameAttributeAsTarget -> {
                    final List<CardAttribute> targetAttributes = getWhatThisTargets(user).stream().map(LivingObject::getInstanceAttribute).toList();
                    availableChoices.removeIf(candidate -> !targetAttributes.contains(candidate.getInstanceAttribute()));
                }
                case TargetType t when t.getDetail() instanceof TargetDetail.Attribute(CardAttribute attribute) ->
                    availableChoices.removeIf(candidate -> candidate.getInstanceAttribute() != attribute);
                case FaceUpCards -> availableChoices.removeIf(candidate -> !state.getCard(candidate.getInstanceID()).isFaceUp());
                case ShroudableCards -> availableChoices.removeIf(candidate -> candidate.isDestroyed()
                || isContinuousOn(candidate, EffectChangeType.NotShroudable, activeConstantContinuous));
                case CardsWithPossibleLegalUnshroud -> availableChoices.removeIf(candidate ->
                    !(candidate instanceof CardInstance c && hasPossibleLegalUnshroud(c, activeConstantContinuous)));
                case ShroudedCards -> availableChoices.removeIf(candidate -> !candidate.isShrouded());
                case CardsShroudedThisTurn -> availableChoices.removeIf(candidate -> !justHappenedThisTurn(e -> e.info().hasTarget(candidate)
                    && e.getChange().isPresent() && e.getChange().get().getTypeInstance().getSimultType() == SimultType.Shroud));
                case DestroyedCardsOnField -> availableChoices.removeIf(candidate -> !candidate.isDestroyed());
                case NotDestroyedCardsOnField -> availableChoices.removeIf(LivingObject::isDestroyed);
                case RidingCards -> availableChoices.removeIf(candidate -> candidate.getInstancePosition().getRideState() != CardRideState.RIDER);
                case CardsWithARider -> availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                    .map(c -> c.getThisCardsRider() == null).orElse(true));
                case RodeCards -> availableChoices.removeIf(candidate -> candidate.getInstancePosition().getRideState() != CardRideState.RODE);
                case CardsOnTheField -> availableChoices.removeIf(candidate -> !candidate.location().isField());
                case CardsInHand -> availableChoices.removeIf(candidate -> !candidate.location().isHand());
                case CardsInDeck -> availableChoices.removeIf(candidate -> !candidate.location().isDeck());
                case CardsInDecisiveDeck -> availableChoices.removeIf(candidate -> !candidate.location().isDecisivePile());
                case CardsInDestroyedPile -> availableChoices.removeIf(candidate -> !candidate.location().isDestroyedPile());
                case CardsInDiscardPile -> availableChoices.removeIf(candidate -> !candidate.location().isDiscardPile());
                case CardsInDisplacedPile -> availableChoices.removeIf(candidate -> !candidate.location().isDisplacedPile());
                case CardsWithSpaceToBePlaced -> availableChoices.removeIf(candidate ->
                    getPlaceableZones(candidate, activeConstantContinuous).stream().allMatch(ZoneInstance::isOccupied));
                case CardsWithSpaceToBePlacedAfterUse -> availableChoices.removeIf(candidate ->
                    getPlaceableZones(candidate, activeConstantContinuous).stream()
                        // Every zone to place on
                        .allMatch(z -> z.getCards().stream()
                            // Has cards that aren't being used that occupy
                            .filter(card -> card.getUsedByEffectID().isEmpty())
                            .allMatch(LivingObject::fieldOccupation)));
                case ExcavatedCards -> availableChoices.removeIf(candidate -> !candidate.isExcavated());
                case SearchedCards -> availableChoices.removeIf(candidate -> !candidate.isSearched());
                case HasMaterialCost -> availableChoices.removeIf(candidate -> getMaterialPayment(candidate, activeConstantContinuous) == null);

                case TargetType t when t.getDetail() instanceof TargetDetail.With(CounterType counter) -> {
                    availableChoices.removeIf(candidate -> !candidate.hasCounter(counter));
                }

                case WithEchoCounters -> {
                    availableChoices.removeIf(candidate -> !candidate.hasCounter(CounterType.getEchoCounters()));
                }

                case WithCounters -> {
                    availableChoices.removeIf(candidate -> candidate.getCounters().isEmpty());
                }

                case TargetType t when t.getDetail() instanceof TargetDetail.AffectedBy(CounterType counter) -> {
                    availableChoices.removeIf(candidate -> !isAffectedByCounter(candidate, counter, activeConstantContinuous));
                }

                case TargetType t when t.getDetail() instanceof TargetDetail.CanLose(CounterType counter) ->
                    availableChoices.removeIf(a -> !a.hasCounter(counter));

                // --- Just Happened Checks ---
                case CardsJustDestroyed, CardsJustDiscarded, CardsJustDisplaced, CardsJustDestroyedOrDiscarded,
                     CardsJustDestroyedByOpponent, CardsJustDrawn,
                     CardsJustDestroyedExceptByAttack, CardsJustDestroyedExceptByAttackOrDiscarded,
                     CardsJustRestored, CardsJustDamaged, CardsJustPlaced, CardsJustUnshrouded,
                     JustUsed -> {
                    availableChoices.removeIf(candidate -> !justOccursInGameEvents(e -> e.getChange().isPresent() && e.info().hasTarget(candidate)
                        && switch(currentType) {
                        case CardsJustDestroyed -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Destroy;
                        case CardsJustDiscarded -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Discard;
                        case CardsJustDisplaced -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Displace;
                        case CardsJustDestroyedOrDiscarded -> (e.getChange().get().getTypeInstance().getSimultType() == SimultType.Destroy
                            || e.getChange().get().getTypeInstance().getSimultType() == SimultType.Discard);
                        case CardsJustDestroyedExceptByAttack -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Destroy
                            && !isAttack(e.getChange().get().getEffectFrom());
                        case CardsJustDestroyedByOpponent -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Destroy
                            && e.getChange().get().getUser().getUser() == user.getUser().opponentOf();
                        case CardsJustRestored -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Restore;
                        case CardsJustDamaged -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Damage;
                        case CardsJustDrawn -> e.getChange().get().getTypeInstance().toString().contains("Draw"); // Since draw includes add to hand
                        case CardsJustPlaced -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Place;
                        case CardsJustUnshrouded -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Unshroud;
                        case JustUsed -> e.info().as(ChangeInfo.Placement.class)
                            .map(p -> p.usedCards().contains(candidate)).orElse(false);
                        default -> throw new IllegalArgumentException("How did we get here?");
                    }, lastSimultaneous));
                }

                case JustActivated, JustTriggered, JustActed, JustUsedEffect -> {
                    availableChoices.removeIf(candidate -> !justOccursInGameEvents(e -> e.getChange().isPresent() && e.getChange().get().getUser() == candidate
                    && switch(currentType) {
                        case JustActivated -> e.getChange().get().getEffectFrom().getTypeInstance() == EffectType.Activatable
                            && e.getChange().get().getUser() == candidate;
                        case JustTriggered -> e.getChange().get().getEffectFrom().getTypeInstance() == EffectType.Trigger
                            && e.getChange().get().getUser() == candidate;
                        case JustActed -> e.getChange().get().getEffectFrom().getTypeInstance() == EffectType.Action
                            && e.getChange().get().getUser() == candidate;
                        case JustUsedEffect -> e.getChange().get().getUser() == candidate;
                        default -> throw new IllegalArgumentException("How did we get here?");
                    }, lastSimultaneous));
                }

                case CardsUnshroudedThisPhase, DamagedThisPhase, RestoredThisPhase -> {
                    availableChoices.removeIf(candidate -> !justHappenedThisPhase(e -> e.getChange().isPresent() && e.info().hasTarget(candidate)
                        && switch(currentType) {
                        case CardsUnshroudedThisPhase -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Unshroud;
                        case DamagedThisPhase -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Damage;
                        case RestoredThisPhase -> e.getChange().get().getTypeInstance().getSimultType() == SimultType.Restore;
                        default -> throw new IllegalArgumentException("How did we get here?");
                    }));
                }

                // --- Ride Checks ---
                case RideableCards -> {
                    availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                        .map(c -> !isRideable(c, activeConstantContinuous)).orElse(true));
                }

                case RideableCardsWithoutARider -> {
                    availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                        .map(c -> c.getThisCardsRider() != null || !isRideable(c, activeConstantContinuous)).orElse(true));
                }

                case CardsWhoseRideableTargetsThis -> {
                    if (user instanceof CardInstance cardUser) {
                        availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                            // Remove if there are no rideable continuous which targets the rider
                            .map(c -> getRideableContinuous(c, activeConstantContinuous).stream()
                                .noneMatch(e -> isTargetedBy(cardUser, e.effect(), activeConstantContinuous, lastSimultaneous)))
                            .orElse(true));
                    } else availableChoices.clear();
                }

                case CardsWhoseRideableCostCanBePaidByThis -> {
                    if (user instanceof CardInstance cardUser) {
                        availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                            // Remove if there are no rideable continuous which can be paid by the rider
                            .map(c -> getRideableContinuous(c, activeConstantContinuous).stream()
                                .noneMatch(rideable -> isAbleToPayRideableCost(cardUser, rideable, activeConstantContinuous, lastSimultaneous, livingObjects)))
                            .orElse(true));
                    } else availableChoices.clear();
                }

                case CardsThisCardCanRide -> {
                    if (user instanceof CardInstance cardUser) {
                        availableChoices.removeIf(candidate -> ensureMatches(CardInstance.class, candidate)
                            // Remove if there are no rideable continuous which targets the rider and can be paid by the rider
                            .map(c -> getAvailableRideableContinuous(cardUser, c, activeConstantContinuous, lastSimultaneous).isEmpty())
                            .orElse(true));
                    } else availableChoices.clear();
                }

                // --- Placement Checks ---
                case PlacementCostIsMet ->
                    availableChoices.removeIf(candidate -> !isEffectLegal(candidate.getInstancedPlaceCost(), activeConstantContinuous, livingObjects));

                case CurrentlyUsable ->
                    availableChoices.removeIf(candidate -> candidate.getUsedByEffectID().stream().noneMatch(id -> id == usingEffect.getEffectID()));

                case TargetType t when t.getDetail() instanceof TargetDetail.Name(String check) ->
                    availableChoices.removeIf(candidate -> !candidate.getNameInstance().contains(check));

                case CanBePlacedFaceUp ->
                    availableChoices.removeIf(candidate -> isContinuousOn(candidate, EffectChangeType.MustShroudWhenPlaced, activeConstantContinuous));

                case PlacementCostCanBeMetByUsersFieldCards, PlacementCostCanBeMetByUsersCardsInHand,
                     PlacementCostCanBeMetByUsersDestroyedCards, PlacementCostCanBeMetByUsersDiscardedCards,
                     PlacementCostCanBeMetByUsersDisplacedCards, PlacementCostCanBeMetByUsersDeck,
                     PlacementCostCanBeMetByUsersDecisivePileCards, PlacementCostCanBeMetByTargets,
                     PlacementCostCanBeMetByAnyFieldCards, PlacementCostCanBeMetByOpponentsFieldCards,

                     PlacementCostCanBeMetByUsersFieldCardsOrNormally, PlacementCostCanBeMetByUsersCardsInHandOrNormally -> {
                    final List<? extends LivingObject> toBeUsed = getUsableList(currentType, user, activeConstantContinuous);

                    availableChoices.removeIf(candidate -> {
                        if (currentType.getDetail() instanceof TargetDetail.OrNormal) {
                            // If the normal placement cost can be used, then check if it matches PlacementCostIsMet targetType
                            if (!findChoicesFromList(LivingObject.class, ensureMatches(LivingObject.class, List.of(candidate)), List.of(TargetType.PlacementCostIsMet),
                                user, originalUser, usingEffect, activeConstantContinuous, lastSimultaneous, checkingForEffectLegality).isEmpty()) {
                                // And return true if so
                                return true;
                            }
                        }
                        // Otherwise get the material payment for the card
                        EffectChangeInstance materialPayment = getAllUsedChanges(candidate, activeConstantContinuous).getFirst();
                        if (materialPayment == null || materialPayment.getInstanceConditions().size() < 2) return true;
                        switch (materialPayment.getInstanceConditions().get(1).getTypeInstance()) { // The type of thing available, based on the EffectChange getChangeCondition order.
                            case MaterialAvailable -> {
                                // Make a list of usable material
                                final List<Integer> availableMaterial = new ArrayList<Integer>(toBeUsed.stream()
                                    .filter(c -> ensureMatches(type, c)
                                        .filter(t -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself, no matter what.
                                            && isUsable(c, activeConstantContinuous) // Must use usable cards
                                            // A card may only use cards which match with its material available target.
                                            && isTargetedBy(t, materialPayment, activeConstantContinuous, lastSimultaneous)).isPresent()
                                    )
                                    .map(c -> getMaterialPlaceCost(c, activeConstantContinuous).getValue(this, toController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous))
                                    .toList());

                                final int candidateMaterial = getMaterialPlaceCost(candidate, activeConstantContinuous)
                                    .getValue(this, toController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);

                                return !canMakeExactSum(availableMaterial, candidateMaterial);
                            }
                            case CountersAvailable -> { // Specific counter types to check will be added as different effectChangeType, if needed
                                final int availableCounters = toBeUsed.stream()
                                    .filter(c -> ensureMatches(type, c)
                                            .filter(t -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself, no matter what.
                                            && isUsable(c, activeConstantContinuous) // Must use usable cards
                                            // A card may only use cards which match with its counters available target.
                                            && isTargetedBy(t, materialPayment, activeConstantContinuous, lastSimultaneous)).isPresent()
                                    )
                                    .map(LivingObject::getCounters)
                                    .flatMap(List::stream)
                                    .toList()
                                    .size();

                                final int neededCounters = candidate.getInstancedPlaceCost().getInstanceConditions().getFirst().getStrengthInstance()
                                    .getValue(this, toController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);
                                return neededCounters > availableCounters;
                            }
                            case HealthAvailable -> {
                                int availableHealth = toBeUsed.stream()
                                    .filter(c -> ensureMatches(type, c)
                                            .filter(t -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself, no matter what.
                                            && isUsable(c, activeConstantContinuous)
                                            && c.getInstancePosition().getBoardLocation() == BoardLocation.FIELD // Can only take health from cards on the field
                                            // A card may only use cards which match with its health available target.
                                            && isTargetedBy(t, materialPayment, activeConstantContinuous, lastSimultaneous)).isPresent()
                                    )
                                    .mapToInt(LivingObject::getHealthInstance)
                                    .sum();

                                final int neededHealth = candidate.getInstancedPlaceCost().getInstanceConditions().getFirst().getStrengthInstance()
                                    .getValue(this, toController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);
                                return neededHealth > availableHealth;
                            }
                            default -> { return true; } // the card doesn't have a "uses cards" condition first, so it doesn't use cards to place, thus it needs to be removed.
                        }
                    });
                }

                // --- Legality checks added based on EffectChangeType ---
                case isPlaceable -> availableChoices.removeIf(a -> !isPlaceCostLegal(a, getPlaceDiscount(usingEffect), activeConstantContinuous, livingObjects, 0)
                || isContinuousOn(a, EffectChangeType.NotPlaceable, activeConstantContinuous));
                case isTargetable -> availableChoices.removeIf(a -> !isTargetable(a, activeConstantContinuous));
                case isDamageable -> availableChoices.removeIf(a -> !isDamageable(a, activeConstantContinuous));
                case isRestorable -> availableChoices.removeIf(a -> !isRestorable(a, activeConstantContinuous));
                // Anything can happen unless a continuous prevents it.
                // A change that puts a card somewhere can't happen to a card that's already there.
                case isShroudable -> availableChoices.removeIf(LivingObject::isShrouded);
                case isUnshroudable -> availableChoices.removeIf(a -> !a.isShrouded());
                case isRevealable -> availableChoices.removeIf(LivingObject::isRevealed);
                case isUnrevealable -> availableChoices.removeIf(a -> !a.isRevealed());
                // Swapping and moving only happen on the field.
                case isSwappable -> availableChoices.removeIf(a -> !a.location().isField());
                case isWarpable -> availableChoices.removeIf(a -> {
                    // A zone with only a rideable card can be warped onto by a card that can ride it, which is checked for each card.
                    if (a instanceof ZoneInstance z) return z.isOccupied() && !(z.getCards().stream().filter(CardInstance::fieldOccupation).count() == 1
                        && z.getCards().stream().filter(CardInstance::fieldOccupation).allMatch(c -> c.getThisCardsRider() == null
                            && !getRideableContinuous(c, activeConstantContinuous).isEmpty()));
                    return !a.location().isField(); });
                case isMoveable -> availableChoices.removeIf(a -> !a.location().isField()
                    || isContinuousOn(a, EffectChangeType.GainImmobile, activeConstantContinuous));
                // A destroyed card on the field is already destroyed.
                case isDestroyable -> availableChoices.removeIf(a -> a.isDestroyed()
                    || a.location().isDestroyedPile());
                case isDiscardable -> availableChoices.removeIf(a -> a.location().isDiscardPile());
                case isDisplaceable -> availableChoices.removeIf(a -> a.location().isDisplacedPile());
                case isSearchable -> availableChoices.removeIf(a -> !a.location().isDeck());
                case canAddToHand -> availableChoices.removeIf(a -> a.location().isHand());
                case canDeclare, canChoose -> { } // Nothing prevents these yet.
                case canGainMinStrengthDreamCounters ->
                    availableChoices.removeIf(a -> isContinuousOn(a, EffectChangeType.CannotGainMoreThan7DreamCounters, activeConstantContinuous)
                    && 7 <= usingEffect.getStrengthInstance().getMin() + a.getCounterNum(CounterType.Dream));
                case canGainMaterial, canDraw -> { } // Only commanders, by its class. Nothing prevents these yet.
                // Zones don't have counters.
                case CanGainCounters -> availableChoices.removeIf(a -> a instanceof ZoneInstance);
                case CanGainEchoCounters -> availableChoices.removeIf(a -> a instanceof ZoneInstance);
                case TargetType t when t.getDetail() instanceof TargetDetail.CanGain ->
                    availableChoices.removeIf(a -> a instanceof ZoneInstance);
                case CanLoseCounters -> availableChoices.removeIf(a -> a.getCounters().isEmpty()); // Can only lose counters if they have them
                case CanLoseEchoCounters -> availableChoices.removeIf(a -> !a.hasCounter(CounterType.getEchoCounters()));
                // Doesn't check whether the zone is occupied, since what's there may move at the same time (CR16.4.1).
                case CardsThatCanMoveForwards, CardsThatCanMoveBackwards, CardsThatCanMoveLeft, CardsThatCanMoveRight,
                     CardsThatCanMoveForwardsOrBackwards, CardsThatCanMoveLeftOrRight, CardsThatCanMoveAnyDirection -> {
                    final List<Direction> directions = switch (currentType) {
                        case CardsThatCanMoveForwards -> List.of(Direction.FORWARD);
                        case CardsThatCanMoveBackwards -> List.of(Direction.BACKWARD);
                        case CardsThatCanMoveLeft -> List.of(Direction.LEFT);
                        case CardsThatCanMoveRight -> List.of(Direction.RIGHT);
                        case CardsThatCanMoveForwardsOrBackwards -> List.of(Direction.FORWARD, Direction.BACKWARD);
                        case CardsThatCanMoveLeftOrRight -> List.of(Direction.LEFT, Direction.RIGHT);
                        case CardsThatCanMoveAnyDirection -> List.of(Direction.values());
                        default -> throw new IllegalArgumentException("How did we get here?");
                    };
                    availableChoices.removeIf(a -> directions.stream().noneMatch(d -> isAbleToMoveAnyDirection(a, d, activeConstantContinuous)));
                }

                default -> throw new IllegalArgumentException("Target Type (" + currentType + ") not yet implemented.");
            }
            if (availableChoices.isEmpty()) break;
            i++;
        }
        return availableChoices;
    }

    /// @return Every rideable continuous that the rider can use to ride the card, where the rider is the target of the continuous and can pay it's cost.
    private List<ContinuousInstance> getAvailableRideableContinuous(CardInstance rider, CardInstance attemptedRode,
                                                                    List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        if (attemptedRode.getThisCardsRider() != null) return List.of(); // It already has a rider
        return getPayableRideableContinuous(rider, attemptedRode, activeContinuous, lastSimultaneous);
    }

    /// Same as {@link #getAvailableRideableContinuous}, even if the card already has a rider.
    private List<ContinuousInstance> getPayableRideableContinuous(CardInstance rider, CardInstance attemptedRode,
                                                                  List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous) {
        return getRideableContinuous(attemptedRode, activeContinuous).stream().filter(e ->
            isTargetedBy(rider, e.effect(), activeContinuous, lastSimultaneous)
                && isAbleToPayRideableCost(rider, e, activeContinuous, lastSimultaneous, livingObjects)).toList();
    }

    /// @return whether {@code rider} can pay the {@code rideableEffect's} cost.
    /// Does not consider whether the rider is a target of the rideable card.
    /// @param toTest for effect legality checking.
    private boolean isAbleToPayRideableCost(CardInstance rider, ContinuousInstance rideableEffect,
                                            List<ContinuousInstance> activeContinuous, List<List<GameEvent>> lastSimultaneous,
                                            List<LivingObject> toTest) {
        // Every rideable effect has the information of the cost.
        return rideableEffect.info().allAs(EffectChangeInstance.class)
            // If a cost isn't payable with the rider as the user, then it can't be performed.
            .stream().allMatch(e -> isEffectLegal(e, rider, activeContinuous, toTest, 0));
    }

    /** @return all rideable continuous change on a card. Empty if none. */
    private List<ContinuousInstance> getRideableContinuous(CardInstance check, List<ContinuousInstance> activeContinuous) {
        return getContinuousThatApplyOnObject(check, activeContinuous, e -> e.effect().getTypeInstance() == EffectChangeType.Rideable);
    }

    private boolean isRideable(CardInstance check, List<ContinuousInstance> activeContinuous) {
        return isContinuousOn(check, EffectChangeType.Rideable, activeContinuous);
    }

    /** @return the position a pattern target would direct to with a given starting position and perspective. */
    private Position patternTargetToPosition(SideID perspective, TargetType pattern, Position startingPosition, List<ContinuousInstance> activeContinuous) {
        final int multi = perspective == SideID.ONE ? 1 : -1;
        final int lane = startingPosition.getLane() + switch(pattern) {
            case Zone3f3l, Zone2f3l, Zone1f3l, Zone3l, Zone1b3l, Zone2b3l, Zone3b3l -> 3 * multi;
            case Zone3f2l, Zone2f2l, Zone1f2l, Zone2l, Zone1b2l, Zone2b2l, Zone3b2l -> 2 * multi;
            case Zone3f1l, Zone2f1l, Zone1f1l, Zone1l, Zone1b1l, Zone2b1l, Zone3b1l -> multi;
            case Zone3f,   Zone2f,   Zone1f,  ZoneSelf, Zone1b,  Zone2b,   Zone3b   -> 0;
            case Zone3f1r, Zone2f1r, Zone1f1r, Zone1r, Zone1b1r, Zone2b1r, Zone3b1r -> -1 * multi;
            case Zone3f2r, Zone2f2r, Zone1f2r, Zone2r, Zone1b2r, Zone2b2r, Zone3b2r -> -2 * multi;
            case Zone3f3r, Zone2f3r, Zone1f3r, Zone3r, Zone1b3r, Zone2b3r, Zone3b3r -> -3 * multi;
            default -> throw new IllegalArgumentException("Given pattern for patternToPosition " + pattern + " is invalid.");
        };
        final int file = startingPosition.getFile() + switch(pattern) {
            case Zone3f3l, Zone3f2l, Zone3f1l, Zone3f, Zone3f1r, Zone3f2r, Zone3f3r -> 3 * multi;
            case Zone2f3l, Zone2f2l, Zone2f1l, Zone2f, Zone2f1r, Zone2f2r, Zone2f3r -> 2 * multi;
            case Zone1f3l, Zone1f2l, Zone1f1l, Zone1f, Zone1f1r, Zone1f2r, Zone1f3r -> multi;
            case Zone3l,   Zone2l,   Zone1l,  ZoneSelf, Zone1r,  Zone2r,   Zone3r   -> 0;
            case Zone1b3l, Zone1b2l, Zone1b1l, Zone1b, Zone1b1r, Zone1b2r, Zone1b3r -> -1 * multi;
            case Zone2b3l, Zone2b2l, Zone2b1l, Zone2b, Zone2b1r, Zone2b2r, Zone2b3r -> -2 * multi;
            case Zone3b3l, Zone3b2l, Zone3b1l, Zone3b, Zone3b1r, Zone3b2r, Zone3b3r -> -3 * multi;
            default -> throw new IllegalArgumentException("Given pattern for patternToPosition " + pattern + " is invalid.");
        };

        return Position.field(lane, file, CardRideState.NORMAL);
    }

    /** Abbreviation for getPlaceableZones that checks every zonePlacedOn in the GameState, instead of some subset. */
    private List<ZoneInstance> getPlaceableZones(LivingObject card, List<ContinuousInstance> activeContinuous) {
        return getPlaceableZones(card, state.getZones(), activeContinuous);
    }

    /** @return the zones from the given list in which a card can be placed. */
    private List<ZoneInstance> getPlaceableZones(LivingObject card, List<ZoneInstance> zones, List<ContinuousInstance> activeContinuous) {
        final EffectChangeInstance selfPlacementEffect = getSelfPlacementEffect(card);
        if (selfPlacementEffect == null) {
            return zones.stream()
                .filter(zone -> !zone.isOccupied()) // The check for correct zones (being on your side, etc.) is done by the card.
                .toList();
        }
        else return findChoicesFromList(ZoneInstance.class, zones.stream()
            .filter(zone -> !zone.isOccupied())
            .toList(),
            selfPlacementEffect, activeContinuous, state.justHappened);
    }

    private boolean isPlaceableCardInList(List<CardInstance> cards, UnaryOperator<Integer> discount,
                                          List<ContinuousInstance> activeContinuous, List<LivingObject> toTest) {
        return cards.stream().anyMatch(c -> isPlaceCostLegal(c, discount, activeContinuous, toTest, 0));
    }

    // --- Place cost discounts ---
    /// A change to the material of one card's place cost, while it's being checked or paid.
    private record PlaceDiscount(LivingObject card, UnaryOperator<Integer> discount) {}

    /// The discount of the place cost being checked or paid. {@code null} if there isn't one.
    private PlaceDiscount placeDiscount = null;

    /** @return the result of {@code action}, during which the material of {@code card}'s place cost is changed by {@code discount}. */
    private <T> T withPlaceDiscount(LivingObject card, UnaryOperator<Integer> discount, Supplier<T> action) {
        final PlaceDiscount outer = placeDiscount; // Another card may be placed while a place cost is being paid
        placeDiscount = new PlaceDiscount(card, discount);
        try {
            return action.get();
        } finally {
            placeDiscount = outer;
        }
    }

    /** @return the material to pay for part of {@code effectFrom}, which is only different for the place cost being discounted. */
    private int discountedMaterial(ImmutableEffectObject effectFrom, int material) {
        if (placeDiscount == null || effectFrom == null || !effectFrom.equals(placeDiscount.card().getInstancedPlaceCost())) return material;
        return placeDiscount.discount().apply(material);
    }

    /** @return whether the card's place cost can be paid once its material is changed by {@code discount}. */
    private boolean isPlaceCostLegal(LivingObject card, UnaryOperator<Integer> discount,
                                     List<ContinuousInstance> activeContinuous, List<LivingObject> toTest, int usedByEffectID) {
        return withPlaceDiscount(card, discount,
            () -> isEffectLegal(card.getInstancedPlaceCost(), activeContinuous, toTest, usedByEffectID));
    }

    /** @return how the given change, or the change the given condition is on, changes the material of the cards it places. */
    private UnaryOperator<Integer> getPlaceDiscount(ImmutableEffectStipulationObject placing) {
        ImmutableEffectStipulationObject change = placing;
        if (placing instanceof ConditionInstance condition && condition.getEffectFrom() instanceof EffectInstance effect) {
            // Conditions only know the Effect they're from, so find which of its changes has it.
            change = Stream.concat(effect.getInstanceCost().stream(), effect.getInstanceEffectChanges().stream())
                .filter(c -> c.getInstanceConditions().contains(condition))
                .findFirst().map(c -> (ImmutableEffectStipulationObject) c).orElse(placing);
        }
        if (!(change instanceof ImmutableEffectChangeObject placingChange)) return m -> m;
        final int minus = placingChange.getStrengthInstance().getMin();
        return switch (placingChange.getTypeInstance()) {
            case PlaceMinusStrengthMaterialMin0, PlaceAnyAmount -> m -> Math.max(0, m - minus);
            case PlaceMinusStrengthMaterialNoMin -> m -> m - minus;
            default -> m -> m;
        };
    }

    /// Keeps only the zones that match {@code keep}, and the cards on them.
    private <T extends LivingObject> void keepOnZones(List<T> availableChoices, Predicate<ZoneInstance> keep) {
        final List<Position> zonePositions = state.getZones().stream().filter(keep).map(ZoneInstance::getInstancePosition).toList();
        availableChoices.removeIf(candidate -> zonePositions.stream()
            .noneMatch(position -> position.equalsWithoutRideState(candidate.getInstancePosition())));
    }

    /// @return true if a continuous of type {@code prevents} applies to {@code check}, so that change can't happen to it.
    public boolean isContinuousOn(LivingObject check, EffectChangeType prevents, List<ContinuousInstance> activeContinuous) {
        return isAnyContinuousOnObjectWith(check, activeContinuous, c -> c.effect().getTypeInstance() == prevents);
    }

    /** @return whether a card's placement condition includes MaterialAvailable, CountersAvailable, or HealthAvailable. Does not check activeContinuous. */
    private static boolean isPlacedUsingCards(LivingObject check) {
        return check.getInstancedPlaceCost().getInstanceConditions().stream()
            .anyMatch(effect -> ConditionType.isConditionForUse(effect.getTypeInstance()));
    }

    /** @return {@code True} if action is in/is an action.
     * @apiNote Checks {@code action's} change from, so returns true for any EffectObject in the attack. */
    public static boolean isAttack(ImmutableEffectObject action) {
        // Changes made by the match itself (e.g. damage from Flame Counters) aren't from an Effect.
        return action != null && action.getEffectFrom() != null
            && action.getEffectFrom().getTypeInstance() == EffectType.Action
            && action.getEffectFrom().getInstanceEffectChanges().stream()
            .anyMatch(e -> e.getTypeInstance().getSimultType() == SimultType.Damage);
    }

    /** @return if check is usable for placement, based on the given usedByEffectID. */
    private boolean isUsable(LivingObject check, int usedByEffectID) {
        return check.getUsedByEffectID().contains(usedByEffectID);
    }

    /// Only gets the cards referred to by the EffectChangeType.
    private List<? extends LivingObject> getUsableList(EffectChangeType used, LivingObject user, List<ContinuousInstance> activeContinuous) {
        return switch(used) {
            case PlaceUsingZonesYouControl -> state.field.getZones().stream()
                .filter(z -> z.getController() == user.getUser())
                .toList();
            case PlaceUsingYourCardsOnField -> state.field.getCards().stream()
                .filter(c -> c.getController() == user.getUser()).toList();
            case PlaceUsingHand, PlaceUsingHandOrWithEffect -> state.getCommander(user.getUser()).getHand().contents;
            case PlaceUsingDestroyed -> state.getCommander(user.getUser()).getDestroyedPile().contents;
            case PlaceUsingDiscard ->  state.getCommander(user.getUser()).getDiscardPile().contents;
            case PlaceUsingDisplaced ->  state.getCommander(user.getUser()).getDisplacedPile().contents;
            case PlaceUsingDeck -> state.getCommander(user.getUser()).getDeck().contents;
            case PlaceUsingDecisivePile -> state.getCommander(user.getUser()).getDecisivePile().contents;
            case PlaceUsingTarget -> state.getCards().stream()
                .filter(card -> {
                    if (card.getInstancePosition().getBoardLocation() == BoardLocation.FIELD)
                        return user.getTarget().stream().anyMatch(t -> t.isTarget(card));
                    else return user.getTarget().stream().anyMatch(t -> t.isTarget(card));
                }).toList();
            case PlaceUsingCardsOnField -> state.field.getCards();
            case PlaceUsingOpponentsCardsOnField -> state.field.getCards().stream()
                .filter(c -> c.getUser() == user.getUser().opponentOf()).toList();
            // Tokens which aren't placed using cards
            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.PlaceToken -> List.of();
            case EffectChangeType t when t.getDetail() instanceof ReplacementChange a -> getUsableList(a.getReplacing(), user, activeContinuous);
            default -> throw new IllegalArgumentException("Unimplemented \"Uses Cards\" EffectChangeType for getUsableList (" + used + ")");
        };
    }

    /// Only gets the cards referred to by the TargetType.
    private List<? extends LivingObject> getUsableList(TargetType used, LivingObject user, List<ContinuousInstance> activeContinuous) {
        return switch(used) {
            case PlacementCostCanBeMetByUsersFieldCards,
                 PlacementCostCanBeMetByUsersFieldCardsOrNormally -> state.field.getCards().stream()
                .filter(c -> c.getUser() == user.getUser()).toList();
            case PlacementCostCanBeMetByUsersCardsInHand,
                 PlacementCostCanBeMetByUsersCardsInHandOrNormally -> state.getCommander(user.getUser()).getHand().contents;
            case PlacementCostCanBeMetByUsersDestroyedCards -> state.getCommander(user.getUser()).getDestroyedPile().contents;
            case PlacementCostCanBeMetByUsersDiscardedCards ->  state.getCommander(user.getUser()).getDiscardPile().contents;
            case PlacementCostCanBeMetByUsersDisplacedCards ->  state.getCommander(user.getUser()).getDisplacedPile().contents;
            case PlacementCostCanBeMetByUsersDeck -> state.getCommander(user.getUser()).getDeck().contents;
            case PlacementCostCanBeMetByUsersDecisivePileCards -> state.getCommander(user.getUser()).getDecisivePile().contents;
            case PlacementCostCanBeMetByTargets ->
                state.getCards().stream()
                    .filter(card -> user.getTarget().stream().anyMatch(t -> t.isTarget(card))).toList();
            case PlacementCostCanBeMetByAnyFieldCards -> state.field.getCards();
            case PlacementCostCanBeMetByOpponentsFieldCards -> state.field.getCards().stream()
                .filter(c -> c.getUser() == user.getUser().opponentOf()).toList();
            case PlacementCostCanBeMetByUsersZones -> state.field.getZones().stream()
                .filter(z -> z.getUser() == user.getUser()).toList();
            default -> throw new IllegalArgumentException("Unimplemented \"Uses Cards\" target for getUsableList (" + used + ")");
        };
    }

    /* --- Effect Information Functions --- */
    /** @return whether the given EffectInstance deals damage to whatever it targets. */
    private boolean isDamagingToTarget(EffectInstance check) {
        return check.getInstanceEffectChanges().stream().anyMatch(e -> e.getTypeInstance().getDetail().has(ChangeDetail.DirectDamage.class));
    }

    /** @return the selfPlacementEffect of the given LivingObject, null otherwise. */
    private EffectChangeInstance getSelfPlacementEffect(LivingObject check) {
        for (EffectChangeInstance change : check.getInstancedPlaceCost().getInstanceEffectChanges()) {
            if (change.getTypeInstance() == EffectChangeType.selfPlacementEffect) {
                return change;
            }
        }
        return null;
    }

    /** @return the effectChange before the given change (or the change with the given condition), assuming that the user has their
     * previous change, otherwise returns null if the current change is the first change. */
    public static EffectChangeInstance getPreviousChange(ImmutableEffectStipulationObject currentChange, int effectsBack) {
        final LivingObject user = currentChange.getUser();
        final int checkID = currentChange.getEffectID();
        // Checking the user's instancedPlaceCost, then the user's EffectInstance
        for (EffectInstance effect : Stream.concat(Stream.ofNullable(user.getInstancedPlaceCost()), user.getInstancedEffects().stream()).toList()) {
            for (List<EffectChangeInstance> portion : List.of(effect.getInstanceCost(), effect.getInstanceEffectChanges())) {
                for (int i = effectsBack; i < portion.size(); i++) {
                    if (portion.get(i).getEffectID() == checkID
                        || portion.get(i).getInstanceConditions().stream().anyMatch(c -> c.getEffectID() == checkID))
                        return portion.get(i - effectsBack);
                }
            }
        }
        return null;
    }

    /** @return the VariableGameNum which denotes a card's written / modified material cost, heeding activeContinuous. */
    private VariableGameNum getMaterialPlaceCost(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return getAllMaterialChange(check, activeContinuous).get(1).getStrengthInstance(); // The first number mentioned is the material cost.
    }

    /** @return a list of every EffectChangeInstance which denotes a card's written / modified material cost,
     * heeding activeContinuous. */
    private List<EffectChangeInstance> getAllMaterialChange(LivingObject check, List<ContinuousInstance> activeContinuous) {
        List<EffectChangeInstance> materialChanges = new ArrayList<>();
        for (EffectChangeInstance change : check.getInstancedPlaceCost().getInstanceCost()) {
            switch (change.getTypeInstance()) {
                case PayMaterial, DisplaceMaterial,
                     DiscardMaterial, DestroyMaterial,
                     ReturnMaterialToHand, ShuffleMaterial,
                     SendMaterialToDecisiveDeck, AddRageCountersToMaterial ->
                    materialChanges.add(change);
            }
        }
        return materialChanges;
    }

    private List<EffectChangeInstance> getAllUsedChanges(LivingObject check, List<ContinuousInstance> activeContinuous) {
        List<EffectChangeInstance> materialChanges = new ArrayList<>();
        for (EffectChangeInstance change : check.getInstancedPlaceCost().getInstanceCost()) {
            switch (change.getTypeInstance()) {
                case DisplaceMaterial,
                     DiscardMaterial, DestroyMaterial,
                     ReturnMaterialToHand, ShuffleMaterial,
                     SendMaterialToDecisiveDeck, AddRageCountersToMaterial ->
                    materialChanges.add(change);
            }
        }
        return materialChanges;
    }

    /** @return the VariableGameNum that is the base material cost of the check, heeding activeContinuous. May be null. */
    private VariableGameNum getMaterialPaymentNum(LivingObject check, List<ContinuousInstance> activeContinuous) {
        final EffectChangeInstance materialEffect = getMaterialPayment(check, activeContinuous);
        if (materialEffect == null) return null;
        return materialEffect.getStrengthInstance();
    }

    /** @return the EffectChangeInstance that pays material cost for check, heeding activeContinuous. May be null. */
    private EffectChangeInstance getMaterialPayment(LivingObject check, List<ContinuousInstance> activeContinuous) {
        for (EffectChangeInstance change : check.getInstancedPlaceCost().getInstanceCost()) {
            if (change.getTypeInstance() == EffectChangeType.PayMaterial) {
                return change;
            }
        }
        return null;
    }

    /* --- Continuous Functions --- */
    /** @return {@code true} if the duration of a continuous should tick, based on the given {@code List<GameEvent> lastSimultaneous}.
     * If a duration is not legal, then it should just be removed from the list of duration without checking its ticks.
     * @param lastSimultaneous Some duration need to know what game events occur in order to know when to tick,
     *                         and since this should be called after every change, this must be the last simultaneous.
     */
    private boolean isDurationTick(ContinuousInstance duration,
                                   List<GameEvent> lastSimultaneous,
                                   List<ContinuousInstance> activeContinuous) {
        // A phase timing point lasts for its whole trigger chain, so only tick for reaching it, and not again for each Effect used there.
        if (duration.effect().getDurationInstance().getTicksOnInstance().stream().anyMatch(c -> isPhaseTiming(c.getTypeInstance()))
            && lastSimultaneous.stream().noneMatch(e -> e.info() instanceof EventInfo.NewMainTiming)) return false;

        if (duration.info().target().isEmpty()) { // If it has no target
            // Must target the state, so check tick condition without the target.
            List<LivingObject> targets = livingObjects;
            // Check each getTicksOn condition.
            for (ConditionInstance condition : duration.effect().getDurationInstance().getTicksOnInstance()) {
                if (!isEffectLegal(condition, activeContinuous, targets, 0)) {
                    return false; // If a tick condition is false, the duration doesn't tick.
                }
            }
        }
        else { // If it has a target
            List<? extends LivingObject> targets = duration.info().target().stream().toList();
            // Check each getTicksOn condition.
            for (ConditionInstance condition : duration.effect().getDurationInstance().getTicksOnInstance()) {
                if (!checkCondition(condition,
                    condition.getStrengthInstance().getValue(this, toController(duration.effect().getDurationInstance().getUser().getUser()), duration.effect().getDurationInstance(), activeContinuous),
                    targets, List.of(lastSimultaneous), activeContinuous, 0, false)) {

                    return false; // If a tick condition is false, the duration doesn't tick.
                }
            }
        }
        // Else, when every condition is true, it does tick.
        return true;
    }

    /** @return whether the given predicate matches with any in the given {@code List<ContinuousInstance>} affecting the change. */
    public boolean isAnyContinuousOnEffectWith(EffectObject check, List<ContinuousInstance> continuous, Predicate<ContinuousInstance> with) {
        return !getContinuousThatApplyOnEffect(check, continuous, with).isEmpty();
    }

    /** Abbreviation without filter. */
    public List<ContinuousInstance> getContinuousThatApplyOnEffect(ImmutableEffectObject check, List<ContinuousInstance> activeContinuous) {
        return getContinuousThatApplyOnEffect(check, activeContinuous, c -> true);
    }

    /**
     * @return every continuous from the list of given continuous that applies on the given EffectObject.
     * Applies AffectingType restrictions. Does not check for whether the continuous was already used on the object.
     */
    public List<ContinuousInstance> getContinuousThatApplyOnEffect(ImmutableEffectObject check, List<ContinuousInstance> activeContinuous, Predicate<ContinuousInstance> filter) {
        return activeContinuous.stream().filter(o -> filter.test(o) && isContinuousApplicableOnEffect(check, o))
            .toList();
    }

    public boolean isContinuousApplicableOnEffect(ImmutableEffectObject check, ContinuousInstance continuous) {
        // Must be able to affect the object
        return check.affectsThis().stream().anyMatch(e -> e.contains(continuous.effect().getTypeInstance()))
            // And must be targeting the owner of the change, if it has a target
            && continuous.info().target().map(LivingObject::getInstanceID).orElse(0) == check.getOwner().getInstanceID()
            // And must be have an EffectReference for the given change
            && continuous.info().as(ChangeInfo.EffectReference.class).map(c -> c.reference().getEffectID())
                .orElse(isChangeTypeAffectingEffect(continuous.effect().getTypeInstance(), check) ? // Or the type would affect the affect, if it doesn't have one.
                    check.getEffectID() : 0)
                    == check.getEffectID();
    }

    /** @return whether the given predicate matches with any in the given {@code List<ContinuousInstance>} affecting the object. */
    public boolean isAnyContinuousOnObjectWith(LivingObject check, List<ContinuousInstance> activeContinuous, Predicate<ContinuousInstance> with) {
        return !getContinuousThatApplyOnObject(check, activeContinuous, with).isEmpty();
    }

    /** Abbreviation without filter. */
    public List<ContinuousInstance> getContinuousThatApplyOnObject(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return getContinuousThatApplyOnObject(check, activeContinuous, e -> true);
    }

    /**
     * @return every continuous from the given list of continuous that applies on the given LivingObject.
     * Applies AffectingType restrictions.
     */
    public List<ContinuousInstance> getContinuousThatApplyOnObject(LivingObject check, List<ContinuousInstance> activeContinuous, Predicate<ContinuousInstance> filter) {
        return getContinuousThatApplyOnObjects(List.of(check), activeContinuous, filter);
    }

    /** @return every ConstantContinuous from the given list of continuous that applies on any of the given LivingObjects. */
    public List<ContinuousInstance> getContinuousThatApplyOnObjects(List<LivingObject> check, List<ContinuousInstance> activeContinuous, Predicate<ContinuousInstance> filter) {
        return activeContinuous.stream()
            .filter(o -> filter.test(o)
                && check.stream().anyMatch(l -> isContinuousApplicableOnObject(l, o)))
            .toList();
    }

    public boolean isContinuousApplicableOnObject(LivingObject check, ContinuousInstance continuous) {
        // o's type can affect l
        return check.affectsThis().stream().anyMatch(e -> e.contains(continuous.effect().getTypeInstance()))
            // o's target is on l
            && isContinuousTargetingObject(check, continuous);
    }

    /// @return Every continuous that targets the object, not checking affectingType.
    public List<ContinuousInstance> getContinuousThatTargetObject(LivingObject check, List<ContinuousInstance> activeContinuous) {
        return activeContinuous.stream().filter(c -> isContinuousTargetingObject(check, c)).toList();
    }

    /** @return Whether the info from the given continuous has {@code check} as a target. */
    public boolean isContinuousTargetingObject(LivingObject check, ContinuousInstance activeContinuous) {
        return activeContinuous.info().target().map(LivingObject::getInstanceID).orElse(0) == check.getInstanceID();
    }

    private long numOfContinuousTypeOnState(EffectChangeType check, List<ContinuousInstance> activeContinuous) {
        return getStateContinuous(activeContinuous).stream().filter(e -> e.effect().getTypeInstance() == check).count();
    }

    /// @return every continuous from the list that affects the gamestate.
    private List<ContinuousInstance> getStateContinuous(List<ContinuousInstance> activeContinuous) {
        return activeContinuous.stream().filter(e ->
            e.effect().getTypeInstance().getAffectingType().contains(AffectingType.State)).toList();
    }

    /** @return activeConstantContinuous plus any optional continuous which affect the given EffectObject. */
    private List<ContinuousInstance> getActiveOptionalContinuous(ImmutableEffectObject effect,
                                                                 List<ContinuousInstance> activeConstantContinuous,
                                                                 List<GameEvent> eventList) {
        if (effect == null) return activeConstantContinuous;
        List<LivingObject> toTest = livingObjects;
        List<ContinuousInstance> allContinuous = new ArrayList<>(activeConstantContinuous);
        for (EffectInstance chosenContinuous : getInstancedEffects().stream() // For every change
            .filter(e -> e.getTypeInstance() == EffectType.Continuous && e.isOptionalInstance() // That is an optional continuous,
                && isEffectLegal(e, activeConstantContinuous, toTest) // Legal,
                && !getContinuousThatApplyOnEffect(effect, e.getInstanceEffectChanges().stream() // and applicable to the change
                .map(c -> new ContinuousInstance(c, // Map to a new continuous for the getContinuous check
                    ChangeInfo.ContinuousInfo(effect.getOwner(), ChangeInfo.None()))).toList()) // No info since the check is whether it applies
                .isEmpty() // (There's some change of the change that applies to the given change)
            ).toList()) {

            // If the commander chooses to use it
            if (getPlayerOption(toController(chosenContinuous.getUser().getUser()), new Chooseable.GameChoice(chosenContinuous, EventInfo.none()))) {
                boolean resolved = true;
                // Pay the cost
                for (EffectChangeInstance change : chosenContinuous.getInstanceCost()) {
                    if (!resolveChanges(List.of(change), livingObjects, eventList, null).isEmpty()) { // Empty being successful
                        // So if it wasn't
                        resolved = false;
                        eventList.add(GameEvent.failed(state, change)); // Add that the change failed to EventList
                        break;
                    }
                }
                // Else if it resolved
                if (resolved) { // Resolve every change in the effect portion
                    for (EffectChangeInstance change : chosenContinuous.getInstanceEffectChanges()) {
                        ChangeInfo.ContinuousInfo continuousInformation = getContinuousInformation(change, effect.getOwner(), change.getStrengthInstance()
                                .getValue(this, toController(change.getUser().getUser()), change, allContinuous), effect, null);
                        final Chooseable.GameChoiceChange continuousChange = new Chooseable.GameChoiceChange(change, continuousInformation);
                        resolveSingleChange(continuousChange, change.getTypeInstance(), List.of(continuousChange), eventList, activeConstantContinuous);
                        // Add it to the list of continuous
                        allContinuous.add(new ContinuousInstance(change, continuousInformation));
                    }
                }
            }
        }

        // Since resolving effects changes the state, it changes instanced attributes, so they need to be updated.
        // This is called for every change, so skip it if nothing has changed since they were last updated.
        if (changedSinceContinuous) resolveContinuous(eventList);

        return allContinuous;
    }

    /** @return the current list of active EffectChangeInstance that are Continuous or in the list
     * of the state's continuous with duration, except Optional Continuous.
     * @param justHappened Required for target resolution. May also be lastSimultaneous.
     */
    List<ContinuousInstance> getActiveContinuous(List<List<GameEvent>> justHappened) {
        final List<ContinuousInstance> allContinuous = new ArrayList<>();
        final List<LivingObject> toTest = livingObjects;
        livingObjects // Returns LivingObjects in decreasing priority
            .stream().map(LivingObject::getInstancedEffects).flatMap(List::stream)
            .filter(e -> e.getTypeInstance() == EffectType.Continuous // For every continuous change
            && !e.isOptionalInstance() // That is not optional
            && isEffectLegal(e, allContinuous, toTest)) // And that is legal
            .map(EffectInstance::getInstanceEffectChanges) // for every effect change in the effect portion
            .flatMap(List::stream)
            .forEach(
                e -> {
                    if (e.getTypeInstance() == EffectChangeType.Rideable) {
                        // A rideable effect's targets are the cards that it can ride, and references the cost to be paid to ride.
                        // However, the rideable continuous should only be on the card with the rideable effect
                        allContinuous.add(
                            new ContinuousInstance(e, getContinuousInformation(e, e.getUser(), 1, null,
                                ChangeInfo.EffectReferences(e.getEffectFrom().getInstanceCost().stream().map(ChangeInfo::EffectReference).toList())))
                        );
                    }
                    else allContinuous.addAll(
                        findChoicesFromList(LivingObject.class, toTest, e, allContinuous, justHappened) // Find every target
                            .stream()
                            .map(target -> {
                                ContinuousInstance instance = new ContinuousInstance( // Make a continuous for each
                                    e, getContinuousInformation(e, target, e.getStrengthInstance()
                                    .getValue(this, toController(e.getUser().getUser()), e, target, allContinuous), null, null));
                                if (isContinuousApplicableOnObject(target, instance)) {
                                    return instance;
                                }
                                return null;
                            })
                            .filter(Objects::nonNull)
                            .toList());
                }
            );
        return Stream.of(allContinuous, state.durationContinuous)
            .flatMap(List::stream)
            .sorted(Comparator.comparingInt(e -> -e.effect().getUser().getPriority()))
            .toList();
    }

    /**
     * @return the list of information needed by resolveSingleChange to resolve a continuous change.
     * @param target May be null for effects which only the state.
     * @param effectInResponse refers to the change the continuous is being checked against, important for
     *                         optional continuous.
     *                         May be null if there's no change, which forbids some continuous.
     * @param durationInfo refers to the info of effects with duration, which occurs in {@code ResolveSingleChange()}.
     *                     Every change that has a duration becomes a continuous. Set to this null if not used in
     *                     {@code ResolveSingleChange()}.
     * @throws IllegalArgumentException if there's no valid information to assign the given change to.
     * @throws NoSuchElementException if required information is not found in {@code givenInfo}
     */
    private ChangeInfo.ContinuousInfo getContinuousInformation(ImmutableEffectChangeObject change, LivingObject target, int strength,
                                                               ImmutableEffectObject effectInResponse, ChangeInfo durationInfo) {
        final EffectChangeType currentType = change.getTypeInstance();
        return switch(currentType) {
            // --- State Effects (Don't need additional info) ---
            case AddDrawPhase, AddBuildPhase, AddCombatPhase, AddAftermathPhase,
                 SkipDrawPhase, SkipBuildPhase, SkipCombatPhase, SkipAftermathPhase, SkipCurrentPhase,
                 RemoveDrawPhase, RemoveBuildPhase, RemoveCombatPhase, RemoveAftermathPhase, RemoveCurrentPhase ->
                ChangeInfo.ContinuousInfo(
                    null,
                    ChangeInfo.None()
                );

            case GainTriggerOpportunity ->
                ChangeInfo.ContinuousInfo(
                    target, // Targets the commander to gain the trigger opportunity
                    ChangeInfo.None()
                );

            // --- Don't need more info than target ---
            case Negate, HalveDamageOn, DoubleDamageOf,
                 Displace, DisplaceMaterial,
                 NotShroudable, MustShroudWhenPlaced, pass ->
                ChangeInfo.ContinuousInfo(
                    target,
                    ChangeInfo.None()
                );
            // --- Needs target and strength ---
            case // Commander effects target the commander
                Production, IncreaseHandSize, IncreaseDamagePerCardDrawn,
                // Gain effects can be done on anything
                GainOverclocked, GainImmobile ->
                ChangeInfo.ContinuousInfo(
                    target,
                    ChangeInfo.Strength(strength)
                );
            // Replacements of a negation are on the card that would be negated. The negation checks for them as it resolves.
            case YouWouldNegateTargetAddThisCardToHand, WouldBeNegatedExceptByContinuousDestroyThisCard ->
                ChangeInfo.ContinuousInfo(
                    target,
                    ChangeInfo.None()
                );
            case ExcavateAddSiGNLtoExcavatedCardBeforeShuffle -> {
                if (!(effectInResponse instanceof EffectChangeInstance))
                    throw new IllegalArgumentException("Continuous " + change.getTypeInstance() + " cannot be made with " + effectInResponse + " (Not an EffectChangeInstance)");
                yield ChangeInfo.ContinuousInfo(
                    target,
                    ChangeInfo.EffectReference(effectInResponse)
                );
            }
            case RemoveEffect, NegateOneEffect, ResetTimesUsed  -> {
                if (effectInResponse == null)
                    throw new IllegalArgumentException("Continuous " + change.getTypeInstance() + " cannot be made without an effectReference.");
                yield ChangeInfo.ContinuousInfo(
                    target,
                    ChangeInfo.EffectReference(effectInResponse)
                );
            }
            case CopyTargetsName -> {
                ChangeInfo.OnTarget copyTargetInfo = durationInfo.as(ChangeInfo.OnTarget.class).orElseThrow();
                yield ChangeInfo.ContinuousInfo(
                    copyTargetInfo.target().as(LivingObject.class).orElseThrow(),
                    copyTargetInfo.payload()
                );
            }

            // These are living object targets, so just need strength.
            case EditOpenMindTokenToBeForAnyToken, // (TargetType in effectChange OpenMindToken -> Token)
                 DamagingCardRequirementAutoMet, // (Change typeInstance to TRUE)
                 WhileDestroyedActivatableAlsoUsableWhileDiscarded,// (while destroyed -> while destroyed / discarded)
                 TriggerCanBeUsedInHand, // (Position Condition Before -> condition / On Field)
                 ActivatableCanBeUsedInHand // (Position Condition Before -> condition / On Field)
            -> ChangeInfo.ContinuousInfo(
                target,
                ChangeInfo.Strength(strength)
            );

            // The declaration is determined by the strength of the effect.
            // The target should be the card using the declaration. But it could not be.
            case DeclareAttribute -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredAttribute.class).orElseThrow()
            );
            case DeclareDirection -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredDirection.class).orElseThrow()
                );
            case DeclareLane, DeclareThisLane, DeclareFile, DeclareThisFile -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredZones.class).orElseThrow()
            );
            case DeclareOwnPile, DeclareOpponentsPile, DeclareBothPiles -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredPile.class).orElseThrow()
            );
            case DeclareName, DeclareNonUniqueName -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredName.class).orElseThrow()
            );
            case DeclareNum -> ChangeInfo.ContinuousInfo(
                target,
                durationInfo.as(ChangeInfo.DeclaredNum.class).orElseThrow()
            );

            // When rideable is made into a continuous, it targets the card that can be ridden.
            case Rideable ->
                ChangeInfo.ContinuousInfo(
                    target,
                    durationInfo.as(ChangeInfo.EffectReferences.class).orElseThrow()
                );

            // The choice made when it resolved, however it was chosen.
            case EffectChangeType t when t.getDetail() instanceof ChangeDetail.Choice
                || t.getDetail() instanceof ChangeDetail.Random(EffectChangeType from) && from.getDetail() instanceof ChangeDetail.Choice
                || t.getDetail() instanceof ChangeDetail.OpponentControls(EffectChangeType by) && by.getDetail() instanceof ChangeDetail.Choice ->
                ChangeInfo.ContinuousInfo(
                    target,
                    durationInfo.as(ChangeInfo.Nums.class).orElseThrow()
                );

            default -> throw new IllegalArgumentException(change + " is not implemented in GetContinuousInformation.");
        };
    }
    /**
     * <p>{@code TriggersCanBeUsedInHand} doesn't have some "Trigger" targetType, since TargetType only apply to
     * LivingObject. Thus, this function returns whether the EffectChangeType affects the given EffectObject.
     * <p>Effects this returns true to applies to effects which the type *would change*. For {@code TriggersCanBeUsedInHand},
     * it would only apply if {@code target} is a trigger, and not usable in hand. </p>
     * @return {@code True} if {@code type} affects {@code target} and would change {@code target}.
     * @apiNote Use to check if a continuous that doesn't have an EffectReference can be used on a change.
     */
    public boolean isChangeTypeAffectingEffect(EffectChangeType type, ImmutableEffectObject target) {
        return type.getDetail().as(ChangeDetail.AffectsEffect.class)
            .map(e -> e.whenAffecting().test(target)).orElse(false);
    }

    /* --- Just Happened functions --- */
    /** @return whether the predicate is matched with GameEvent in the state's JustHappened. */
    private boolean justHappened(Predicate<? super GameEvent> condition) {
        return justOccursInGameEvents(condition, state.justHappened);
    }

    /** @return the number of times the predicate is matched with GameEvent in the state's JustHappened. */
    private int justHappenedNum(Predicate<? super GameEvent> condition) {
        return justOccursInGameEventsNum(condition, state.justHappened);
    }

    /** @return whether the predicate is met for any GameEvent in the current phase. */
    private boolean justHappenedThisPhase(Predicate<? super GameEvent> condition) {
        return justOccursInGameEvents(condition, room.getLog().currentPhase());
    }

    /** @return whether the predicate is met for any GameEvent in the current turn. */
    private boolean justHappenedThisTurn(Predicate<? super GameEvent> condition) {
        return occursInList(room.getLog().getLog(state.turn).stream().flatMap(List::stream).toList(), condition);
    }

    /** @return whether the predicate is met for any GameEvent over the entire game. */
    private boolean justHappenedThisGame(Predicate<? super GameEvent> condition) {
        return occursInList(room.getLog().getLog().stream().flatMap(List::stream).toList(), condition);
    }

    /** @return whether the predicate is met for any GameEvent over the most recent simultaneous effects. */
    private boolean justHappenedLastSimultaneous(Predicate<? super GameEvent> condition) {
        return occursInList(getCurrentSimultaneous(), condition);
    }

    /** @return the number of times the predicate is met for the most recent simultaneous effects. */
    private int justHappenedLastSimultaneousNum(Predicate<? super GameEvent> condition) {
        return Math.toIntExact(getCurrentSimultaneous().stream().filter(condition).count());
    }

    /** @return whether the predicate is met for any GameEvent in the given {@code List<List<GameEvent>>}. */
    public static boolean justOccursInGameEvents(Predicate<? super GameEvent> condition, List<List<GameEvent>> check) {
        // Plain loops, since this is called for almost every Effect and the log is long.
        for (List<GameEvent> simultaneous : check) {
            for (GameEvent event : simultaneous) if (condition.test(event)) return true;
        }
        return false;
    }

    /** @return whether the number of times the predicate is met for any GameEvent in the given {@code List<List<GameEvent>>}. */
    public static int justOccursInGameEventsNum(Predicate<? super GameEvent> condition, List<List<GameEvent>> check) {
        return numOccursInList(check.stream().flatMap(List::stream).toList(), condition);
    }

    /** @return every {@code GameEvent} in check that matches the given condition. */
    public static List<GameEvent> getJustOccursInGameEvents(Predicate<? super GameEvent> condition, List<List<GameEvent>> check) {
        return check.stream().flatMap(List::stream).filter(condition).toList();
    }

    /** @return the end of the log, going towards the start, until the StartOfResolution. */
    private List<List<GameEvent>> getLogUntilStartResolution() {
        return getLogUntil(g -> g.stream().anyMatch(e -> e.info().has(EventInfo.StartOfResolution.class)));
    }

    /** @return the end of the log, going towards the start, until stopAt is met, including the event, multiple if simultaneous, that met stopAt. */
    private List<List<GameEvent>> getLogUntil(Predicate<List<GameEvent>> stopAt) {
        List<List<GameEvent>> events = new ArrayList<>();
        for (int i = room.getLog().getLog().size() - 1; i > 0; i--) {
            events.add(room.getLog().getLog().get(i));
            if (stopAt.test(room.getLog().getLog().get(i))) break;
        }
        return events;
    }

    /* --- Helper Functions --- */
    /** @return all GameEvent from the log's most recent simultaneous event. */
    public List<GameEvent> getCurrentSimultaneous() {
        return room.getLog().getLog().getLast();
    }

    /** @return the Controller associated with the given SideID. */
    private Controller toController(SideID side) {
        if (side == null || side == SideID.NEUTRAL) return null;
        return side == SideID.ONE ? room.getController1() : room.getController2();
    }

    /** @return the Controller associated with the given LivingObject's user. */
    private Controller toController(LivingObject from) {
        return toController(from.getUser());
    }

    /** @return the CommanderInstance associated with the given LivingObject's user. */
    private CommanderInstance toCommander(LivingObject from) {
        return state.getCommander(from.getUser());
    }

    /** @return the SideID associate with the given Controller. */
    private SideID toSideID(Controller controller) {
        if (room.getController1() == controller) return SideID.ONE;
        return SideID.TWO;
    }

    /// @return every {@code List<T>} of size n from the Cartesian product of the {@code list}, filtered by the filer.
    /// @param n cannot be less than 0
    public static <T> List<List<? extends T>> getNInList(List<? extends T> list, int n, Predicate<List<? extends T>> filter) {
        if (n < 0) throw new IllegalArgumentException("Size of list for getNInList (" + n + ") cannot be less than 0.");
        List<List<? extends T>> result = new ArrayList<>();
        generate(list, n, new ArrayList<T>(), result, filter);
        return result;
    }

    /// Helper function for getNInList
    private static <T> void generate(List<? extends T> list, int n, List<T> current, List<List<? extends T>> result, Predicate<List<? extends T>> filter) {
        if (current.size() == n) {
            if (filter.test(current)) result.add(new ArrayList<>(current));
            return;
        }

        for (int i = 0; i < list.size(); i++) {
            current.add(list.get(i));
            generate(list, n, current, result, filter);
            current.removeLast();
        }
    }

    /// @return Every permutation of the given list under n's size that matches the filter.
    /// @param n Determines the maximum size of the returned {@code Lists}. Cannot be less than 0.
    /// @param filter Only {@code lists} that pass the filter test are returned.
    public static <T> List<List<T>> getPermutations(List<T> list, int n, Predicate<List<T>> filter) {
        if (n < 0) throw new IllegalArgumentException("Size of list for getPermutations (" + n + ") cannot be less than 0.");
        List<List<T>> result = new ArrayList<>();
        backtrack(result, new ArrayList<>(list), 0, list, n, filter);
        return result;
    }

    /// Helper function for permute
    private static <T> void backtrack(List<List<T>> result, List<T> current, int start, List<T> original, int n, Predicate<List<T>> filter) {
        if (filter.test(current)) {
            result.add(new ArrayList<>(current));
        }
        if (current.size() == n || current.size() == original.size()) { return; }

        for (int i = start; i < original.size(); i++) {
            Collections.swap(current, start, i);
            backtrack(result, current, start + 1, original, n, filter);
            Collections.swap(current, start, i);
        }
    }

    /** @return true the given predicate of T is met by any T in the given list. */
    public static <T> boolean occursInList(List<T> events, Predicate<? super T> condition) {
        return events.stream().anyMatch(condition);
    }

    /** @return the number of times a given predicate of T is met by elements of T in the list. */
    public static <T> int numOccursInList(List<T> events, Predicate<? super T> condition) {
        return Math.toIntExact(events.stream().filter(condition).count());
    }

    /** @return true if some subset of values sums exactly to target, without any duplicate of values. */
    public static boolean canMakeExactSum(List<Integer> values, int target) {
        if (target <= 0) return false;
        boolean[] reachable = new boolean[target + 1];
        reachable[0] = true;
        for (int v : values) {
            if (v <= 0 || v > target) continue;
            for (int s = target; s >= v; s--) {
                if (reachable[s - v]) reachable[s] = true;
            }
            if (reachable[target]) return true;
        }
        return false;
    }

    /** @return An empty optional if {@code obj} does not match. */
    public static <T extends LivingObject> Optional<T> ensureMatches(Class<T> type, LivingObject obj) {
        return type.isInstance(obj) ? Optional.of(type.cast(obj)) : Optional.empty();
    }

    /** @return every object in the list whose class matches with the given class. */
    public static <T extends LivingObject> List<T> ensureMatches(Class<T> type, List<? extends LivingObject> check) {
        List<T> matchingObjects = new ArrayList<>();
        for (LivingObject l : check) {
            ensureMatches(type, l).ifPresent(matchingObjects::add);
        }
        return matchingObjects;
    }
}
