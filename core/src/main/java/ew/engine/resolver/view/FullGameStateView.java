package ew.engine.resolver.view;

import ew.engine.board.*;
import ew.engine.board.state.GameState;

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

    public FullGameStateView(GameState state, SideID viewer) {
        List<CommanderView> visibleCommanders;
        List<ZoneView> visibleZones;
        List<CardView> visibleCards;
        StateView visibleState = new StateView(state, viewer);
        switch (viewer) {
            case OMNI -> {
                visibleCommanders = state.getCommanders().stream().map(c -> new CommanderView(c, true)).toList();
                visibleZones = state.getZones().stream().map(c -> new ZoneView(c, true)).toList();
                visibleCards = state.getCards().stream().map(c -> new CardView(c, true)).toList();
            }
            case ONE -> {
                visibleCommanders = state.getCommanders().stream().map(c -> new CommanderView(c, c.getCommanderOneVis())).toList();
                visibleZones = state.getZones().stream().map(c -> new ZoneView(c, c.getCommanderOneVis())).toList();
                visibleCards = state.getCards().stream().map(c -> new CardView(c, c.getCommanderOneVis())).toList();
            }
            case TWO -> {
                visibleCommanders = state.getCommanders().stream().map(c -> new CommanderView(c, c.getCommanderTwoVis())).toList();
                visibleZones = state.getZones().stream().map(c -> new ZoneView(c, c.getCommanderTwoVis())).toList();
                visibleCards = state.getCards().stream().map(c -> new CardView(c, c.getCommanderTwoVis())).toList();
            }
            case NEUTRAL -> {
                visibleCommanders = state.getCommanders().stream().map(c -> new CommanderView(c,
                    c.getCommanderOneVis() || c.getCommanderTwoVis())).toList();
                visibleZones = state.getZones().stream().map(c -> new ZoneView(c,
                    c.getCommanderOneVis() || c.getCommanderTwoVis())).toList();
                visibleCards = state.getCards().stream().map(c -> new CardView(c,
                    c.getCommanderOneVis() || c.getCommanderTwoVis())).toList();
            }
            default -> {
                visibleCommanders = List.of();
                visibleZones = List.of();
                visibleCards = List.of();
            }
        }
        this.info = new FullStateInfo(visibleCommanders, visibleZones, visibleCards, visibleState);
    }
}
