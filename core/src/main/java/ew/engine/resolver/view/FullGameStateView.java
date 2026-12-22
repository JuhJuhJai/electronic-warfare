package ew.engine.resolver.view;

import ew.engine.board.*;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.state.GameState;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.resolver.Engine;

import java.util.List;

/**
 * Generates the limited / extended information to display to a spectator, or
 * commander currently playing the game. This view's information should not
 * provide any more information than the player can see in the game, should
 * that player be able to see all of this class's variables.

 * Thus,
 * It will hold the number each player has of things (cards in hand, deck, decisive deck, destroyed pile, etc.)
 * then, it will hold cardInstance which are revealed to the sideID.
 * The LibGDX portion will receive the cardInstance and put them in the proper position.
 * For example, if I say sideID.ONE has 4 cards in hand, and only one of the given cardInstance has a Position in
 * sideID.ONE's hand, then that card will be revealed in their hand, and the other 3 will be blank. Same goes
 * for zones.
 */
public class FullGameStateView {
    final public View.FullStateInfo info;

    public FullGameStateView(GameState state, SideID v, List<ContinuousInstance> d, Engine e) {
        final View.StateView visibleState = new View.StateView(state, v, d);
        final View.LogView visibleLog = new View.LogView(e.room.getLog(), v);
        final List<View.CommanderView> visibleCommanders;
        final List<View.ZoneView> visibleZones;
        final List<View.CardView> visibleCards;
        switch (v) {
            case OMNI -> {
                visibleCommanders = state.getCommanders().stream().map(c -> makeView(c, v, true, e, d)).toList();
                visibleZones = state.getZones().stream().map(c -> makeView(c, v, true, e, d)).toList();
                visibleCards = state.getCards().stream().map(c -> makeView(c, v, true, e, d)).toList();
            }
            case ONE -> {
                visibleCommanders = state.getCommanders().stream().map(c -> makeView(c, v, c.getCommanderOneVis(), e, d)).toList();
                visibleZones = state.getZones().stream().map(c -> makeView(c, v, c.getCommanderOneVis(), e, d)).toList();
                visibleCards = state.getCards().stream().map(c -> makeView(c, v, c.getCommanderOneVis(), e, d)).toList();
            }
            case TWO -> {
                visibleCommanders = state.getCommanders().stream().map(c -> makeView(c, v, c.getCommanderTwoVis(), e, d)).toList();
                visibleZones = state.getZones().stream().map(c -> makeView(c, v, c.getCommanderTwoVis(), e, d)).toList();
                visibleCards = state.getCards().stream().map(c -> makeView(c, v, c.getCommanderTwoVis(), e, d)).toList();
            }
            case NEUTRAL -> {
                visibleCommanders = state.getCommanders().stream().map(c ->
                    makeView(c, v, c.getCommanderOneVis() && c.getCommanderTwoVis(), e, d)).toList();
                visibleZones = state.getZones().stream().map(c ->
                    makeView(c, v, c.getCommanderOneVis() && c.getCommanderTwoVis(), e, d)).toList();
                visibleCards = state.getCards().stream().map(c ->
                    makeView(c, v, c.getCommanderOneVis() && c.getCommanderTwoVis(), e, d)).toList();
            }
            // Java complains that they might not be initialized. Even though the switch covers every SideID case.
            default -> {
                visibleCommanders = List.of();
                visibleZones = List.of();
                visibleCards = List.of();
            }
        }
        this.info = new View.FullStateInfo(
            visibleCommanders,
            visibleZones,
            visibleCards,
            visibleLog,
            visibleState);
    }

    private static View.CommanderView makeView(CommanderInstance c, SideID viewer, boolean vis, Engine e, List<ContinuousInstance> duration) {
        return new View.CommanderView(c, living(c, viewer, vis, e, duration), vis);
    }
    private static View.CardView makeView(CardInstance c, SideID viewer, boolean vis, Engine e, List<ContinuousInstance> duration) {
        return new View.CardView(c, living(c, viewer, vis, e, duration), vis);
    }
    private static View.ZoneView makeView(ZoneInstance z, SideID viewer, boolean vis, Engine e, List<ContinuousInstance> duration) {
        return new View.ZoneView(z, living(z, viewer, vis, e, duration), vis);
    }
    private static View.LivingView living(LivingObject living, SideID viewer, boolean vis, Engine e, List<ContinuousInstance> duration) {
        return new View.LivingView(living, viewer, vis, i(e, living, duration));
    }

    /// Returns every duration that targets the given LivingObject.
    private static List<View.DurationView> i(Engine engine, LivingObject view, List<ContinuousInstance> duration) {
        return engine.getContinuousThatApplyOnObject(view, duration).stream().map(View.DurationView::new).toList();
    }
}
