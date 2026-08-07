package ew.engine.board;

import java.util.Objects;

/**
 * Absolute board coordinate. Both axes are 1..5.
 *
 * <p>{@code lane} is the vertical column (1..5). {@code file} is the horizontal row (1..5),
 * stored in a fixed orientation: files 1-2 are player ONE's side, file 3 is the neutral
 * middle, files 4-5 are player TWO's side. "Forward", "left", etc. are perspective-relative
 * and resolved per commander via {@link Field#step}.
 */
public class Position {
    private final BoardLocation location;
    private final CardRideState fieldState;
    private final int lane;
    private final int file;

    public int getLane() { return lane; }
    /** The same as lane. */
    public int getPilePos() { return lane; }
    public int getFile() { return file; }
    public BoardLocation getBoardLocation() { return location; }
    public CardRideState getRideState() { return fieldState; }

    public String toString() { return "Location: " + location + ", " + fieldState + " (" + lane + ", " + file + ")"; }

    public int hashCode() {
        return Objects.hash(location, fieldState, lane, file);
    }

    public boolean equals(Object o) {
        if (!(o instanceof Position other)) return false;
        return other.getBoardLocation() == location
            && other.getLane() == lane
            && other.getFile() == file
            && switch(other.getRideState()) {
            case NORMAL -> this.fieldState == CardRideState.NORMAL || this.fieldState == CardRideState.RIDER || this.fieldState == CardRideState.RODE;
            case RIDER -> this.fieldState == CardRideState.NORMAL || this.fieldState == CardRideState.RIDER;
            case RODE -> this.fieldState == CardRideState.NORMAL || this.fieldState == CardRideState.RODE;
        };
    }

    /**
     * Returns true if the check position is orthogonally adjacent to this position
     * or the check position is on the same zone as this position, but has a different FieldState.
     */
    public boolean isAdjacent(Position check) {
        return this.location == BoardLocation.FIELD
            && (
                // The position is adjacent
                (((this.lane == check.getLane() - 1) || (this.lane == check.getLane() + 1))
                    && ((this.file == check.getFile() - 1) || (this.file == check.getFile() + 1)))
                    // The position is on the same zone, but with a different RideState
                || (this.lane == check.getLane()
                    && this.file == check.getFile()
                    && check.getRideState() != CardRideState.NORMAL
                    && this.fieldState != check.getRideState())
        );
    }

    /** Use for on field positions. Lane and Files that are out of bounds are set to the proper FieldState. */
    public Position(int lane, int file, CardRideState cardRideState) {
        if (lane < 1) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardRideState.NORMAL;
            if (file < 3) this.location = BoardLocation.COMMANDER_ONE;
            else if (file > 3) this.location = BoardLocation.COMMANDER_TWO;
            else this.location = BoardLocation.BOARD;
        }
        else if (lane > 5) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardRideState.NORMAL;
            if (file < 3) this.location = BoardLocation.COMMANDER_ONE;
            else if (file > 3) this.location = BoardLocation.COMMANDER_TWO;
            else this.location = BoardLocation.BOARD;
        }
        else if (file < 1) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardRideState.NORMAL;
            this.location = BoardLocation.COMMANDER_ONE;
        }
        else if (file > 5) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardRideState.NORMAL;
            this.location = BoardLocation.COMMANDER_TWO;
        }
        else {
            this.lane = lane;
            this.file = file;
            this.location = BoardLocation.FIELD;
            this.fieldState = cardRideState;
        }
    }

    /** Use for off field positions. */
    public Position(BoardLocation location, CardRideState state, int pilePosition) {
        this.location = location;
        this.fieldState = state;
        this.lane = pilePosition;
        this.file = 0;
    }

    public static Position COMMANDER_ONE() {
        return new Position(BoardLocation.COMMANDER_ONE, CardRideState.NORMAL, 0);
    }

    public static Position COMMANDER_TWO() {
        return new Position(BoardLocation.COMMANDER_TWO, CardRideState.NORMAL, 0);
    }
}
