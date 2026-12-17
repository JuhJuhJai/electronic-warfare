package ew.engine.board.effectInstance;

import ew.engine.board.Position;
import ew.engine.board.SideID;

import java.util.function.BiPredicate;

/**
 * A direction from the controller's perspective (CR3.7.1). Concrete coordinate deltas
 * depend on which commander is looking and are resolved by {@link ew.engine.board.Position#step(SideID, Position, Direction, int)}.
 * Has a {@code offFieldWhen} predicate which returns true when the given lane / file is off
 * the field in the stated direction from Side ONE's perspective.
 */
public enum Direction {
    FORWARD((lane, file) -> file > 5),
    BACKWARD((lane, file) -> file < 1),
    RIGHT((lane, file) -> lane > 5),
    LEFT((lane, file) -> lane < 1);

    public final BiPredicate<Integer, Integer> illegalCase;
    Direction(BiPredicate<Integer, Integer> illegalCase) { this.illegalCase = illegalCase; }

    /** Use fromDeclared to resolve this integer back into a direction. */
    public int toDeclared() {
        return this.ordinal();
    }

    public static Direction fromInt(int declared) {
        return values()[declared];
    }
}
