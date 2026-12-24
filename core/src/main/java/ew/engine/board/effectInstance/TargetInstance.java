package ew.engine.board.effectInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.ReferentialPosition;

/** Class used to store a card's Target for later use. */
public final class TargetInstance {
    Position target;
    int knownTargetID;

    public Position getTarget() { return target; }
    public int getKnownTargetID() { return knownTargetID; }

    public void setTarget(Position newTarget) { this.target = newTarget; }
    public void setKnownTargetID(int newID) { this.knownTargetID = newID; }

    public boolean isTarget(LivingObject check) {
        if (switch (check.getInstancePosition().getBoardLocation()) {
            case FIELD, COMMANDER_ONE, COMMANDER_TWO -> true;
            default -> false;
        }) return isOnFieldTarget(check);
        else return isOffFieldTarget(check);
    }

    /** Return if check is targeted by this. Checks this class's knownTargetID and the check's BoardLocation, not lane and file position. */
    private boolean isOffFieldTarget(LivingObject check) {
        return knownTargetID == check.getInstanceID() && target.getBoardLocation() == check.getInstancePosition().getBoardLocation();
    }

    /** Return if check is targeted by this, including its Lane, File, Board Location, and CardField State. Does NOT check instanceID. */
    private boolean isOnFieldTarget(LivingObject check) {
        return target.equals(check.getInstancePosition());
    }

    public static TargetInstance to(LivingObject from, LivingObject target) {
        if (switch (target.getInstancePosition().getBoardLocation()) {
            case FIELD, COMMANDER_ONE, COMMANDER_TWO -> true;
            default -> false;
        }) {
            // If the targeting card is on the field
            if (from.getInstancePosition().getBoardLocation().isField()) return onField(target.getInstancePosition().toReference(from));
            // If the targeting card is off the field, just use the target's positon
            else return onField(target.getInstancePosition());
        }
        else return offField(target.getInstancePosition(), target.getInstanceID());
    }

    private static TargetInstance onField(Position target) {
        return new TargetInstance(target, 0);
    }

    private static TargetInstance offField(Position target, int knownTargetID) {
        if (target.getBoardLocation() == BoardLocation.FIELD) throw new IllegalArgumentException("Position of offField target on field.");
        return new TargetInstance(target, knownTargetID);
    }

    private TargetInstance(Position target, int knownTargetID) {
        this.target = target;
        this.knownTargetID = knownTargetID;
    }
}
