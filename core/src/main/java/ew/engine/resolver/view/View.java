package ew.engine.resolver.view;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.commanderInstance.PileType;
import ew.engine.board.effectInstance.*;
import ew.engine.board.state.GameState;
import ew.engine.board.state.MainTimingPoint;
import ew.engine.board.state.Phase;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.effects.ConditionType;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.resolver.info.EventInfo;
import ew.engine.resolver.log.GameEvent;
import ew.engine.resolver.log.Log;
import ew.playerData.CardModifier;
import ew.playerData.Commander;
import ew.server.controller.Chooseable;

import java.util.List;

/// Holds every View record.
public sealed interface View {

    /// Given the information in {@code this}, the gamestate, excluding
    /// metadata and timers, is able to be fully reconstructed.
    record FullStateInfo(List<CommanderView> visibleCommanders, List<ZoneView> visibleZone, List<CardView> visibleCards,
                         LogView log, StateView visibleState) implements View { }

    record LogView(List<List<GameEventView>> events) implements View {
        public LogView(Log log, SideID sideFor) {
            this(
                log.getLog().stream().map(l -> l.stream().map(e ->
                    new GameEventView(e, isEventVisible(sideFor, e))).toList()).toList()
            );
        }
    }

    record StateView(boolean gameGoing, int turn, Phase phase, MainTimingPoint mainTimingPoint, boolean isBetweenEffects, boolean isInTriggerChain,
                     Commander winner, CommanderInstance firstOpportunity, CommanderInstance opportunityHolder,
                     CommanderInstance firstTriggerOpportunity, CommanderInstance triggerOpportunity, CommanderInstance firstToPass,
                     List<List<GameEventView>> justHappened, List<DurationView> activeDuration,
                     Integer selectedLane, List<Integer> resolvedLanes,
                     List<EffectInstanceView> playerOneRevealedActionList,
                     List<EffectInstanceView> playerTwoRevealedActionList) implements View {
        public StateView(GameState state, SideID sideFor, List<ContinuousInstance> continuous) {
            this(
                state.gameGoing, state.turn, state.phase, state.mainTimingPoint, state.isBetweenEffects, state.isInTriggerChain,
                state.getWinner(), state.firstOpportunity, state.opportunityHolder, state.triggerOpportunity, state.triggerOpportunity, state.firstToPass,
                state.justHappened.stream().map(l -> l.stream().map(e ->
                    new GameEventView(e, isEventVisible(sideFor, e))).toList()).toList(),
                continuous.stream().filter(e -> (e.info().target().isEmpty())).map(DurationView::new).toList(),
                state.selectedLane, state.resolvedLanes,
                state.playerOneChosenActionList == null ? null : state.playerOneChosenActionList.stream().map(EffectInstanceView::new).toList(),
                state.playerTwoChosenActionList == null ? null : state.playerTwoChosenActionList.stream().map(EffectInstanceView::new).toList()
            );
        }
    }
    private static boolean isEventVisible(SideID sideFor, GameEvent e) {
        return (sideFor == SideID.ONE && e.getPlayer1Vis())
            || (sideFor == SideID.TWO && e.getPlayer2Vis())
            || (sideFor == SideID.NEUTRAL && e.getPlayer1Vis() && e.getPlayer2Vis())
            || sideFor == SideID.OMNI;
    }

    record GameEventView(String gameEvent, String name, EventInfoView info) implements View {
        public GameEventView(GameEvent check, boolean visible) {
            this(
                visible ? check.toVisibleString() : check.toHiddenString(),
                visible && check.getChange() != null
                    ? check.getChange().getTypeInstance().toString() : "",
                new EventInfoView(check.info(), visible)
            );
        }
    }

    record EventInfoView(String infoName, EventInfoRecord info) implements View {
        public EventInfoView(EventInfo event, boolean visible) {
            this(
                visible ? event.getClass().getSimpleName() : "",
                visible ? EventInfoRecord.of(event) : new EventInfoRecord.None()
            );
        }
    }

    /// View that only the user of the object sees of the object.
    /// The opponent of the user can never see this information.
    record OwnerView(List<TargetView> declaredTargets) implements View {
        public OwnerView(SideID user, LivingObject check, boolean visible) {
            this(
                check.getUser().opponentOf() != user && visible ?
                    check.getDeclaredTarget().stream().map(TargetView::new).toList() : List.of()
            );
        }
    }

    record LivingView(OwnerView ownerView,
                      int healthMax, int currentHealth, int instanceID, int originalID, int priority, String name,
                      PositionView position, SideID owner, SideID controller,
                      List<EffectInstanceView> effects, List<CounterType> counters,
                      List<TargetView> target, List<DurationView> influence,
                      int Xvariable, int Qvariable,
                      List<Integer> declaredNum, List<String> declaredName, List<CardAttribute> declaredAttribute,
                      List<PileView> declaredPiles, List<Integer> declaredZones, List<Direction> declaredDirection, List<Integer> declaredChoices,
                      boolean isNegated, boolean isRevealed) implements View {
        public LivingView(LivingObject check, SideID looking, boolean visible, List<DurationView> influence) {
            this(
                new OwnerView(looking, check, visible),
                visible ? check.getHealthMaxInstance() : -1,
                visible ? check.getHealthInstance() : -1,
                visible ? check.getInstanceID() : -1,
                visible ? check.original().cardID : -1,
                visible ? check.getPriority() : -1,
                visible ? check.getNameInstance() : "",
                visible ? new PositionView(check.getInstancePosition())
                    : new PositionView(Position.HIDDEN_INFO(check.getInstancePosition().getLane(),
                    check.getInstancePosition().getFile(), check.getInstancePosition().getBoardLocation())),
                visible ? check.getOriginalOwner() : SideID.OMNI,
                visible ? check.getController() : SideID.OMNI,
                visible ? check.getInstancedEffects().stream().map(EffectInstanceView::new).toList() : List.of(),
                visible ? check.getCounters() : List.of(),
                visible ? check.getTarget().stream().map(TargetView::new).toList() : List.of(),
                visible ? influence : List.of(),
                visible ? check.getX() : -1,
                visible ? check.getQ() : -1,
                visible ? check.getDeclaredNums() : List.of(),
                visible ? check.getDeclaredNames() : List.of(),
                visible ? check.getDeclaredAttributes() : List.of(),
                visible ? check.getDeclaredPiles().stream().map(PileView::new).toList() : List.of(),
                visible ? check.getDeclaredZones().stream().map(ZoneInstance::getInstanceID).toList() : List.of(),
                visible ? check.getDeclaredDirections() : null,
                visible ? check.getDeclaredChoices() : List.of(),
                visible && check.isNegated(),
                visible && check.isRevealed()
            );
        }
    }

