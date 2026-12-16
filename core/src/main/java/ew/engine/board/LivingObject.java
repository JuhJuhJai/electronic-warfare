package ew.engine.board;

import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.CounterType;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.effectInstance.EffectInstance;
import ew.engine.board.effectInstance.TargetInstance;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.cards.effects.AffectingType;

import java.util.List;
import java.util.Optional;

/** Implemented by CardInstance, CommanderInstance, and ZoneInstance. */
public interface LivingObject {
    default LivingObject getSelf() { return this; }
    /** True if any counter in the list matches with a counterType of the obj */
    default boolean hasCounter(List<CounterType> counters) {
        return !counters.stream().filter(getCounters()::contains).toList().isEmpty(); }
    default boolean hasCounter(CounterType counter) {
        return getCounters().contains(counter); }
    default int getCounterNum(CounterType type) {
        return Math.toIntExact(getCounters().stream().filter(c -> c.equals(type)).count()); }

    CardDefinition original();
    boolean equals(Object other);
    int hashCode();
    String toString();
    List<AffectingType> affectsThis();

    CardType getCardTypeInstance();
    String getNameInstance();
    /// Health max, health set to this when a card gets onto the field
    int getHealthMaxInstance();
    /// Current on the field, equal to HealthMaxInstance while off the field.
    int getHealthInstance();
    SideID getOriginalOwner();
    SideID getOwnerInstance();
    CardAttribute getInstanceAttribute();
    List<CounterType> getCounters();
    List<EffectInstance> getInstancedEffects();
    int getPriority();
    int getX();
    int getQ();
    List<Integer> getDeclaredNums();
    List<String> getDeclaredNames();
    List<ZoneInstance> getDeclaredZones();
    List<CardAttribute> getDeclaredAttributes();
    List<Pile> getDeclaredPiles();
    List<Direction> getDeclaredDirections();
    List<Integer> getDeclaredChoices();
    SideID getController();
    SideID getUser();
    /// immutable ID, unique to every LivingObject
    int getInstanceID();
    List<TargetInstance> getTarget();
    Position getInstancePosition();
    /// This is the "True" position of the living object.
    Position getUndisplacementPosition();
    EffectInstance getInstancedPlaceCost();
    boolean getCommanderOneVis();
    boolean getCommanderTwoVis();
    boolean isFaceUp();
    boolean isRevealed();
    boolean isShrouded();
    boolean wasShroudedThisTurn();
    boolean isNegated();
    boolean isDestroyed(); // for being destroyed on field
    boolean isExcavated();
    boolean isSearched();
    boolean isTokenInstance();
    boolean isDecisiveInstance();
    /// Only refers to the state of the {@code isOccupying} variable. Use {@code fieldOccupation} for a card that isn't destroyed on the field.
    boolean isOccupying();
    default boolean fieldOccupation() { return isOccupying() && !isDestroyed(); }
    List<Integer> getUsedByEffectID();

    /// Doesn't have any change on the game. Is primarily for tokens.
    void setInstancedPlaceCost(EffectInstance newPlaceCost);
    void setInstancedEffects(List<EffectInstance> newEffects);
    void setTypeInstance(CardType newType);
    void setNameInstance(String newName);
    void setOwnerInstance(SideID newOwner);
    /// What the health of something when it's placed on the field is set to
    void setHealthMaxInstance(int healthMaxInstance);
    /// The health on the field
    void setHealthInstance(int healthInstance);
    void setAttributeInstance(CardAttribute attribute);
    void addCounter(CounterType counter, int amount);
    void removeCounter(CounterType counter, int amount);
    void setPriority(int priority);
    void setPosition(Position newPosition);
    void setController(SideID newController);
    void setUser(SideID newUser);
    void setX(int x);
    void setQ(int q);
    void setCommanderOneVis(boolean vis);
    void setCommanderTwoVis(boolean vis);
    void setFaceUp(boolean faceUp);
    void setRevealed(boolean revealed);
    void setShrouded(boolean shrouded);
    void setShroudedThisTurn(boolean shroudedThisTurn);
    void setUndisplacementPosition(Position pos);
    void setNegated(boolean negated);
    void setZoneOccupation(boolean occupies);
    void setExcavated(boolean excavated);
    void setSearched(boolean searched);
    void setDestroyedState(boolean destroyed);
    void addTarget(TargetInstance target);
    void addTarget(List<TargetInstance> target);
    void clearTargets();
    void setDecisiveState(boolean isDecisive);
    void setTokenState(boolean isToken);
    void setUsedByEffectID(List<Integer> usingEffectID);
}
