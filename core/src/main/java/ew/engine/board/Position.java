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
    private BoardLocation location;
    private CardFieldState fieldState;
    private int lane;
    private int file;

    public int getLane() { return lane; }
    public int getFile() { return file; }
    public BoardLocation getBoardLocation() { return location; }
    public CardFieldState getFieldState() { return fieldState; }

    public String toString() { return "Location: " + location + ", " + fieldState + " (" + lane + ", " + file + ")"; }

    public boolean equals(Position check) {
        return this.location == check.getBoardLocation()
            && this.lane == check.getLane()
            && this.file == check.getFile()
            && switch(check.getFieldState()) {
                case ZONE -> this.fieldState == CardFieldState.ZONE || this.fieldState == CardFieldState.RIDER || this.fieldState == CardFieldState.RODE;
                case RIDER -> this.fieldState == CardFieldState.ZONE || this.fieldState == CardFieldState.RIDER;
                case RODE -> this.fieldState == CardFieldState.ZONE || this.fieldState == CardFieldState.RODE;
                case OFF_FIELD -> this.fieldState == CardFieldState.OFF_FIELD;
            };
    }

    public boolean isAdjacent(int lane, int file) {
        return this.location == BoardLocation.FIELD
            && ((this.lane == lane - 1) || (this.lane == lane + 1))
            && ((this.file == file - 1) || (this.file == file + 1));
    }

    public Position(int lane, int file, CardFieldState cardFieldState) {
        if (lane < 1) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardFieldState.OFF_FIELD;
            if (file < 3) this.location = BoardLocation.COMMANDER_ONE;
            else if (file > 3) this.location = BoardLocation.COMMANDER_TWO;
            else this.location = BoardLocation.BOARD;
        }
        else if (lane > 5) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardFieldState.OFF_FIELD;
            if (file < 3) this.location = BoardLocation.COMMANDER_ONE;
            else if (file > 3) this.location = BoardLocation.COMMANDER_TWO;
            else this.location = BoardLocation.BOARD;
        }
        else if (file < 1) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardFieldState.OFF_FIELD;
            this.location = BoardLocation.COMMANDER_ONE;
        }
        else if (file > 5) {
            this.lane = 0;
            this.file = 0;
            this.fieldState = CardFieldState.OFF_FIELD;
            this.location = BoardLocation.COMMANDER_TWO;
        }
        else {
            this.lane = lane;
            this.file = file;
            this.location = BoardLocation.FIELD;
            this.fieldState = cardFieldState;
        }
    }

    public Position(BoardLocation location) {
        this.location = location;
        this.fieldState = CardFieldState.OFF_FIELD;
        this.lane = 0;
        this.file = 0;
    }

    public void posChange(int lane, int file, CardFieldState cardFieldState) {
        if (lane < 1 || lane > 5) throw new IllegalArgumentException("Lane must be between 1..5 for posChange.");
        if (file < 1 || file > 5) throw new IllegalArgumentException("File must be between 1..5 for posChange.");
        this.lane = lane;
        this.file = file;
        this.location = BoardLocation.FIELD;
        this.fieldState = cardFieldState;
    }

    public void posChange(BoardLocation location) {
        this.location = location;
        this.lane = 0;
        this.file = 0;
    }

    public Position(Position copyPos) {
        this.lane = copyPos.getLane();
        this.file = copyPos.getFile();
        this.location = copyPos.getBoardLocation();
        this.fieldState = copyPos.getFieldState();
    }

    public boolean equals(Object o) {
        if (!(o instanceof Position other)) return false;
        return other.getBoardLocation() == location
            && other.getFieldState() == fieldState
            && other.getLane() == lane
            && other.getFile() == file;
    }
    public int hashCode() {
        return Objects.hash(location, fieldState, lane, file);
    }
}
