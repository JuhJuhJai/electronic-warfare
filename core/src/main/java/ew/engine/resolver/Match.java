package ew.engine.resolver;

import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardType;
import ew.playerData.Commander;
import ew.playerData.Deck;
import ew.engine.board.*;
import ew.engine.cards.effects.*;
import ew.server.ControllerInstance;
import ew.server.GameResult;
import ew.server.GameResultType;
import ew.server.Room;

import java.security.SecureRandom;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.random.RandomGenerator;

/**
 * Creates a gamestate and returns the winning commander after starting.
 * Rule authority partly split with VariableGameNum.
 */
public class Match {
    final Room room;
    final GameState state;
    final long matchID;
    final SecureRandom random;
    final MatchFormat format = MatchFormat.STANDARD; // Eventually change to be set in the constructor.
    boolean gameOver = false;

    private ControllerInstance sideIDtoController(SideID side) {
        if (side == SideID.NEUTRAL) return null;
        return side == SideID.ONE ? room.getController1() : room.getController2();
    }

    /** Standard Match. */
    public Match(Room room, long matchID, RandomGenerator random, Commander player1, Deck player1Deck, Commander player2, Deck player2Deck) {
        this.room = room;
        this.matchID = matchID;
        this.random = (SecureRandom) random;
        state = new GameState(format, player1, player1Deck, player2, player2Deck);
    }

    /** Returns the game result of the match. */
    public GameResult start() {
        // Setup. No cards can do anything yet.
        state.getCommander(SideID.ONE).shuffleDeck(random.nextLong());
        state.getCommander(SideID.TWO).shuffleDeck(random.nextLong());
        // Both players choose a card to add with <= 6 material cost or draw 1 card.


        // Both players draw 4 cards.


        // Both players can retry.


        // Game Begins.
        while(!gameOver) {
            for (Phase phase : state.getPhaseOrderInstance()) {
                switch (phase) {
                    case DRAW -> {
                        // If another draw phase already occurred, then don't increase the turn count
                        if (!justHappenedThisTurn(EffectChangeType.BeginDrawPhase, state.getTurn())) state.setTurn(state.getTurn() + 1);

                        systemChange(EffectChangeType.GainCollectionMaterial);
                        systemChange(EffectChangeType.BeginDrawPhase);
                        resolveTriggerChains();

                        // Don't draw on the first turn
                        if (state.getTurn() != 1) { systemChange(EffectChangeType.DrawPhaseDraw); }
                        systemChange(EffectChangeType.EndDrawPhase);
                        resolveTriggerChains();
                    }

                    case BUILD -> {
                        systemChange(EffectChangeType.BeginBuildPhase); // Includes giving knowledge of which commander has the first opportunity
                        resolveTriggerChains();

                        while (noConsecutivePasses()) {
                            systemChange(EffectChangeType.CommanderOpportunity); // Includes the commander with the opportunity spending it (using an activatable / passing)
                            resolveTriggerChains();
                        }

                        systemChange(EffectChangeType.EndBuildPhase);
                        resolveTriggerChains();
                    }

                    case COMBAT -> {
                        systemChange(EffectChangeType.BeginCombatPhase);
                        resolveTriggerChains();

                        while (hasAvailableLanes()) {
                            systemChange(EffectChangeType.CommanderLaneSelection); // also sets the next commander to choose a lane
                            resolveTriggerChains();
                            systemChange(EffectChangeType.CommanderActionListSelection);
                            while (hasAvailableActions()) {
                                systemChange(EffectChangeType.DoNextAction);
                                resolveTriggerChains();
                            }
                        }

                        systemChange(EffectChangeType.EndCombatPhase);
                        resolveTriggerChains();
                    }

                    case AFTERMATH -> {
                        systemChange(EffectChangeType.BeginAftermathPhase);
                        resolveTriggerChains();

                        systemChange(EffectChangeType.CommanderAftermathMovement);
                        resolveTriggerChains();

                        systemChange(EffectChangeType.CheckForWin);
                        if (state.getGameResult() != null) return state.getGameResult();

                        systemChange(EffectChangeType.AftermathDiscard);
                        systemChange(EffectChangeType.EndAftermathPhase);
                        resolveTriggerChains();
                    }
                }
            }
        }
        return new GameResult(
            List.of(room.getController1().getCommander(), room.getController2().getCommander()),
            List.of(GameResultType.ABANDONED, GameResultType.ABANDONED)
        );
    }

    /**
     * Abbreviation for resolveGameChoice with zero strength and no target.
     */
    private void systemChange(EffectChangeType changeType) {
        final EffectChangeInstance effectChange = new EffectChangeInstance(EffectChange.system(changeType), null, state.getEffectID(), null);
        resolveGameChange(List.of(
                new GameChoiceChange(
                    effectChange,
                    (List<LivingObject>) null,
                    null)),
            getActiveOptionalContinuous(effectChange, getActiveConstantContinuous()));
    }

    /**
     * Returns true unless the last two opportunities to play have been passed. Sets the state's firstToPass when it returns false.
     */
    private boolean noConsecutivePasses() {
        room.getLog().getLog(state.getTurn())
    }

    /** Returns true unless no lanes are available for selection during the combat phase */
    private boolean hasAvailableLanes() {

    }

    /** Returns true unless there's no more actions in either commander's action list */
    private boolean hasAvailableActions() {

    }

    /**
     * Given a list of ActiveContinuous, resolves effects that occur after each effect.
     * a) Sending destroyed cards on the field to the Destroyed Pile of its owner;
     * b) Undoing effects with duration;
     */
    private void resolveAfterTiming(List<EffectChangeInstance> activeContinuous) {

    }

    /**
     * Given a list of ActiveContinuous, resolves effects that occur after each effectChange.
     * a) Moving the position fieldState of rode cards who no longer have a rider to ZONE rather than RODE;
     * b) Setting CommanderVis per cardInstance;
     * c) Resetting defined / declared values on living objects;
     * d) Updating the user of living objects back to controller / owner;
     * e) Resetting searched / excavated / used state;
     */
    private void resolveAfterChange(List<EffectChangeInstance> activeContinuous) {

    }

