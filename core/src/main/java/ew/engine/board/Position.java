package ew.engine.board;

import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;
import ew.engine.board.effectInstance.Direction;

import java.util.Arrays;
import java.util.Objects;

/**
 * Absolute board coordinate. Both axes are 1..5.
 *
 * <p>{@code lane} is the vertical column (1..5). {@code file} is the horizontal row (1..5),
 * stored in a fixed orientation: files 1-2 are player ONE's side, file 3 is the neutral
 * middle, files 4-5 are player TWO's side. "Forward", "left", etc. are perspective-relative
 * and resolved per commander via {@link Position#step}.
 */
public class Position {
    private final BoardLocation location;
    private final CardRideState fieldState;
    private final int lane;
    private final int file;

    public int getLane() { return lane; }
    public int getFile() { return file; }
    public BoardLocation getBoardLocation() { return location; }
    public CardRideState getRideState() { return fieldState; }
    public boolean isOnField() { return Arrays.stream(Direction.values())
        .noneMatch(s -> s.illegalCase.test(this.lane, this.file)); }
    public boolean isOffField() { return Arrays.stream(Direction.values())
        .anyMatch(s -> s.illegalCase.test(this.lane, this.file)); }
    /// <p>Creates a referential position from {@code from} to {@code this}. <p>{@code this} must be on the field.
    public ReferentialPosition toReference(LivingObject from) { return ReferentialPosition.of(from, this); }

    public String toString() { return location + ", " + fieldState + " (" + lane + ", " + file + ")"; }

