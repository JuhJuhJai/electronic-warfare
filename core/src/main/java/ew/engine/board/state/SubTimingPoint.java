package ew.engine.board.state;

/// Timing points that are based on change resolution
public enum SubTimingPoint {
    NONE(""),
    U0("Unshroud Window"),
    S0("Strategic Window"),
    E0("End of Last Resolution");

    final String name;
    public String toString() { return name; }
    SubTimingPoint(String name) {
        this.name = name;
    }
}