    /**
     * Given a gameChoiceChange (several if simultaneous) in priority order, resolves that change's effect on the gamestate.
     * ActiveContinuous may include an optional continuous whose effect has been chosen to be used.
     */
    private void resolveGameChange(List<GameChoiceChange> choice, List<EffectChangeInstance> allActiveContinuous) {
        choice.sort(Comparator.comparing(effect -> effect.getChange().getType().simultNum()));

        List<GameEvent> eventList = new ArrayList<>();

        for (GameChoiceChange change : choice) { // this can't be advanced, if there's a simultaneous effect with the same simultNum, must pretend that it's happening at the same time.
            final List<LivingObject> changeTargets = change.getTarget();

            if (change.getChange().getOwner() == null) { // It's the match making the change
                switch(change.getChange().getType()) {
                    case BeginDrawPhase -> {
                        state.setPhase(Phase.DRAW);
                        state.setTimingPoint(TimingPoint.D0);
                    }

                    case EndDrawPhase -> {
                        state.setTimingPoint(TimingPoint.D1);
                    }

                    case BeginBuildPhase -> {
                        state.setPhase(Phase.BUILD);
                        state.setTimingPoint(TimingPoint.B0);
                    }

                    case EndBuildPhase -> {
                        state.setTimingPoint(TimingPoint.B3);
                    }

                    case BeginCombatPhase -> {
                        state.setPhase(Phase.COMBAT);
                        state.setTimingPoint(TimingPoint.C0);
                    }

                    case EndCombatPhase -> {
                        state.setTimingPoint(TimingPoint.C4);
                    }

                    case BeginAftermathPhase -> {
                        state.setPhase(Phase.AFTERMATH);
                        state.setTimingPoint(TimingPoint.A0);
                    }

                    case EndAftermathPhase -> {
                        state.setTimingPoint(TimingPoint.A2);
                    }

                    default -> throw new IllegalArgumentException("EffectChangeType not usable on Gamestate.");
                }
                eventList.add(new GameEvent(state, change.getChange()));
            }

            // For LivingObject effects. Echo Counters not implemented.
            else {
                if (!(changeTargets == null || changeTargets.isEmpty())) {
                    final LivingObject user = change.getChange().getUser();
                    for (LivingObject target : change.getTarget()) {
                        final BoardLocation boardLocation = target.getPosition().getBoardLocation();
                        try {
                            switch (change.getChange().getType()) {
                                case Target -> {
                                    if (boardLocation == BoardLocation.FIELD
                                        || boardLocation == BoardLocation.COMMANDER_ONE
                                        || boardLocation == BoardLocation.COMMANDER_TWO) {

                                    }
                                }

                                case Place -> {
                                    final CardInstance cardToPlace = state.getCard(change.getChoiceInfo().get(0));

                                }

                                case PlaceUsingHand -> {
                                    final CardInstance cardToPlace = state.getCard(change.getChoiceInfo().get(0));
                                    final List<CardInstance> cardsUsed = new ArrayList<>();
                                    for (int i = 1; i < change.getChoiceInfo().size(); i++) {
                                        cardsUsed.add(state.getCard(change.getChoiceInfo().get(i)));
                                    }
                                    final int numCardsUsed = cardsUsed.size();

                                }

                                case Damage -> {
                                    if (boardLocation != BoardLocation.FIELD)
                                        throw new IllegalStateException(target + " isn't on the field to be dealt damage.");
                                    int damage = change.getChoiceInfo().get(0);
                                    final int startingDamage = damage;

                                    // Fortification Counter Clause
                                    int damageReduced = 0;
                                    if (change.getChange().getChangeFrom().getType() == EffectType.Action) {
                                        while (damage > 1 && target.getCounters().contains(CounterType.Fortification)) {
                                            target.removeCounter(CounterType.Fortification, 1);
                                            damage--;
                                            damageReduced++;
                                        }
                                    }

                                    final int newHealth = target.getHealthInstance() - damage;
                                    target.setHealthInstance(newHealth);

                                    eventList.add(new GameEvent(state,
                                        change.getChange(),
                                        target,
                                        List.of(
                                            startingDamage, // original damage
                                            damage, // actual damage
                                            newHealth, // new health of the thing
                                            damageReduced // damage reduced by fortification
                                        ),
                                        target.getCommanderOneVis(),
                                        target.getCommanderTwoVis()
                                    ));
                                }

                                case Restore -> {
                                    if (boardLocation != BoardLocation.FIELD)
                                        throw new IllegalStateException(target + " isn't on the field to be restored.");
                                    int restoration = change.getChoiceInfo().get(0);
                                    final int startingRestoration = restoration;

                                    // Infection Counter Clause
                                    final int reverseRestoration = Math.abs(restoration) * -1;
                                    int infectionReduction = 0;
                                    while (restoration >= reverseRestoration && target.getCounters().contains(CounterType.Infection)) {
                                        target.removeCounter(CounterType.Infection, 1);
                                        restoration--;
                                        infectionReduction++;
                                    }

                                    final int newHealth = target.getHealthInstance() + restoration;
                                    target.setHealthInstance(newHealth);

                                    eventList.add(new GameEvent(state,
                                        change.getChange(),
                                        target,
                                        List.of(
                                            startingRestoration, // original restoration
                                            restoration, // actual restoration
                                            newHealth, // new health of the thing
                                            infectionReduction // restoration reduced by infection
                                        ),
                                        target.getCommanderOneVis(),
                                        target.getCommanderTwoVis()
                                    ));
                                }

                                // Inherent Counters
                                case AddFortificationCounters -> {
                                    target.addCounter(CounterType.Fortification, change.getChoiceInfo().get(0));
                                }

                                // NonInherent Counters
                                case AddEnergyCounters -> {
                                    target.addCounter(CounterType.Energy, change.getChoiceInfo().get(0));
                                }

                                default ->
                                    throw new IllegalArgumentException("EffectChangeType not usable on LivingObject.");
                            }
                        } catch (RuntimeException e) {
                            System.out.println(e + "\n" + Arrays.toString(e.getStackTrace()));
                        }
                    }
                }
                else { // The effect has no targets, thus it can't be used, and the log must add that it wasn't used.
                    eventList.add(new GameEvent(state,
                        change.getChange(),
                        null,
                        null,
                        change.getChange().getUser().getCommanderOneVis(),
                        change.getChange().getUser().getCommanderTwoVis()
                    ));
                }
                resolveAfterChange(allActiveContinuous);
            }
        }
        state.addJustHappened(eventList);
    }

    /**
     * Resolves trigger chain rules, which are as follows:
     * When a timing point is reached, check for any triggers whose conditions are true. Those triggers are "met".
     * Commanders alternate choices for which trigger they own that has been met which they want to resolve.
     * The commander who chooses first is the one who has the first opportunity to play this turn.
     * If a commander doesn't have any met triggers, then their opponent resolves any of theirs.
     * If neither commander has any met triggers, or all triggers that remain are strategic and they aren't chosen, then the trigger chain ends.
     * At the end of the trigger chain, remove all that's "Just happened"
     * For the purpose of this, placed effects are triggers whose condition is "If this card is placed [cost] -> [effect]"
     */
    private void resolveTriggerChains() {
        List<EffectChangeInstance> c = getActiveConstantContinuous();
        List<EffectInstance> metEffects = getAvailableEffects(c);
        if (metEffects.isEmpty()) return;


        state.setBetweenEffects(true);

        state.setBetweenEffects(false);


        state.clearJustHappened();
    }

    /**
     * Returns the choice a commander chooses from a list of gameChoiceChanges.
     * Automatically returns the first option if there's only one option for a legalChoice.
     */
    private GameChoiceChange getPlayerChangeChoice(ControllerInstance controller, List<GameChoiceChange> legalChoices) throws InterruptedException {
        if (legalChoices.size() == 1 && legalChoices.get(0).effect.getType() != EffectChangeType.Target) return legalChoices.get(0);
        return controller.addEffectChoice(legalChoices);
    }

    /**
     * Given a GameChoice, returns a list of list of list of gameChoiceChanges,
     * where the first list denotes whether it's the cost or effect of the gameChoice,
     * the second list is one choice,
     * and the third list is every possible choice for that choice.
     * Effects are resolved through GameChoiceChange.
     */
    private List<List<List<GameChoiceChange>>> getGameChoiceChanges(GameChoice gameChoice, List<EffectChangeInstance> activeConstantContinuous) {
        final List<List<List<GameChoiceChange>>> gameChoiceChanges = new ArrayList<>();

        for (List<EffectChangeInstance> e : List.of(gameChoice.getEffect().getInstanceCost(), gameChoice.getEffect().getInstanceEffectChanges())) {
            final List<List<GameChoiceChange>> effectSegment = new ArrayList<>(); // each effect change has several options

            for (EffectChangeInstance change : e) {
                effectSegment.add(getChoices(change, getActiveOptionalContinuous(change, activeConstantContinuous)));
            }
            gameChoiceChanges.add(effectSegment);
        }
        return gameChoiceChanges;
    }