    public int hashCode() {
        return Objects.hash(location, lane, file);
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

    /// The same as {@code equals}, but doesn't check for the RideState matching.
    public boolean equalsWithoutRideState(Position other) {
        return other.getBoardLocation() == location
            && other.getLane() == lane
            && other.getFile() == file;
    }

    /**
     * Returns true if the other position is orthogonally adjacent to this position
     * or the other position is on the same zonePlacedOn as this position, but has a different FieldState.
     */
    public boolean isAdjacent(Position other) {
        return this.location == BoardLocation.FIELD && other.getBoardLocation() == BoardLocation.FIELD
            && (
                // The position is adjacent
                Math.abs(this.lane - other.getLane()) + Math.abs(this.file - other.getFile()) == 1
                    // The position is on the same zonePlacedOn, but with a different RideState
                || (this.lane == other.getLane()
                    && this.file == other.getFile()
                    && other.getRideState() != CardRideState.NORMAL
                    && this.fieldState != other.getRideState())
        );
    }

    /// Returns the distance between {@code this} and {@code other}.
    /// @throws IllegalArgumentException If {@code this} or {@code other} aren't on the field.
    public double getDistance(Position other) {
        if (this.isOffField() || other.isOffField())
            throw new IllegalArgumentException("Cannot compare the distance of a Position(s) not on the field:\n  (" + this + ", " + other + ")");
        return Math.hypot((this.lane - other.lane), (this.file - other.file));
    }

    protected Position(int lane, int file, CardRideState rideState, BoardLocation location) {
        this.lane = lane;
        this.file = file;
        this.fieldState = rideState;
        this.location = location;
    }

    protected Position(CardRideState rideState, BoardLocation location) {
        this.lane = -1;
        this.file = -1;
        this.fieldState = rideState;
        this.location = location;
    }

    /// Use when you need a position that shouldn't be anywhere. Cards removed from the game are here.
    public static Position NOWHERE() {
        return new Position(CardRideState.NORMAL, BoardLocation.REMOVED_FROM_GAME);
    }

    public static Position COMMANDER_ONE() {
        return new Position(CardRideState.NORMAL, BoardLocation.COMMANDER_ONE);
    }

    public static Position COMMANDER_TWO() {
        return new Position(CardRideState.NORMAL, BoardLocation.COMMANDER_TWO);
    }

    /// Both players still know where a card is, even without its identity (The board is visible). This is the most hidden it can be, just without the rideState.
    public static Position HIDDEN_INFO(int lane, int file, BoardLocation location) { return new Position(lane, file, CardRideState.NORMAL, location); }

    /** Use for on field positions. Lanes and Files that are out of bounds are set to the proper FieldState. */
    public static Position field(int lane, int file, CardRideState cardRideState) {
        return resolveFieldPosition(lane, file, cardRideState);
    }

    /** Use for off field positions. */
    public static Position pile(BoardLocation location, CardRideState state) {
        return new Position(state, location);
    }

    /// @return {@code position} with it's lane and file clamped between 1 and 5, inclusive.
    public static Position clampFieldPosition(Position position) {
        if (!position.getBoardLocation().isField())
            throw new IllegalArgumentException("Cannot resolve clamp position of non-field position " + position);
        int lane = Math.clamp(position.lane, 1, 5);
        int file = Math.clamp(position.file, 1, 5);
        return resolveFieldPosition(lane, file, position.getRideState());
    }

    /// <p> Returns the position {@code strength} zones in the {@code direction} from the {@code position} the perspective of the {@code viewer}.
    /// <p> Follows {@link Position#resolveFieldPosition(int, int, CardRideState)} which sets position to a commander's side, if the step is off the field.
    public static Position step(SideID viewer, Position from, Direction dir, int strength) {
        if (!from.getBoardLocation().isField())
            throw new IllegalArgumentException("Cannot resolve field position of non-field card " + from);
        if (viewer == SideID.TWO) strength *= -1;
        int dLane = 0, dFile = 0;
        switch (dir) {
            case FORWARD  -> dFile = strength;
            case BACKWARD -> dFile = -strength;
            case RIGHT    -> dLane = strength;
            case LEFT     -> dLane = -strength;
        }
        int lane = from.getLane() + dLane;
        int file = from.getFile() + dFile;
        return Position.resolveFieldPosition(lane, file, from.getRideState());
    }


    /// @return The position from the attempted position. {@code tryPos} can have any lane and file value.
    public static Position resolveFieldPosition(Position tryPos) {
        return resolveFieldPosition(tryPos.lane, tryPos.file, tryPos.getRideState());
    }

    /// @return The attempted position, changing it to a commander's side (or the board) if the lane / file is not between 1 and 5, inclusive.
    public static Position resolveFieldPosition(int tryLane, int tryFile, CardRideState cardRideState) {
        final int lane;
        final int file;
        final CardRideState fieldState;
        final BoardLocation location;
        if (Direction.LEFT.illegalCase.test(tryLane, tryFile)) {
            lane = 0;
            file = 0;
            fieldState = CardRideState.NORMAL;
            if (tryFile < 3) location = BoardLocation.COMMANDER_ONE;
            else if (tryFile > 3) location = BoardLocation.COMMANDER_TWO;
            // The zone in the middle of the two being empty space.
            else location = BoardLocation.BOARD;
        } else if (Direction.RIGHT.illegalCase.test(tryLane, tryFile)) {
            lane = 0;
            file = 0;
            fieldState = CardRideState.NORMAL;
            if (tryFile < 3) location = BoardLocation.COMMANDER_ONE;
            else if (tryFile > 3) location = BoardLocation.COMMANDER_TWO;
            // The zone in the middle of the two being empty space.
            else location = BoardLocation.BOARD;
        } else if (Direction.BACKWARD.illegalCase.test(tryFile, tryFile)) {
            lane = 0;
            file = 0;
            fieldState = CardRideState.NORMAL;
            location = BoardLocation.COMMANDER_ONE;
        } else if (Direction.FORWARD.illegalCase.test(tryFile, tryFile)) {
            lane = 0;
            file = 0;
            fieldState = CardRideState.NORMAL;
            location = BoardLocation.COMMANDER_TWO;
        } else {
            lane = tryLane;
            file = tryFile;
            location = BoardLocation.FIELD;
            fieldState = cardRideState;
        }
        // The same position as the commander itself, so something that targets it targets the commander (CR17.3.3).
        if (location == BoardLocation.COMMANDER_ONE) return COMMANDER_ONE();
        if (location == BoardLocation.COMMANDER_TWO) return COMMANDER_TWO();
        return new Position(lane, file, fieldState, location);
    }
}
