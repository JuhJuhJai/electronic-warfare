package ew.engine.board;

import ew.engine.board.cardInstance.CardRideState;

/// Class used to properly change the position of a target on the field as that card on the field moves.
/// {@code equals()} Overrode to only be true for Position referenced by the position of the reference.
public class ReferentialPosition extends Position {
    public LivingObject reference;
    private final SideID originalSide;
    /// From the perspective of SideID.ONE
    public int forwards;
    /// From the perspective of SideID.ONE
    public int right;
    /// The ride state of the position to be returned by {@code getReferencePosition}.
    public CardRideState toRideState;

    public static ReferentialPosition of(LivingObject from, Position to) {
        return new ReferentialPosition(from, to);
    }

    private ReferentialPosition(LivingObject from, Position to) {
        super(to.getRideState(), to.getBoardLocation());
        switch (to.getBoardLocation()) {
            case FIELD, COMMANDER_ONE, COMMANDER_TWO -> { }
            default -> throw new IllegalArgumentException("Position of To for ReferentialPosition not on the field.");
        }
        this.reference = from;
        this.originalSide = from.getUser();
        this.toRideState = to.getRideState();
        this.forwards = to.getLane() - from.getInstancePosition().getLane();
        this.right = to.getFile() - from.getInstancePosition().getFile();
    }

    public Position getReferencePosition() {
        if (reference.getInstancePosition().isOffField()) return Position.NOWHERE();
        int tryLane = reference.getInstancePosition().getLane() + right;
        // Want to reverse only file if the perspective changes.
        int tryFile = reference.getInstancePosition().getFile() + forwards;
        if (reference.getUser() != originalSide) tryFile *= -1;
        return Position.resolveFieldPosition(tryLane, tryFile, toRideState);
    }

    public boolean equals(Object o) {
        if (!(o instanceof Position other)) return false;
        return other.equals(getReferencePosition());
    }

    @Override
    public boolean equalsWithoutRideState(Position other) {
        final Position ref = getReferencePosition();
        return other.getBoardLocation() == ref.getBoardLocation()
            && other.getLane() == ref.getLane()
            && other.getFile() == ref.getFile();
    }
}
