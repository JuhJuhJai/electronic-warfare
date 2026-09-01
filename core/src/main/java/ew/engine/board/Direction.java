package ew.engine.board;

/**
 * A direction from the controller's perspective (CR3.7.1). Concrete coordinate deltas
 * depend on which commander is looking and are resolved by {@link Field#step}.
 */
public enum Direction {
    FORWARD,
    BACKWARD,
    LEFT,
    RIGHT;

    /** 0 = forwards, 1 = backwards, 2 = left, 3 = right **/
    public int toDeclared() {
        return this.ordinal();
    }

    public static Direction toDirection(int declared) {
        switch (declared) {
            case 0 -> { return Direction.FORWARD; }
            case 1 -> { return Direction.BACKWARD; }
            case 2 -> { return Direction.LEFT; }
            case 3 -> { return Direction.RIGHT; }
            default -> throw new IllegalArgumentException("Given declared (" + declared + ") for direction must be 0-3.");
        }
    }
}
