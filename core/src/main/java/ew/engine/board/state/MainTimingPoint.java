package ew.engine.board.state;

/// Timing points that are based on the phases
public enum MainTimingPoint {
    /** Begin Draw phase. */
    D0("Draw: Begin"),
    /** After both commanders draw 1 card, End Draw phase. */
    D1("Draw: End"),

    /**
     * Start Build phase
     */
    B0("Build: Start"),
    /**
     * After Opportunity Used
     */
    B1("Build: After Opportunity"),
    /**
     * End Build phase
     */
    B2("Build: End"),

    /**
     * Start Combat phase
     */
    C0("Combat: Start"),
    /**
     * After Lane Selection
     */
    C1("Combat: After Lane Selection"),
    /**
     * After Action Selection
     */
    C2("Combat: Start of Action Resolution"),
    /**
     * After Each Action
     */
    C3("Combat: After Action"),
    /**
     * End Combat Phase
     */
    C4("Combat: End"),

    /**
     * Start Aftermath phase
     */
    A0("Aftermath: Start"),
    /**
     * After Movement
     */
    A1("Aftermath: Movement"),
    /**
     * After discard down to 6 and commander destroyed deck, End Aftermath phase
     */
    A2("Aftermath: End"),

    // State's timing point is never actually set to these.
    START_OF_GAME("Start of Game"),
    END_OF_GAME("End of Game");

    final String name;
    public String toString() { return name; }
    MainTimingPoint(String name) {
        this.name = name;
    }
}
