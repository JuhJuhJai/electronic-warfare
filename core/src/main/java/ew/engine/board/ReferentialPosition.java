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
        if (!to.getBoardLocation().isFieldOrCommander())
            throw new IllegalArgumentException("Position of To for ReferentialPosition not on the field.");
        this.reference = from;
        this.originalSide = from.getUser();
        this.toRideState = to.getRideState();
        this.forwards = to.getFile() - from.getInstancePosition().getFile();
        this.right = to.getLane() - from.getInstancePosition().getLane();
    }

    public Position getReferencePosition() {
        if (reference.getInstancePosition().isOffField()) return Position.NOWHERE();
        final int perspective = reference.getUser() == originalSide ? 1 : -1;
        final int tryLane = reference.getInstancePosition().getLane() + right * perspective;
        final int tryFile = reference.getInstancePosition().getFile() + forwards * perspective;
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
