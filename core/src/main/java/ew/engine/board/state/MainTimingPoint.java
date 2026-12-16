package ew.engine.board.state;

/// Timing points that are based on the phases
public enum MainTimingPoint {
    /** Begin Draw phase. */
    D0(Phase.DRAW, "Start"),
    /** After both commanders draw 1 card, End Draw phase. */
    D1(Phase.DRAW, "End"),

    /**
     * Start Build phase
     */
    B0(Phase.BUILD, "Start"),
    /**
     * Before Opportunity Used
     */
    B1(Phase.BUILD, "Before Opportunity"),
    /**
     * After Opportunity Used
     */
    B2(Phase.BUILD, "After Opportunity"),
    /**
     * End Build phase
     */
    B3(Phase.BUILD, "End"),

    /**
     * Start Combat phase
     */
    C0(Phase.COMBAT, "Start"),
    /**
     * After Lane Selection
     */
    C1(Phase.COMBAT, "After Lane Selection"),
    /**
     * After Action Selection (And costs for actions paid)
     */
    C2(Phase.COMBAT, "Start of Action Resolution"),
    /**
     * After Each Action
     */
    C3(Phase.COMBAT, "After Action"),
    /**
     * End Combat Phase
     */
    C4(Phase.COMBAT, "End"),

    /**
     * Start Aftermath phase
     */
    A0(Phase.AFTERMATH, "Start"),
    /**
     * After Movement
     */
    A1(Phase.AFTERMATH, "Movement"),
    /**
     * After discard down to 6 and commander destroyed check, End Aftermath phase
     */
    A2(Phase.AFTERMATH, "End"),

    // Not in standard game flow
    START_OF_GAME(null, "Start of Game"),
    END_OF_GAME(null, "End of Game");

    public final String name;
    public final Phase phase;
    public String toString() { return phase != null ? phase + ": " + name : name; }
    public Phase getPhase() { return phase; }
    MainTimingPoint(Phase phase, String name) {
        this.phase = phase;
        this.name = name;
    }
}
