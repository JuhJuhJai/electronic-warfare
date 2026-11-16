package ew.engine.board.effectInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;

/** Class used to store a card's Target for later use. */
public class TargetInstance {
    Position target;
    int knownTargetID;

    public Position getTarget() { return target; }
    public int getKnownTargetID() { return knownTargetID; }

    public void setTarget(Position newTarget) { this.target = newTarget; }
    public void setKnownTargetID(int newID) { this.knownTargetID = newID; }

    /** Return if check is targeted by this. Checks this class's knownTargetID and the check's BoardLocation, not lane and file position. */
    public boolean isOffFieldTarget(LivingObject check) {
        return knownTargetID == check.getInstanceID() && target.getBoardLocation() == check.getInstancePosition().getBoardLocation();
    }

    /** Return if check is targeted by this, including its Lane, File, Board Location, and CardField State. Does NOT check instanceID. */
    public boolean isOnFieldTarget(LivingObject check) { return target == check.getInstancePosition(); }

    public TargetInstance(Position target, int knownTargetID) {
        this.target = target;
        this.knownTargetID = knownTargetID;
    }

    public TargetInstance(Position target) {
        if (target.getBoardLocation() != BoardLocation.FIELD) throw new IllegalArgumentException("Position of Target not on field.");
        this.target = target;
        this.knownTargetID = 0;
    }
}
