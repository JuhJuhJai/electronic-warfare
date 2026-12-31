package ew.engine.board.effectInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.ReferentialPosition;
import ew.engine.cards.effects.EffectChangeType;
import ew.server.controller.Controller;

import java.util.List;

/** Class used to store a card's Target for later use. */
public final class TargetInstance {
    Position target;
    final ImmutableEffectChangeObject from;
    int knownTargetID;

    public Position getTarget() { return target; }
    public int getKnownTargetID() { return knownTargetID; }
    public ImmutableEffectChangeObject getFrom() { return from; }

    public void setTarget(Position newTarget) { this.target = newTarget; }
    public void setKnownTargetID(int newID) { this.knownTargetID = newID; }

    public boolean isTarget(LivingObject check) {
        if (check.getInstancePosition().getBoardLocation().isFieldOrCommander()) return isOnFieldTarget(check);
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

    public static TargetInstance to(LivingObject from, LivingObject target, ImmutableEffectChangeObject change) {
        if (target.getInstancePosition().getBoardLocation().isFieldOrCommander()) {
            // A commander doesn't have a lane or file to make a reference with, and never changes position (CR17.3.5)
            if (target.getInstancePosition().getBoardLocation().isCommander()) return onField(change, target.getInstancePosition());
            // If the targeting card is on the field, make a reference
            if (from.getInstancePosition().getBoardLocation().isField())
                return onField(change, target.getInstancePosition().toReference(from));
            // If the targeting card is off the field, just use the target's positon
            else return onField(change, target.getInstancePosition());
        }
        else return offField(change, target.getInstancePosition(), target.getInstanceID());
    }

    private static TargetInstance onField(ImmutableEffectChangeObject change, Position target) {
        return new TargetInstance(target, 0, change);
    }

    private static TargetInstance offField(ImmutableEffectChangeObject change, Position target, int knownTargetID) {
        if (target.getBoardLocation() == BoardLocation.FIELD) throw new IllegalArgumentException("Position of offField target on field.");
        return new TargetInstance(target, knownTargetID, change);
    }

    private TargetInstance(Position target, int knownTargetID, ImmutableEffectChangeObject change) {
        this.target = target;
        this.knownTargetID = knownTargetID;
        this.from = change;
    }

    /// A TargetInstance's HashCode must be based on the identity of the target for
    /// choice resolution in Engine's setChoices {@code ChangeToAnotherValidTarget} resolution.
    @Override
    public int hashCode() {
        return super.hashCode();
    }
}