    /** Returns a list of ChosenContinuous that are used from a given effectInstance, asking the user, in addition to the given activeConstantContinuous.  */
    private List<EffectChangeInstance> getActiveOptionalContinuous(EffectChangeInstance effect, List<EffectChangeInstance> activeConstantContinuous) {
        if (effect == null) return null;
        List<EffectChangeInstance> activeContinuous = new ArrayList<>();

        for (EffectInstance chosenContinuous : state.getInstancedEffects().stream()
            .filter(e -> e.getType() == EffectType.OptionalContinuous
                && checkConditions(e, activeConstantContinuous)
                && checkOptionalContinuous(e, effect, activeConstantContinuous)).toList()) {

            // If the commander chose to use the continuous effect
            if (!Objects.equals(
                Objects.requireNonNull(sideIDtoController(chosenContinuous.getUser().getUser())).addChoice(
                    List.of(
                        GameChoice.NOT_USED(),
                        new GameChoice(chosenContinuous, List.of()))
                    ),
                GameChoice.NOT_USED())
            ) {
                // Pay the cost of the continuous
                chosenContinuous.getInstanceCost().forEach(cost ->
                    resolveGameChange(getChoices(cost, activeContinuous), activeContinuous));
                activeContinuous.addAll(chosenContinuous.getInstanceEffectChanges());
            }
        }

        // Then return all the continuous
        activeContinuous.addAll(activeConstantContinuous);
        return activeContinuous;
    }

    private List<GameChoiceChange> getChoices(EffectChangeInstance change, List<EffectChangeInstance> activeContinuous) {
        final List<GameChoiceChange> choices = new ArrayList<>();
        final LivingObject user = change.getUser();
        switch (change.getType()) {
            // Added: one target can target multiple things in one change
            case Target -> {
                final int numOfTargets = change.getStrengthInstance()
                    .getValue(state, sideIDtoController(user.getUser()), change, user, activeContinuous);

                final List<LivingObject> availableTargets = getLivingChoices(change, activeContinuous);
                for (int i = 0; i < numOfTargets; i++) {
                    choices.add(new GameChoiceChange(change, availableTargets, List.of()));
                }
            }

            case PlaceUsingHand -> {
                final List<LivingObject> cardsToPlace = getLivingChoices(change, activeContinuous);

                for (LivingObject beingUsed : getLivingChoices(change, activeContinuous)) {
                    final List<Integer> alreadyBeingUsedBy = new ArrayList<>(beingUsed.getUsedByEffectID());
                    alreadyBeingUsedBy.add(change.getEffectID());
                    beingUsed.setUsedByEffectID(alreadyBeingUsedBy);
                }

                for (LivingObject cardThatUses : cardsToPlace) {

                }
            }

            // If a GameChoiceChange's type doesn't need anything other than strength to resolve on its targets.
            default -> {
                for (LivingObject choice : getLivingChoices(change, activeContinuous)) {
                    choices.add(new GameChoiceChange(
                        change,
                        choice,
                        List.of(change
                            .getStrengthInstance()
                            .getValue(state, sideIDtoController(user.getUser()), change, choice, activeContinuous))));
                }
            }
        }
        return choices;
    }

    /**
     * Returns the choice a commander chooses from a list of GameChoice.
     */
    private GameChoice getPlayerChoice(ControllerInstance controller, List<GameChoice> legalChoices) {
        return controller.addChoice(legalChoices);
    }

    /**
     * Given a list of EffectInstance and active continuous, creates GameChoice with a preview of options for that choice.
     */
    private List<GameChoice> createGameChoices(List<EffectInstance> legalEffects, List<EffectChangeInstance> activeConstantContinuous) {
        final List<GameChoice> options = new ArrayList<>();
        for (EffectInstance checkEffect : legalEffects) {
            List<LivingObject> previewOptions = new ArrayList<LivingObject>();
            for (EffectChangeInstance effectChange : checkEffect.getInstanceCost()) {
                previewOptions.addAll(getLivingChoices(effectChange, activeConstantContinuous));
            }
            options.add(new GameChoice(checkEffect, previewOptions));
        }
        return options;
    }

    /**
     * Given a list of active ConstantContinuous, returns a list of active EffectInstance.
     */
    private List<EffectInstance> getAvailableEffects(List<EffectChangeInstance> activeConstantContinuous) {
        final List<EffectInstance> usableEffects = new ArrayList<EffectInstance>();
        for (LivingObject user : state.getLivingObjects()) {
            for (EffectInstance effect : user.getInstancedEffects()) {
                if (effect.getType() != EffectType.ConstantContinuous) {
                    if (checkConditions(effect, activeConstantContinuous)) {
                        usableEffects.add(effect);
                    }
                }
            }
        }
        return usableEffects;
    }

    /**
     * Returns the current list of active ConstantContinuous EffectChangeInstance.
     */
    private List<EffectChangeInstance> getActiveConstantContinuous() {
        final List<EffectChangeInstance> allContinuous = new ArrayList<>();
        for (LivingObject user : state.getLivingObjects()) { // returns LivingObjects in decreasing priority
            for (EffectInstance effect : user.getInstancedEffects()) {
                if (effect.getType() == EffectType.ConstantContinuous) {
                    if (checkConditions(effect, allContinuous)) {
                        allContinuous.addAll(effect.getInstanceEffectChanges());
                    }
                }
            }
        }
        allContinuous.addAll(state.getEffectsWithDuration());
        return allContinuous;
    }

    /** Used to check whether an optional continuous can be used on a given EffectChangeInstance. */
    private boolean checkOptionalContinuous(EffectInstance optionalContinuous, EffectChangeInstance changeableEffect, List<EffectChangeInstance> activeContinuous) {
        if (optionalContinuous.getChangeFrom().getType() != EffectType.OptionalContinuous) throw new IllegalArgumentException("Attempted to check optional conditions of non-optional effect: " + optionalContinuous);
        switch(changeableEffect.getType()) {
            case Excavate -> {
                return optionalContinuous.getInstanceEffectChanges().stream().anyMatch(e ->
                    e.getType() == EffectChangeType.IfYouExcavateCanAddSiGNLtoExcavatedCardBeforeShuffle);
            }
        }
        return false;
    }

