package ew.engine.resolver.view;

import ew.engine.board.*;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.state.GameState;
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
    final FullStateInfo info;

    private FullStateInfo getInfo() {
        return info;
    }

    public FullGameStateView(GameState state, SideID viewer, List<ContinuousInstance> d, Engine e) {
        List<CommanderView> visibleCommanders;
        List<ZoneView> visibleZones;
        List<CardView> visibleCards;
        StateView visibleState = new StateView(state, viewer, d);
        switch (viewer) {
            case OMNI -> {
                visibleCommanders = state.getCommanders().stream().map(c -> new CommanderView(c, new LivingView(c, true, i(e, c, d)), true)).toList();
                visibleZones = state.getZones().stream().map(c -> new ZoneView(c, new LivingView(c, true, i(e, c, d)), true)).toList();
                visibleCards = state.getCards().stream().map(c -> new CardView(c, new LivingView(c, true, i(e, c, d)), true)).toList();
            }
            case ONE -> {
                visibleCommanders = state.getCommanders().stream().map(c -> { boolean vis = c.getCommanderOneVis(); return new CommanderView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleZones = state.getZones().stream().map(c -> { boolean vis = c.getCommanderOneVis(); return new ZoneView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleCards = state.getCards().stream().map(c -> { boolean vis = c.getCommanderOneVis(); return new CardView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
            }
            case TWO -> {
                visibleCommanders = state.getCommanders().stream().map(c -> { boolean vis = c.getCommanderTwoVis(); return new CommanderView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleZones = state.getZones().stream().map(c -> { boolean vis = c.getCommanderTwoVis(); return new ZoneView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleCards = state.getCards().stream().map(c -> { boolean vis = c.getCommanderTwoVis(); return new CardView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
            }
            case NEUTRAL -> {
                visibleCommanders = state.getCommanders().stream().map(c -> { boolean vis = c.getCommanderOneVis() || c.getCommanderTwoVis();
                    return new CommanderView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleZones = state.getZones().stream().map(c -> { boolean vis = c.getCommanderOneVis() || c.getCommanderTwoVis();
                    return new ZoneView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
                visibleCards = state.getCards().stream().map(c -> { boolean vis = c.getCommanderOneVis() || c.getCommanderTwoVis();
                    return new CardView(c, new LivingView(c, vis, i(e, c, d)), vis);}).toList();
            }
            default -> {
                visibleCommanders = List.of();
                visibleZones = List.of();
                visibleCards = List.of();
            }
        }
        this.info = new FullStateInfo(visibleCommanders, visibleZones, visibleCards, visibleState);
    }

    /// Returns every duration that targets the given LivingObject
    private static List<DurationView> i(Engine engine, LivingObject view, List<ContinuousInstance> duration) {
        return engine.getContinuousThatApplyOnObject(view, duration).stream().map(c -> new DurationView(c, view.getInstanceID())).toList();
    }
}
