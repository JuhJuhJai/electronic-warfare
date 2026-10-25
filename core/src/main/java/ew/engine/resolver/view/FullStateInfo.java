package ew.engine.resolver.view;

import java.util.List;

/// Given the information in this class, the gamestate, excluding metadata, should be able to be fully reconstructed.
public record FullStateInfo(List<CommanderView> visibleCommanders, List<ZoneView> visibleZone, List<CardView> visibleCards,
                            StateView visibleState) {

}


