package ew.engine.board.cardInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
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
import ew.engine.cards.effects.Effect;
import ew.playerData.CardModifier;
import ew.playerData.CardStored;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * <p>Design note: a Card owns its own per-commander visibility (face-up / face-down /
 * revealed). The question "what does player X see of this card?" is answered BY the card,
 * which is why the board, hand, and piles simply hold {@code Card} references and never
 * store a separate visibility map. The per-player view of the whole game (see
 * {@code GameState.view(PlayerId)}) is built by asking each card for its viewer-visible form.
 */
public final class CardInstance implements LivingObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.Card, AffectingType.LivingObject);
    public List<AffectingType> affectsThis() { return affecting; }
    public CardDefinition original() { return original; }

    final CardDefinition original;
    final CardModifier modifier; // For displaying the card. No gameplay impact.

    CardType typeInstance;
    int healthMaxInstance;
    int healthInstance;
    CardAttribute attributeInstance;
    String nameInstance;
    EffectInstance instancedPlaceCost;
    List<EffectInstance> instancedEffects = new ArrayList<>(6);
    int cardInstanceId;
    int cardPriority;
    final CommanderInstance owner;
    SideID ownerInstance;
    SideID controller = SideID.NEUTRAL;
    SideID user;
    ArrayList<CounterType> counters = new ArrayList<>(5);
    Position position;
    Position undisplacementPosition;
    boolean commanderOneVis = false;
    boolean commanderTwoVis = false;
    boolean faceUp = false;
    boolean revealed = false;
    boolean shrouded = false;
    boolean shroudedThisTurn = false;
    boolean occupiesZone = false;
    boolean isNegated = false;
    boolean isDestroyed = false; // for when the card is destroyed on the field. False when a card is in the destroyed pile.
    boolean isExcavated = false;
    boolean isSearched = false;
    boolean isDecisiveInstance;
    boolean isTokenInstance;
    List<Integer> usedByEffectID = new ArrayList<>(1);

    List<TargetInstance> target = new ArrayList<>(3);
    List<TargetInstance> declaredTargets = new ArrayList<>(3);
    int Xvariable = 0;
    int Qvariable = 0;
    final List<Integer> declaredNum = new ArrayList<>(2);
    final List<String> declaredName = new ArrayList<>(2);
    final List<ZoneInstance> declaredZones = new ArrayList<>(2);
    final List<CardAttribute> declaredAttribute = new ArrayList<>(2);
    final List<Pile> declaredPile = new ArrayList<>(2);
    final List<Direction> declaredDirection = new ArrayList<>(2);
    final List<Integer> declaredChoice =  new ArrayList<>(2); // for "Choose x: ..." effects.

    CardInstance thisCardsRider = null;

    /// To make a card at the beginning of the game using CardStored.
    public static CardInstance of(CommanderInstance owner, CardStored card, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        return new CardInstance(owner, owner == null ? SideID.ONE : owner.getSide(), CardDefinition.fromInt(card.cardID()), card.modifier(), nextCardIDs, nextEffectIDs);
    }

    /// For any card made during the course of the game.
    /// @param modifier should be set to the modifier of the card that created the card
    public static CardInstance token(CommanderInstance owner, CardDefinition newCard, CardModifier modifier, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        final CardInstance token = new CardInstance(owner, owner.getSide(), newCard, modifier, nextCardIDs, nextEffectIDs);
        // A token isn't in the game until it's placed.
        token.setPosition(Position.NOWHERE());
        token.setUndisplacementPosition(Position.NOWHERE());
        return token;
    }

    /// Returns a card instance only designed to be used in tests.
    public static CardInstance test(CardDefinition reference, SideID side, AtomicInteger nextCardID, AtomicInteger nextEffectID) {
        CardInstance test = new CardInstance(null, side, reference, CardModifier.NORMAL, nextCardID, nextEffectID);
        test.setPosition(Position.NOWHERE());
        test.setUndisplacementPosition(Position.NOWHERE());
        return test;
    }

    private CardInstance(CommanderInstance owner, SideID side, CardDefinition reference, CardModifier mod, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        this.original = reference;
        this.typeInstance = reference.type;
        this.healthInstance = reference.health;
        this.attributeInstance = reference.attribute;
        this.nameInstance = reference.name;
        this.isTokenInstance = reference.isToken;
        this.isDecisiveInstance = reference.isDecisive;

        this.owner = owner;
        this.ownerInstance = side;
        this.user = side;
        this.position = side == SideID.ONE ?
            Position.pile(BoardLocation.DECK_ONE, CardRideState.NORMAL)
            : Position.pile(BoardLocation.DECK_TWO, CardRideState.NORMAL);
        this.undisplacementPosition = position;
        this.modifier = mod;
        this.cardInstanceId = this.cardPriority = nextCardIDs.getAndIncrement();
        this.instancedPlaceCost = new EffectInstance(reference.placeCost, this, 0, nextEffectIDs);
        for (Effect effect : reference.effects) instancedEffects.add(new EffectInstance(effect, this, 0, nextEffectIDs));
    }

    public boolean equals(Object o) {
        if (!(o instanceof CardInstance other)) return false;
        return other.getInstanceID() == cardInstanceId;
    }
    public int hashCode() {
        return Objects.hash(cardInstanceId);
    }
    public String toString() { return nameInstance + " (" + user + ", " + cardInstanceId + ") " + healthInstance + " / " + healthMaxInstance + " at " + position; }
    public String toStringNoPosition() { return nameInstance + " (" + user + ", " + cardInstanceId + ")"; }

    public CardModifier getModifier() { return modifier; }
    public CardInstance getThisCardsRider() { return thisCardsRider; }
    public void setThisCardsRider(CardInstance rider) { this.thisCardsRider = rider; }
    // Getters and setters for resolution purposes.
    public CardType getCardTypeInstance() { return typeInstance; }
    public String getNameInstance()     { return nameInstance; }
    public List<EffectInstance> getInstancedEffects() { return instancedEffects; }
    public EffectInstance getInstancedPlaceCost() { return instancedPlaceCost; }
    public Position getInstancePosition()       { return position; }
    public int getHealthMaxInstance()   { return healthMaxInstance; }
    public int getHealthInstance()              { return healthInstance; }
    public CardAttribute getInstanceAttribute() { return attributeInstance; }
    public SideID getOriginalOwner()            { return owner.getUser(); }
    public SideID getOwnerInstance()    { return ownerInstance; }
    public SideID getController()       { return controller; }
    public SideID getUser()             { return user; }
    public int getInstanceID()          { return cardInstanceId; }
    public int getPriority()            { return cardPriority; }
    public int getX()                   { return Xvariable; }
    public int getQ()                   { return Qvariable; }
    public List<Integer> getDeclaredNums()         { return declaredNum; }
    public List<String> getDeclaredNames()        { return declaredName; }
    public List<ZoneInstance> getDeclaredZones()        { return declaredZones; }
    public List<CardAttribute> getDeclaredAttributes()   { return declaredAttribute; }
    public List<Pile> getDeclaredPiles()        { return declaredPile; }
    public List<Direction> getDeclaredDirections() { return declaredDirection; }
    public List<Integer> getDeclaredChoices() { return declaredChoice; }
    public boolean isNegated()          { return isNegated; }
    public List<CounterType> getCounters()  { return counters; }
    public List<TargetInstance> getTarget() { return target; }
    public List<TargetInstance> getDeclaredTarget() { return declaredTargets; }
    public boolean getCommanderOneVis() { return commanderOneVis; }
    public boolean getCommanderTwoVis() { return commanderTwoVis; }
    public boolean isFaceUp()           { return faceUp; }
    public boolean isRevealed()         { return revealed; }
    public boolean isShrouded()         { return shrouded; }
    public boolean wasShroudedThisTurn() { return shroudedThisTurn; }
    public Position getUndisplacementPosition() { return undisplacementPosition; }

    public boolean isDestroyed()        { return isDestroyed; }
    public boolean isExcavated()        { return isExcavated; }
    public boolean isSearched()         { return isSearched; }
    public boolean isTokenInstance()    { return isTokenInstance; }
    public boolean isDecisiveInstance() { return isDecisiveInstance; }
    public boolean isOccupying()        { return occupiesZone; }
    public List<Integer> getUsedByEffectID() { return usedByEffectID; }

    public void setInstancedEffects(List<EffectInstance> newEffects) { this.instancedEffects = newEffects; }
    public void setInstancedPlaceCost(EffectInstance newPlaceCost) { this.instancedPlaceCost = newPlaceCost; }
    public void setTypeInstance(CardType newType) { this.typeInstance = newType; }
    public void setNameInstance(String newName) { this.nameInstance = newName; }
    public void setOwnerInstance(SideID newOwner) { this.ownerInstance = newOwner; }
    public void setHealthInstance(int healthInstance) { this.healthInstance = healthInstance; }
    public void setHealthMaxInstance(int v) { this.healthMaxInstance = v; }
    public void setAttributeInstance(CardAttribute attribute) { this.attributeInstance = attribute; }
    public void setPriority(int priority) { cardPriority = priority; }
    public void setPosition(Position newPosition) { position = newPosition; }
    public void setController(SideID newController) { controller = newController; }
    public void setUser(SideID newUser) { user = newUser; }
    public void setX(int x)             { Xvariable = x; }
    public void setQ(int q)             { Qvariable = q; }
    public void setCommanderOneVis(boolean vis)     { this.commanderOneVis = vis; }
    public void setCommanderTwoVis(boolean vis)     { this.commanderTwoVis = vis; }
    public void setFaceUp(boolean faceUp)           { this.faceUp = faceUp; }
    public void setRevealed(boolean revealed)       { this.revealed = revealed; }
    public void setShrouded(boolean shrouded)       { this.shrouded = shrouded; }
    public void setShroudedThisTurn(boolean shroudedThisTurn) { this.shroudedThisTurn = shroudedThisTurn; }
    public void setUndisplacementPosition(Position pos) { this.undisplacementPosition = pos; }
    public void setNegated(boolean negated)         { this.isNegated = negated; }
    public void setZoneOccupation(boolean occupies) { this.occupiesZone = occupies; }
    public void setExcavated(boolean excavated)     { this.isExcavated = excavated; }
    public void setSearched(boolean searched)       { this.isSearched = searched; }
    public void setDestroyedState(boolean destroyed) { this.isDestroyed = destroyed; }
    public void setDecisiveState(boolean isDecisive) { this.isDecisiveInstance = isDecisive; }
    public void setTokenState(boolean isToken)       { this.isTokenInstance = isToken; }
    public void setUsedByEffectID(List<Integer> usingEffectID) { this.usedByEffectID = usingEffectID; }
}