    /**
     * Given an effectObject (EffectInstance, EffectChangeInstance, or ConditionInstance),
     * find whether the effect can be used by checking its conditions.
     * This is the ONLY way that effects are checked. They are only not performed after getting a true from this
     * function if the effectChange has no target.
     */
    private boolean checkConditions(EffectObject effect, List<EffectChangeInstance> activeContinuous) {
        final EffectType type = effect.getChangeFrom().getType();
        final LivingObject user = effect.getUser();
        final ControllerInstance controller = sideIDtoController(user.getUser());

        // Preconditions based on type
        if (state.getIsBetweenEffects() && !(type == EffectType.Unshroud || type == EffectType.ConstantContinuous || type == EffectType.OptionalContinuous))
            return false;
        if (user.getUser() == SideID.NEUTRAL) return false; // For unoccupied zones
        if (user.isNegated()) return false;
        if (effect.isNegated()) return false;
        if (!user.isFaceUp() && !user.isShrouded()) return false; // If the user isn't faceUp, and it's NOT because its shrouded
        if (user.isShrouded() && !effect.getChangeFrom().isUsableWhileShrouded()) return false;

        if (type == EffectType.Placed && !justHappenedOnObject(EffectChangeType.Place, user)) return false;
        if (type == EffectType.Activatable && state.getOpportunityHolder() != user.getUser()) return false;
        if (type == EffectType.Action && (state.getSelectedLane() != user.getPosition().getLane() // Must be in selected lane
            || justHappenedThisPhase(effect))) return false; // Also cannot have used an action this turn
        if (type == EffectType.Unshroud && (!justHappenedOnObject(EffectChangeType.Unshroud, user) || !effect.getChangeFrom().isUsableWhileShrouded())) return false;

        // Conditions based on continuous effects
        if (type != EffectType.ConstantContinuous && type != EffectType.OptionalContinuous
            && user.getCounters().contains(CounterType.Frozen)) return false;

        // Conditions based on the effect's actual conditions
        for (ConditionInstance condition : effect.getInstanceConditions()) {
            int checkVal = condition.getCheck().getValue(state, controller, condition, user, activeContinuous);
            switch (condition.getType()) {
                case MinHealth -> {
                    for(LivingObject check : getLivingChoices(condition, activeContinuous)) checkVal -= check.getHealthInstance();
                    if (checkVal > 0) return false;
                }

                case MinMaterial -> {
                    for(CommanderInstance check : getCommanderChoices(condition, activeContinuous)) checkVal -= check.getMaterial();
                    if (checkVal > 0) return false;
                }

                case AvailableAttackPlacementSpace -> {
                    for (CommanderInstance check : getCommanderChoices(condition, activeContinuous)) {
                        for (ZoneInstance zoneInstance : state.getField().playerAttackZones(check.getSide())) {
                            if (zoneInstance.isEmpty()) checkVal--;
                        }
                    }
                    if (checkVal > 0) return false;
                }

                case AvailableProductionPlacementSpace -> {
                    for (CommanderInstance check : getCommanderChoices(condition, activeContinuous)) {
                        for (ZoneInstance zoneInstance : state.getField().playerProductionZones(check.getSide())) {
                            if (zoneInstance.isEmpty()) checkVal--;
                        }
                    }
                    if (checkVal > 0) return false;
                }

                case MinThings -> {
                    checkVal -= getLivingChoices(condition, activeContinuous).size();
                    if (checkVal > 0) return false;
                }

                case MaxThings -> {
                    checkVal -= getLivingChoices(condition, activeContinuous).size();
                    if (checkVal < 0) return false;
                }

                case MaxEffectPerTurn -> {
                    checkVal -= effect.getTimesUsed();
                    if (checkVal <= 0) return false;
                }

                // Below check "Just Happened"
                case CardDestroyed -> {
                    for (CardInstance check : getCardChoices(condition, activeContinuous)) {
                        if (justHappenedOnObject(EffectChangeType.Destroy, check)) checkVal--;
                    }
                    if (checkVal > 0) return false;
                }

                case CardDiscarded -> {
                    for (CardInstance check : getCardChoices(condition, activeContinuous)) {
                        if (justHappenedOnObject(EffectChangeType.Discard, check)) checkVal--;
                    }
                    if (checkVal > 0) return false;
                }

                case CardDisplaced -> {
                    for (CardInstance check : getCardChoices(condition, activeContinuous)) {
                        if (justHappenedOnObject(EffectChangeType.Displace, check)) checkVal--;
                    }
                    if (checkVal > 0) return false;
                }

                // GameState conditions
                case DrawPhaseBegins, DrawPhaseEnds,
                     BuildPhaseBegins, BuildPhaseEnds,
                     CombatPhaseBegins, CombatPhaseEnds,
                     AftermathPhaseBegins, AftermathPhaseEnds -> {
                    if (state.getTimingPoint() != switch(condition.getType()) {
                        case DrawPhaseBegins -> TimingPoint.D0;
                        case DrawPhaseEnds -> TimingPoint.D1;
                        case BuildPhaseBegins -> TimingPoint.B0;
                        case BuildPhaseEnds -> TimingPoint.B3;
                        case CombatPhaseBegins -> TimingPoint.C0;
                        case CombatPhaseEnds -> TimingPoint.C4;
                        case AftermathPhaseBegins -> TimingPoint.A0;
                        case AftermathPhaseEnds -> TimingPoint.A2;
                        default -> TimingPoint.D0;
                    }) return false;
                }

                // Cards that Use cards conditions
                case MaterialAvailable -> {
                    return !canMakeExactSum(
                        getLivingChoices(condition, activeContinuous).stream()
                            .filter(o -> o.getInstanceID() != user.getInstanceID())
                            .map(c -> getMaterialPlaceCost(c).getValue(state, controller, condition, user, activeContinuous))
                            .toList(),
                        checkVal);
                }

                case CountersAvailable -> {
                    return getLivingChoices(condition, activeContinuous).stream()
                        .filter(o -> o.getInstanceID() != user.getInstanceID())
                        .map(LivingObject::getCounters)
                        .flatMap(List::stream)
                        .toList()
                        .size()
                        >= checkVal;
                }

                case HealthAvailable -> {
                    final AtomicInteger totalHealth = new AtomicInteger();
                    getLivingChoices(condition, activeContinuous).stream()
                        .filter(o -> o.getInstanceID() != user.getInstanceID() && o.getPosition().getBoardLocation() == BoardLocation.FIELD)
                        .map(LivingObject::getHealthInstance)
                        .forEach(totalHealth::addAndGet);
                    return totalHealth.get() >= checkVal;
                }

                default -> throw new IllegalArgumentException("Condition type (" + condition.getType() + ") is not yet implemented.");
            }
        }
        return true;
    }

