package ew.engine.resolver.view;

import ew.engine.board.SideID;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.state.GameState;
import ew.engine.board.state.Phase;
import ew.engine.board.state.TimingPoint;

import java.util.List;

public record StateView(boolean gameGoing, int turn, Phase phase, TimingPoint timingPoint, boolean isBetweenEffects, boolean isInTriggerChain,
                        SideID winner, SideID firstOpportunity, SideID opportunityHolder, SideID firstTriggerOpportunity, SideID triggerOpportunity, SideID firstToPass,
                        List<List<GameEventView>> justHappened, List<DurationView> activeDuration,
                        int selectedLane, List<Integer> resolvedLanes, List<EffectInstanceView> playerOneRevealedActionList, List<EffectInstanceView> playerTwoRevealedActionList) {
    public StateView(GameState state, SideID sideFor, List<ContinuousInstance> continuous) {
        this(
            state.gameGoing, state.turn, state.phase, state.timingPoint, state.isBetweenEffects, state.isInTriggerChain,
            state.winner, state.firstOpportunity, state.opportunityHolder, state.firstTriggerOpportunity, state.triggerOpportunity, state.firstToPass,
            state.getJustHappened().stream().map(l -> l.stream().map(e ->
                new GameEventView(e, sideFor == SideID.ONE && e.getPlayer1Vis() || (sideFor == SideID.TWO || e.getPlayer2Vis()) || sideFor == SideID.NEUTRAL || sideFor == SideID.OMNI)).toList()).toList(),
            continuous.stream().filter(e -> (e.target() == null)).map(d -> new DurationView(d, 0)).toList(),
            state.selectedLane, state.getResolvedLanes(),
            state.getPlayerOneChosenActionList().stream().map(EffectInstanceView::new).toList(),
            state.getPlayerTwoChosenActionList().stream().map(EffectInstanceView::new).toList()
        );
    }
}