    // Since every card's position can be seen, this doesn't need to contain the cards in the pile.
    record PileView(PileType type, SideID owner) {
        public PileView(Pile pile) {
            this(
                pile.type,
                pile.owner
            );
        }
    }


    record CardView(LivingView l, EffectInstanceView placeCost,
                    boolean isDecisive, boolean isToken, CardAttribute attribute, CardModifier modifier,
                    boolean faceUp, boolean shrouded, boolean shroudedThisTurn,
                    boolean isExcavated, boolean isSearched, boolean isDestroyed, boolean occupiesZone,
                    PositionView undisplacementPosition,
                    int thisCardsRider) implements View {
        public CardView(CardInstance card, LivingView l, boolean visible) {
            this(l,
                visible ? new EffectInstanceView(card.getInstancedPlaceCost()) : null,
                visible && card.isDecisiveInstance(),
                visible && card.isTokenInstance(),
                visible ? card.getInstanceAttribute() : CardAttribute.none,
                visible ? card.getModifier() : CardModifier.NOT_VISIBLE,
                visible && card.isFaceUp(),
                visible && card.isShrouded(),
                visible && card.wasShroudedThisTurn(),
                visible && card.isExcavated(),
                visible && card.isSearched(),
                visible && card.isDestroyed(),
                visible && card.fieldOccupation(),
                visible ? new PositionView(card.getUndisplacementPosition()) : null,
                visible ? card.getThisCardsRider() == null ? 0 : card.getThisCardsRider().getInstanceID() : 0
            );
        }
    }

    record CommanderView(LivingView l, SideID sideID, int material, int collectionBase, int bonusCollection,
                         int maxHandSize, boolean passed, boolean isDestroyed) implements View {
        public CommanderView(CommanderInstance commander, LivingView l, boolean visible) {
            this(l,
                commander.getSide(),
                visible ? commander.getMaterial() : 0,
                visible ? commander.getCollectionBase() : 0,
                visible ? commander.getBonusCollection() : 0,
                commander.getMaxHandSizeInstance(),
                visible && commander.isPassed(),
                visible && commander.isDestroyed()
            );
        }
    }

    record ZoneView(LivingView l, int occupants) implements View {
        public ZoneView(ZoneInstance zone, LivingView l, boolean visible) {
            this(l,
                visible ? zone.getCards().size() : -1
            );
        }
    }

    record EffectInstanceView(int effectID, EffectType type, String view, EventInfoView info,
                              List<ConditionView> conditions,
                              List<EffectChangeView> cost, List<EffectChangeView> effect) implements View {
        public EffectInstanceView(EffectInstance check) {
            this(
                check.getEffectID(),
                check.getTypeInstance(),
                check.toString(),
                new EventInfoView(EventInfo.none(), true),
                check.getInstanceConditions().stream().map(ConditionView::new).toList(),
                check.getInstanceCost().stream().map(EffectChangeView::new).toList(),
                check.getInstanceEffectChanges().stream().map(EffectChangeView::new).toList()
            );
        }
        public EffectInstanceView(Chooseable.GameChoice check) {
            this(
                check.effect().getEffectID(),
                check.effect().getTypeInstance(),
                check.toString(),
                new EventInfoView(check.info(), true),
                check.effect().getInstanceConditions().stream().map(ConditionView::new).toList(),
                check.effect().getInstanceCost().stream().map(EffectChangeView::new).toList(),
                check.effect().getInstanceEffectChanges().stream().map(EffectChangeView::new).toList()
            );
        }
    }


    record EffectChangeView(int effectID, EffectChangeType type, String view) implements View {
        public EffectChangeView(ImmutableEffectChangeObject check) {
            this(
                check.getEffectID(),
                check.getTypeInstance(),
                check.toString()
            );
        }
    }


    record ConditionView(int effectID, ConditionType type, String view) implements View {
        public ConditionView(ConditionInstance condition) {
            this(
                condition.getEffectID(),
                condition.getTypeInstance(),
                condition.toString()
            );
        }
    }

    record DurationView(EffectChangeView change, int target) implements View {
        public DurationView(ContinuousInstance check) {
            this(
                new EffectChangeView(check.effect()),
                check.info().target().map(LivingObject::getInstanceID).orElse(0)
            );
        }
    }

    record TargetView(PositionView target, int id) implements View {
        public TargetView(TargetInstance view) {
            this(
                new PositionView(view.getTarget()),
                view.getKnownTargetID()
            );
        }
    }

    record PositionView(int lane, int file, BoardLocation boardLocation, CardRideState rideState) implements View {
        public PositionView(Position position) {
            this(
                position.getLane(),
                position.getFile(),
                position.getBoardLocation(),
                position.getRideState()
            );
        }
    }
}