    /** Checks GameState's JustHappened for the given EffectChangeType */
    private boolean justHappened(EffectChangeType typeCheck) {
        return !state.getJustHappened().stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange().getType() == typeCheck)
            .toList()
            .isEmpty();
    }

    /** Checks GameState's JustHappened for the given EffectChangeType happening on the User. */
    private boolean justHappenedOnObject(EffectChangeType typeCheck, LivingObject check) {
        return !state.getJustHappened().stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange().getType() == typeCheck && e.getTarget() == check.getInstanceID())
            .toList()
            .isEmpty();
    }

    /** Checks the Log of the current phase (as checked by GameState) for a typeCheck */
    private boolean justHappenedThisPhase(EffectChangeType typeCheck) {
        final List<List<GameEvent>> log = room.getLog().getLog();
        int i = log.size() - 1;
        while (i > 0) {
            for (GameEvent event : log.get(i)) {
                if (event.getChange().getType() == typeCheck) return true;
            }
            switch(log.get(i).get(0).getChange().getType()) {
                case BeginDrawPhase, BeginBuildPhase, BeginAftermathPhase, BeginCombatPhase, MatchStart -> {
                    return false;
                }
                default -> i--;
            }
        }
        return false;
    }

    /** Checks the Log for information on what's happened in the given turn. */
    private boolean justHappenedThisPhaseOnObject(EffectChangeType typeCheck, LivingObject check) {
        final List<List<GameEvent>> log = room.getLog().getLog();
        int i = log.size() - 1;
        while (i > 0) {
            for (GameEvent event : log.get(i)) {
                if (event.getChange().getType() == typeCheck && event.getTarget() == check.getInstanceID()) return true;
            }
            switch(log.get(i).get(0).getChange().getType()) {
                case BeginDrawPhase, BeginBuildPhase, BeginAftermathPhase, BeginCombatPhase, MatchStart -> {
                    return false;
                }
                default -> i--;
            }
        }
        return false;
    }

    /** Checks the Log of the given turn for a typeCheck */
    private boolean justHappenedThisTurn(EffectChangeType typeCheck, int turn) {
        return !room.getLog().getLog(turn).stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange().getType() == typeCheck)
            .toList()
            .isEmpty();
    }

    /** Checks the Log for information on what's happened in the given turn. */
    private boolean justHappenedThisTurnOnObject(EffectChangeType typeCheck, int turn, LivingObject check) {
        return !room.getLog().getLog(turn).stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange().getType() == typeCheck && e.getTarget() == check.getInstanceID())
            .toList()
            .isEmpty();
    }

    /** Checks GameState's JustHappened for a given effect */
    private boolean justHappened(EffectObject effectCheck) {
        return !state.getJustHappened().stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange() == effectCheck)
            .toList()
            .isEmpty();
    }

    /** Checks GameState's JustHappened for the given effect happening on the User. */
    private boolean justHappenedOnObject(EffectObject effectCheck, LivingObject check) {
        return !state.getJustHappened().stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange() == effectCheck && e.getTarget() == check.getInstanceID())
            .toList()
            .isEmpty();
    }

    /** Checks the Log of the current phase (as checked by GameState) for a typeCheck */
    private boolean justHappenedThisPhase(EffectObject typeCheck) {
        final List<List<GameEvent>> log = room.getLog().getLog();
        int i = log.size() - 1;
        while (i > 0) {
            for (GameEvent event : log.get(i)) {
                if (event.getChange() == typeCheck) return true;
            }
            switch(log.get(i).get(0).getChange().getType()) {
                case BeginDrawPhase, BeginBuildPhase, BeginAftermathPhase, BeginCombatPhase, MatchStart -> {
                    return false;
                }
                default -> i--;
            }
        }
        return false;
    }

    /** Checks the Log for information on what's happened in the given turn. */
    private boolean justHappenedThisPhaseOnObject(EffectObject typeCheck, LivingObject check) {
        final List<List<GameEvent>> log = room.getLog().getLog();
        int i = log.size() - 1;
        while (i > 0) {
            for (GameEvent event : log.get(i)) {
                if (event.getChange() == typeCheck && event.getTarget() == check.getInstanceID()) return true;
            }
            switch(log.get(i).get(0).getChange().getType()) {
                case BeginDrawPhase, BeginBuildPhase, BeginAftermathPhase, BeginCombatPhase, MatchStart -> {
                    return false;
                }
                default -> i--;
            }
        }
        return false;
    }

    /** Checks the Log of the given turn for an effect */
    private boolean justHappenedThisTurn(EffectObject effectCheck, int turn) {
        return !room.getLog().getLog(turn).stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange() == effectCheck)
            .toList()
            .isEmpty();
    }

    /** Checks the Log for information on what's happened in the given turn. */
    private boolean justHappenedThisTurnOnObject(EffectObject effectCheck, int turn, LivingObject check) {
        return !room.getLog().getLog(turn).stream()
            .flatMap(List::stream)
            .filter(e -> e.getChange() == effectCheck && e.getTarget() == check.getInstanceID())
            .toList()
            .isEmpty();
    }

    /** Abbreviation to find zones specifically. */
    private List<ZoneInstance> getZoneChoices(EffectStipulationObject usingEffect, List<EffectChangeInstance> activeConstantContinuous) {
        return findChoicesFromList(ZoneInstance.class, state.getZones(), usingEffect, activeConstantContinuous);
    }

    /** Abbreviation to find commanders specifically. */
    private List<CommanderInstance> getCommanderChoices(EffectStipulationObject usingEffect, List<EffectChangeInstance> activeConstantContinuous) {
        return findChoicesFromList(CommanderInstance.class, state.getCommanders(), usingEffect, activeConstantContinuous);
    }

    /** Abbreviation to find cards specifically. */
    private List<CardInstance> getCardChoices(EffectStipulationObject usingEffect, List<EffectChangeInstance> activeConstantContinuous) {
        return findChoicesFromList(CardInstance.class, state.getCards(), usingEffect, activeConstantContinuous);
    }

    /** Finds every LivingObject that matches the target. */
    private List<LivingObject> getLivingChoices(EffectStipulationObject usingEffect, List<EffectChangeInstance> activeConstantContinuous) {
        return findChoicesFromList(LivingObject.class, state.getLivingObjects(), usingEffect, activeConstantContinuous);
    }

    /** Finds every available living thing (card, commander, or zone) that fits the described target for an effectStipulation in the given list */
    private <T extends LivingObject> List<T> findChoicesFromList(Class<T> type,
                                                                 List<T> list,
                                                                EffectStipulationObject usingEffect,
                                                                List<EffectChangeInstance> activeConstantContinuous) {
        final List<TargetType> targetType = usingEffect.getTargetInstance();
        if (targetType == null || targetType.isEmpty()) return null;
        if (targetType.contains(TargetType.Gamestate)) return new ArrayList<>();

        final LivingObject user = usingEffect.getUser();
        List<T> availableChoices = new ArrayList<T>(list);
        final List<TargetType> targetTypes = usingEffect.getTargetInstance();

        int i = 0;
        // First checks for pattern targets, which are always at the beginning of the target list.
        if (usingEffect.getUser().getPosition().getBoardLocation() == BoardLocation.FIELD) {
            final List<TargetType> patternTarget = new ArrayList<>(6); // usually actions don't have more than 6 params
            while (i < targetTypes.size() && targetTypes.get(i).ordinal() <= 48) {
                patternTarget.add(targetTypes.get(i));
                i++;
            }
            // convert to a list of position based on the user's position
            final List<Position> targetPositions = new ArrayList<Position>(patternTarget
                .stream()
                .map(target -> patternTargetToPosition(user.getUser(), target, user.getPosition(), activeConstantContinuous))
                .toList());

            availableChoices.removeIf(candidate -> candidate.getPosition().getBoardLocation() != BoardLocation.FIELD
                || !targetPositions.contains(candidate.getPosition()));
        }

        // Written targets
        while (i < targetTypes.size()) {
            final TargetType currentType = targetTypes.get(i);
            switch(currentType) {
                case Target ->
                    availableChoices.removeIf( candidate -> {
                        if (candidate.getPosition().getBoardLocation() == BoardLocation.FIELD) {
                            return user.getTarget().stream().noneMatch(t -> t.isOnFieldTarget(candidate));
                        }
                        else {
                            return user.getTarget().stream().noneMatch(t -> t.isOffFieldTarget(candidate));
                        }
                    });

                case ExceptUsersTargets ->
                    availableChoices.removeIf( candidate -> {
                        if (candidate.getPosition().getBoardLocation() == BoardLocation.FIELD) {
                            return user.getTarget().stream().anyMatch(t -> t.isOnFieldTarget(candidate));
                        }
                        else {
                            return user.getTarget().stream().anyMatch(t -> t.isOffFieldTarget(candidate));
                        }
                    });

                case DeclaredName ->
                    availableChoices.removeIf(candidate -> candidate.getOriginalID() != user.getDeclaredName());

                case DeclaredAttribute ->
                    availableChoices.removeIf(candidate -> candidate.getInstanceAttribute().toDeclared() != user.getDeclaredAttribute());

                case DeclaredPile ->
                    availableChoices.removeIf(candidate -> candidate.getPosition().getBoardLocation().toDeclared() != user.getDeclaredPile());

                case DeclaredDirection -> {
                    if (user.getPosition().getBoardLocation() != BoardLocation.FIELD) throw new IllegalStateException("Checking TARGET for declared direction for " + user + ", not on the field.");
                    switch (user.getDeclaredDirection()) {
                        // Directions start forwards and go clockwise
                        case 1 -> {
                            final int file = user.getPosition().getFile();
                            availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                candidate.getPosition().getFile() > file
                                : candidate.getPosition().getFile() < file);
                        }
                        case 2 -> {
                            final int lane = user.getPosition().getLane();
                            availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                candidate.getPosition().getLane() < lane
                                : candidate.getPosition().getLane() > lane);
                        }
                        case 3 -> {
                            final int file = user.getPosition().getFile();
                            availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                candidate.getPosition().getFile() < file
                                : candidate.getPosition().getFile() > file);
                        }
                        case 4 -> {
                            final int lane = user.getPosition().getLane();
                            availableChoices.removeIf(candidate -> user.getController() == SideID.ONE ?
                                candidate.getPosition().getLane() > lane
                                : candidate.getPosition().getLane() < lane);
                        }
                    }
                }

                // These are checked first and/or used by themselves
                case Self, OwningCommander, ControllingCommander, UsingCommander, OpponentCommander ->
                    availableChoices = new ArrayList<T>(ensureMatches(type, switch (currentType) {
                        case Self -> usingEffect.getUser();
                        case OwningCommander -> state.getCommander(user.getOwner());
                        case ControllingCommander -> state.getCommander(user.getController());
                        case UsingCommander -> state.getCommander(user.getUser());
                        case OpponentCommander -> state.getOpponentOf(user.getUser());
                        default -> throw new IllegalArgumentException("How did we get here?");
                    }));

                case NotSelf ->
                    availableChoices.removeIf(candidate -> candidate.getInstanceID() == user.getInstanceID());

                // Zone targets also include the zone's occupants. Unless it's ZonesOnly specifically.
                case ZonesOnly -> {
                    final List<ZoneInstance> zones = state.getZones();
                    availableChoices.removeIf(candidate -> {
                        final int candidateID = candidate.getInstanceID();
                        for (ZoneInstance zone : zones) {
                            if (candidateID == zone.getInstanceID()) return false;
                        }
                        return true;
                    });
                }

                case FieldZones, OccupiedZones, UnoccupiedZones, OpenFieldZones, AttackZones, FrontlineZones, BacklineZones,
                     ProductionZones, CloseProductionZones, FarProductionZones, ZonesAdjacentToThis, ZonesYouControl,
                     ZonesYouDontControl, ZonesInThisLane, ZonesInThisFile -> {

                    final List<ZoneInstance> zones = new ArrayList<>(state.getZones());
                    zones.removeIf(candidate -> switch(currentType) {
                        case OccupiedZones -> !candidate.isOccupied();
                        case UnoccupiedZones -> candidate.isOccupied();
                        case OpenFieldZones -> !(candidate.getType() == ZoneType.OPEN_FIELD);
                        case AttackZones -> !(candidate.getType().isAttackZone());
                        case FrontlineZones -> !(candidate.getType() == ZoneType.FRONTLINE);
                        case BacklineZones -> !(candidate.getType() == ZoneType.BACKLINE);
                        case ProductionZones -> !(candidate.getType().isProductionZone());
                        case CloseProductionZones -> !(candidate.getType() == ZoneType.CLOSE_PRODUCTION);
                        case FarProductionZones -> !(candidate.getType() == ZoneType.FAR_PRODUCTION);
                        case ZonesAdjacentToThis -> !(candidate.getPosition().isAdjacent(user.getPosition().getLane(), user.getPosition().getFile()));
                        case ZonesYouControl -> candidate.getController() == user.getUser();
                        case ZonesYouDontControl -> candidate.getController() != user.getUser();
                        case ZonesInThisLane -> candidate.getPosition().getLane() != user.getPosition().getLane();
                        case ZonesInThisFile -> candidate.getPosition().getFile() != user.getPosition().getFile();
                        default -> false;
                    });
                    availableChoices.removeIf(candidate -> zones.stream()
                        .map(ZoneInstance::getPosition)
                        .noneMatch(pos -> pos.equals(candidate.getPosition())));
                }

                case ZonesOnYourSide, ZonesOnYourOpponentsSide -> {
                    // must first find the side
                    final List<ZoneInstance> zonesOnSide = new ArrayList<>(state.getField().getSide(currentType == TargetType.ZonesOnYourSide ? user.getUser() : state.getOpponentOf(user.getUser()).getSide()));

                    // then resolve
                    availableChoices.removeIf(candidate -> zonesOnSide.stream()
                        .map(ZoneInstance::getPosition)
                        .noneMatch(pos -> pos.equals(candidate.getPosition())));
                }

                case ZonesAdjacentToTarget, ZonesInTargetsLane, ZonesInTargetsFile -> {
                    // must first find the target(s)
                    final List<ZoneInstance> zoneTargets = new ArrayList<>(state.getZones());
                    zoneTargets.removeIf(candidate -> user.getTarget().stream().noneMatch(t -> t.isOnFieldTarget(candidate)));

                    // then resolve
                    final List<ZoneInstance> zones = new ArrayList<>(state.getZones());
                    zones.removeIf(candidate -> switch(currentType) {
                        case ZonesAdjacentToTarget -> zoneTargets.stream()
                            .noneMatch(z -> z.getPosition().isAdjacent(candidate.getPosition().getLane(), candidate.getPosition().getFile()));
                        case ZonesInTargetsLane -> zoneTargets.stream()
                            .noneMatch(z -> z.getPosition().getLane() == candidate.getPosition().getLane());
                        case ZonesInTargetsFile -> zoneTargets.stream()
                            .noneMatch(z -> z.getPosition().getFile() == candidate.getPosition().getFile());
                        default -> false;
                    });

                    availableChoices.removeIf(candidate -> zones.stream()
                        .map(ZoneInstance::getPosition)
                        .noneMatch(pos -> pos.equals(candidate.getPosition())));
                }

                case Cards, CardsExceptThisCard, CardsYouOwn, CardsYouDontOwn, CardsYouControl, CardsYouDontControl,
                     CardsYouUse, CardsYouDontUse,
                     AttackCards, ProductionCards, DecisiveCards, TokenCards,
                     HumanCards, MachineCards, RockCards, PlantCards, WindCards, WaterCards, FlameCards, BeastCards,
                     DivineCards, GhoulCards, EtherCards, RitualCards,
                     FaceUpCards, FaceDownCards, ShroudableCards, ShroudedCards, CardsShroudedThisTurn,
                     CardsNotShroudedThisTurn, RevealedCards, UnrevealedCards, RidingCards, RodeCards,
                     CardsOnTheField, CardsInHand, CardsInDeck, CardsInDecisiveDeck, CardsInDestroyedPile,
                     CardsInDiscardPile, CardsInDisplacedPile -> {
                    final List<CardInstance> cards = state.getCards();
                    availableChoices.removeIf(candidate -> {
                        final int candidateID = candidate.getInstanceID();
                        boolean notFound = true;
                        for (CardInstance card : cards) {
                            if (candidateID == card.getInstanceID()) {
                                notFound = false;
                                break;
                            }
                        }
                        return notFound || switch (currentType) {
                            case Cards -> false;
                            case CardsExceptThisCard -> candidate.equals(user);
                            case CardsYouOwn -> candidate.getOwner() != user.getUser();
                            case CardsYouDontOwn -> candidate.getOwner() == user.getOwner();
                            case CardsYouControl -> candidate.getController() != user.getUser();
                            case CardsYouDontControl -> candidate.getController() == user.getUser();
                            case CardsYouUse -> candidate.getUser() != user.getUser();
                            case CardsYouDontUse -> candidate.getUser() == user.getUser();
                            case AttackCards -> {
                                final CardType cardType = candidate.getCardTypeInstance();
                                yield cardType == CardType.ATTACK || cardType == CardType.DECISIVEATTACK || cardType == CardType.TOKENATTACK;
                            }
                            case ProductionCards -> {
                                final CardType cardType = candidate.getCardTypeInstance();
                                yield cardType == CardType.PRODUCTION || cardType == CardType.DECISIVEPRODUCTION || cardType == CardType.TOKENPRODUCTION;
                            }
                            case DecisiveCards -> {
                                final CardType cardType = candidate.getCardTypeInstance();
                                yield cardType == CardType.DECISIVEATTACK || cardType == CardType.DECISIVEPRODUCTION;
                            }
                            case TokenCards -> {
                                final CardType cardType = candidate.getCardTypeInstance();
                                yield cardType == CardType.TOKENATTACK || cardType == CardType.TOKENPRODUCTION;
                            }
                            case HumanCards -> candidate.getInstanceAttribute() != CardAttribute.Human;
                            case MachineCards -> candidate.getInstanceAttribute() != CardAttribute.Machine;
                            case RockCards -> candidate.getInstanceAttribute() != CardAttribute.Rock;
                            case PlantCards -> candidate.getInstanceAttribute() != CardAttribute.Plant;
                            case WindCards -> candidate.getInstanceAttribute() != CardAttribute.Wind;
                            case WaterCards -> candidate.getInstanceAttribute() != CardAttribute.Water;
                            case FlameCards -> candidate.getInstanceAttribute() != CardAttribute.Flame;
                            case BeastCards -> candidate.getInstanceAttribute() != CardAttribute.Beast;
                            case DivineCards -> candidate.getInstanceAttribute() != CardAttribute.Divine;
                            case EtherCards -> candidate.getInstanceAttribute() != CardAttribute.Ether;
                            case RitualCards -> candidate.getInstanceAttribute() != CardAttribute.Ritual;
                            case FaceUpCards -> state.getCard(candidate.getInstanceID()).isFaceUp();
                            case FaceDownCards -> !state.getCard(candidate.getInstanceID()).isFaceUp();
                            case ShroudableCards -> !isShroudable(state.getCard(candidate.getInstanceID()), activeConstantContinuous);
                            case ShroudedCards -> !candidate.isShrouded();
                            case CardsShroudedThisTurn ->
                                justHappenedThisTurnOnObject(EffectChangeType.Shroud, state.getTurn(), candidate);
                            case RevealedCards -> !candidate.isRevealed();
                            case UnrevealedCards -> candidate.isRevealed();
                            case RidingCards -> !candidate.isRider();
                            case RodeCards -> !candidate.isRode();
                            case CardsOnTheField -> candidate.getPosition().getFieldState() == CardFieldState.OFF_FIELD;
                            case CardsInHand ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.HAND_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.HAND_TWO);
                            case CardsInDeck ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.DECK_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.DECK_TWO);
                            case CardsInDecisiveDeck ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.DECISIVE_PILE_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.DECISIVE_PILE_TWO);
                            case CardsInDestroyedPile ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.DESTROYED_PILE_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.DESTROYED_PILE_TWO);
                            case CardsInDiscardPile ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.DISCARD_PILE_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.DISCARD_PILE_TWO);
                            case CardsInDisplacedPile ->
                                !(candidate.getPosition().getBoardLocation() == BoardLocation.DISPLACED_PILE_ONE ||
                                    candidate.getPosition().getBoardLocation() == BoardLocation.DISPLACED_PILE_TWO);
                            default -> false;
                        };
                    });
                }

                case WithFortificationCounters, WithFrozenCounters, WithFlameCounters, WithInfectionCounters,
                     WithEtherealCounters, WithEchoCounters, WithMomentumCounters, WithEnergyCounters,
                     WithBountyCounters, WithScrapCounters, WithTideCounters, WithRageCounters,
                     WithSturdyCounters, WithSiGNLCounters, WithTravelCounters, WithFervorCounters,
                     WithStorageCounters, WithUndeadCounters, WithVirtueCounters, WithSinCounters,
                     WithDreamCounters, WithInjectionCounters, WithVeilCounters, WithOverchargeCounters -> {
                    availableChoices.removeIf(candidate -> switch (currentType) {
                        case WithFortificationCounters -> candidate.hasCounter(CounterType.Fortification);
                        case WithFrozenCounters -> candidate.hasCounter(CounterType.Frozen);
                        case WithFlameCounters -> candidate.hasCounter(CounterType.Flame);
                        case WithInfectionCounters -> candidate.hasCounter(CounterType.Infection);
                        case WithEtherealCounters -> candidate.hasCounter(CounterType.Ethereal);
                        case WithEchoCounters -> candidate.hasCounter(CounterType.getEchoCounters());
                        case WithMomentumCounters -> candidate.hasCounter(CounterType.Momentum);
                        case WithEnergyCounters -> candidate.hasCounter(CounterType.Energy);
                        case WithBountyCounters -> candidate.hasCounter(CounterType.Bounty);
                        case WithScrapCounters -> candidate.hasCounter(CounterType.Scrap);
                        case WithTideCounters -> candidate.hasCounter(CounterType.Tide);
                        case WithRageCounters -> candidate.hasCounter(CounterType.Rage);
                        case WithSturdyCounters -> candidate.hasCounter(CounterType.Sturdy);
                        case WithSiGNLCounters -> candidate.hasCounter(CounterType.SiGNL);
                        case WithTravelCounters -> candidate.hasCounter(CounterType.Travel);
                        case WithFervorCounters -> candidate.hasCounter(CounterType.Fervor);
                        case WithStorageCounters -> candidate.hasCounter(CounterType.Storage);
                        case WithUndeadCounters -> candidate.hasCounter(CounterType.Undead);
                        case WithVirtueCounters -> candidate.hasCounter(CounterType.Virtue);
                        case WithSinCounters -> candidate.hasCounter(CounterType.Sin);
                        case WithDreamCounters -> candidate.hasCounter(CounterType.Dream);
                        case WithInjectionCounters -> candidate.hasCounter(CounterType.Injection);
                        case WithVeilCounters -> candidate.hasCounter(CounterType.Veil);
                        case WithOverchargeCounters -> candidate.hasCounter(CounterType.Overcharge);
                        default -> candidate.hasCounter(CounterType.EmptyEcho);
                    });
                }

                case PlacementCostIsMet ->
                    availableChoices.removeIf(candidate -> !checkConditions(candidate.getInstancedPlaceCost(), activeConstantContinuous));

                case CurrentlyUsable ->
                    availableChoices.removeIf(candidate -> candidate.getUsedByEffectID().stream().noneMatch(id -> id == usingEffect.getEffectID()));

                case PlacementCostCanBeMetByUsersFieldCards, PlacementCostCanBeMetByUsersCardsInHand,
                     PlacementCostCanBeMetByUsersDestroyedCards, PlacementCostCanBeMetByUsersDiscardedCards,
                     PlacementCostCanBeMetByUsersDisplacedCards, PlacementCostCanBeMetByUsersDeck,
                     PlacementCostCanBeMetByUsersDecisivePileCards, PlacementCostCanBeMetByTargets,
                     PlacementCostCanBeMetByAnyFieldCards, PlacementCostCanBeMetByOpponentsFieldCards -> {

                    final List<CardInstance> cardsForMaterial = switch(currentType) {
                        case PlacementCostCanBeMetByUsersFieldCards -> state.getField().getCards().stream()
                            .filter(c -> c.getUser() == user.getUser()).toList();
                        case PlacementCostCanBeMetByUsersCardsInHand -> state.getCommander(user.getUser()).getHand();
                        case PlacementCostCanBeMetByUsersDestroyedCards -> state.getCommander(user.getUser()).getDestroyedPile();
                        case PlacementCostCanBeMetByUsersDiscardedCards ->  state.getCommander(user.getUser()).getDiscardPile();
                        case PlacementCostCanBeMetByUsersDisplacedCards ->  state.getCommander(user.getUser()).getDisplacedPile();
                        case PlacementCostCanBeMetByUsersDeck -> state.getCommander(user.getUser()).getDeck();
                        case PlacementCostCanBeMetByUsersDecisivePileCards -> state.getCommander(user.getUser()).getDecisivePile();
                        case PlacementCostCanBeMetByTargets ->
                            state.getCards().stream()
                                .filter(card -> {
                                    if (card.getPosition().getBoardLocation() == BoardLocation.FIELD)
                                        return user.getTarget().stream().anyMatch(t -> t.isOnFieldTarget(card));
                                    else return user.getTarget().stream().anyMatch(t -> t.isOffFieldTarget(card));
                                }).toList();
                        case PlacementCostCanBeMetByAnyFieldCards -> state.getField().getCards();
                        case PlacementCostCanBeMetByOpponentsFieldCards -> state.getField().getCards().stream()
                            .filter(c -> c.getUser() == user.getUser().opponent()).toList();
                        default -> state.getCards();
                    };

                    availableChoices.removeIf(candidate -> {
                        switch (candidate.getInstancedPlaceCost().getConditions().get(0).getType()) {
                            case MaterialAvailable -> {
                                final List<Integer> availableMaterial = new ArrayList<Integer>(cardsForMaterial.stream()
                                    .filter(c -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself
                                        // A card must use cards which match with its MaterialAvailable target
                                        && !Objects.requireNonNull(findChoicesFromList(type, ensureMatches(type, c), candidate.getInstancedPlaceCost().getInstanceConditions().get(0), activeConstantContinuous)).isEmpty())
                                    .map(c -> getMaterialPlaceCost(c).getValue(state, sideIDtoController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous))
                                    .toList()
                                );
                                final int candidateMaterial = getMaterialPlaceCost(candidate)
                                    .getValue(state, sideIDtoController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);
                                return !canMakeExactSum(availableMaterial, candidateMaterial);
                            }
                            case CountersAvailable -> {  // Specific counter types to check will be added, if needed
                                final int availableCounters = cardsForMaterial.stream()
                                    .filter(c -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself
                                        && !Objects.requireNonNull(findChoicesFromList(type, ensureMatches(type, c), candidate.getInstancedPlaceCost().getInstanceConditions().get(0), activeConstantContinuous)).isEmpty())
                                    .map(CardInstance::getCounters)
                                    .flatMap(List::stream)
                                    .toList()
                                    .size();
                                final int neededCounters = candidate.getInstancedPlaceCost().getConditions().get(0).getCheck()
                                    .getValue(state, sideIDtoController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);
                                return neededCounters > availableCounters;
                            }
                            case HealthAvailable -> {
                                final AtomicInteger availableHealth = new AtomicInteger(0);
                                cardsForMaterial.stream()
                                    .filter(c -> c.getInstanceID() != candidate.getInstanceID() // A card can't use itself
                                        && c.getPosition().getBoardLocation() == BoardLocation.FIELD // Can only take health from cards on the field
                                        && !Objects.requireNonNull(findChoicesFromList(type, ensureMatches(type, c), candidate.getInstancedPlaceCost().getInstanceConditions().get(0), activeConstantContinuous)).isEmpty())
                                    .map(CardInstance::getHealthInstance)
                                    .forEach(availableHealth::addAndGet);
                                final int neededHealth = candidate.getInstancedPlaceCost().getConditions().get(0).getCheck()
                                    .getValue(state, sideIDtoController(usingEffect.getUser().getUser()), usingEffect, candidate, activeConstantContinuous);
                                return neededHealth > availableHealth.get();
                            }
                            default -> { return true; } // the card doesn't have a "uses cards" condition first, so it doesn't use cards to place.
                        }
                    });
                }

                default -> throw new IllegalArgumentException("LivingObject Target Type (" + currentType + ") not yet implemented.");
            }
            if (availableChoices.isEmpty()) break;
            i++;
        }
        return availableChoices;
    }

    private Position patternTargetToPosition(SideID perspective, TargetType pattern, Position startingPosition, List<EffectChangeInstance> activeContinuous) {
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

        return new Position(lane, file, CardFieldState.ZONE);
    }

    private boolean isShroudable(CardInstance check, List<EffectChangeInstance> activeContinuous) {
        return check.getInstancedEffects().stream()
            .anyMatch(candidate -> candidate.getType() == EffectType.Unshroud
                && !(candidate.isNegated() || candidate.getChangeFrom().isNegated() || candidate.getUser().isNegated()));
    }

    /**
     * Returns the VariableGameNum which denotes a card's written / modified material cost.
     * Importantly, does not check ANYTHING else.
     */
    private static VariableGameNum getMaterialPlaceCost(LivingObject check) {
        for (EffectChangeInstance change : check.getInstancedPlaceCost().getInstanceEffectChanges()) {
            switch (change.getType()) {
                case PayMaterial, DisplaceMaterial,
                     DiscardMaterial, DestroyMaterial,
                     ReturnMaterialToHand, ShuffleMaterial,
                     SendMaterialToDecisiveDeck, AddRageCountersToMaterial
                     -> {
                    return change.getStrengthInstance();
                }
            }
        }
        return VariableGameNum.Num(0);
    }

    /**
     * Return true if some subset of values sums exactly to target, without any duplicate of values.
     */
    private static boolean canMakeExactSum(List<Integer> values, int target) {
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

    /** If the type given doesn't match with the livingObject, returns an empty list. Otherwise, returns a list of size 1 with obj. */
    private static <T extends LivingObject> List<T> ensureMatches(Class<T> type, LivingObject obj) {
        return type.isInstance(obj) ? List.of(type.cast(obj)) : List.of();
    }
}
