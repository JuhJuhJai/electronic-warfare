package ew.engine.board.commanderInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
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
import ew.playerData.Commander;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * Everything that one commander owns: resources, hand, and off-field piles.
 */
public final class CommanderInstance implements LivingObject {
    private final static List<AffectingType> affecting = List.of(AffectingType.Commander, AffectingType.LivingObject);
    public List<AffectingType> affectsThis() { return affecting; }
    public CardDefinition original() { return CardDefinition.Commander; }

    final long playerCommanderID;

    public static final int STARTING_HEALTH = 20;
    public static final int STARTING_COLLECTION_BASE = 10;
    public static final int STARTING_MAX_HAND_SIZE = 6;
    /// Damage taken for each card a commander would draw from an empty deck.
    public static final int STARTING_DRAW_DAMAGE = 2;

    final SideID sideID;
    final Position position;
    final int instanceID;

    final String name;
    int healthMaxInstance = STARTING_HEALTH;
    int health = STARTING_HEALTH;
    final int priority;
    int material = 0;
    /// Only used at the start of the first turn.
    int startingMaterialPayment = 0;
    int collectionBase = STARTING_COLLECTION_BASE;
    int bonusCollection = 0;
    int maxHandSizeInstance = STARTING_MAX_HAND_SIZE;
    int drawDamageInstance = STARTING_DRAW_DAMAGE;
    final List<CounterType> counters = new ArrayList<>(3);
    List<EffectInstance> instancedEffects = new ArrayList<>(7);


    List<TargetInstance> target = new ArrayList<>(3);
    List<TargetInstance> declaredTargets = new ArrayList<>(3);
    List<Integer> usedByEffectID = new ArrayList<>(1);
    int Xvariable = 0;
    int Qvariable = 0;
    final List<Integer> declaredNum = new ArrayList<>(2);
    final List<String> declaredName = new ArrayList<>(2);
    final List<ZoneInstance> declaredZones = new ArrayList<>(2);
    final List<CardAttribute> declaredAttribute = new ArrayList<>(2);
    final List<Pile> declaredPile = new ArrayList<>(2);
    final List<Direction> declaredDirection = new ArrayList<>(2);
    final List<Integer> declaredChoice =  new ArrayList<>(2); // for "Choose x: ..." effects.

    // Piles. The top of the pile is the end of the pile.
    final Pile hand;
    final Pile drawPile;
    final Pile destroyedPile;
    final Pile discardPile;
    final Pile displacedPile;
    final Pile decisivePile;

    boolean passed = false; // unable to place any more cards by opportunity to play once passing.
    boolean negated = false;
    boolean opponentVis = true;
    boolean revealed = false;
    boolean isDestroyed = false; // set to true when health is zero.

    public CommanderInstance(Commander player, AtomicInteger livingID, AtomicInteger nextEffectIDs) {
        this.name = player.getName();
        this.playerCommanderID = player.getPlayerID();
        this.instanceID = livingID.getAndIncrement();
        this.sideID = instanceID == 1 ? SideID.ONE : SideID.TWO;
        this.position = sideID == SideID.ONE ? Position.COMMANDER_ONE() : Position.COMMANDER_TWO();
        this.priority = instanceID;
        for (Effect effect : CardDefinition.Commander.effects)
            this.instancedEffects.add(new EffectInstance(effect, this, 0, nextEffectIDs));

        hand          = new Pile(PileType.Hand, sideID, new ArrayList<>(10));
        drawPile      = new Pile(PileType.DrawPile, sideID, new ArrayList<>(60));
        destroyedPile = new Pile(PileType.DestroyedPile, sideID, new ArrayList<>());
        discardPile   = new Pile(PileType.DiscardPile, sideID, new ArrayList<>());
        displacedPile = new Pile(PileType.DisplacedPile, sideID, new ArrayList<>());
        decisivePile  = new Pile(PileType.DecisivePile, sideID, new ArrayList<>(2)); // (0-2 decisive cards)
    }

    @Override
    public String toString() {
        return "Commander " + sideID + " (" + name + ") (" + health + " / " + healthMaxInstance + ") (Material: " + material + " +" + (collectionBase + bonusCollection) + ")";
    }
    public boolean equals(Object o) {
        if (!(o instanceof CommanderInstance other)) return false;
        return other.getInstanceID() == instanceID;
    }
    public int hashCode() {
        return Objects.hash(instanceID);
    }

    // Low level state getters.
    public SideID getSide()            { return sideID; }
    public long getPlayerCommanderID() { return playerCommanderID; }
    public int getMaterial()           { return material; }
    public int getStartingMaterialPayment() { return startingMaterialPayment; }
    /** Returns the decreasing number of BASE collection. */
    public int getCollectionBase()  { return collectionBase; }
    /** The collection given by Production continuous, set when continuous resolve. */
    public int getBonusCollection() { return bonusCollection; }
    /** The max hand size for the aftermath discard, set when continuous resolve. */
    public int getMaxHandSizeInstance() { return maxHandSizeInstance; }
    /** The damage for each card that can't be drawn from an empty deck, set when continuous resolve. */
    public int getDrawDamageInstance() { return drawDamageInstance; }
    public boolean isPassed()         { return passed; }
    public String getNameInstance()         { return name; }
    public int getHealthInstance()          { return health; }
    public int getHealthMaxInstance()       { return healthMaxInstance; }
    public CardAttribute getInstanceAttribute() { return CardAttribute.none; }
    public CardType getCardTypeInstance()       { return CardType.COMMANDER; }
    public List<CounterType> getCounters()      { return counters; }
    public List<EffectInstance> getInstancedEffects() { return instancedEffects; }
    public boolean isNegated()          { return negated; }
    public int getX()                   { return Xvariable; }
    public int getQ()                   { return Qvariable; }
    public List<Integer> getDeclaredNums()         { return declaredNum; }
    public List<String> getDeclaredNames()        { return declaredName; }
    public List<ZoneInstance> getDeclaredZones()        { return declaredZones; }
    public List<CardAttribute> getDeclaredAttributes()   { return declaredAttribute; }
    public List<Pile> getDeclaredPiles()        { return declaredPile; }
    public List<Direction> getDeclaredDirections() { return declaredDirection; }
    public List<Integer> getDeclaredChoices()   { return declaredChoice; }
    public SideID getOriginalOwner()            { return sideID; }
    public SideID getOwnerInstance()    { return sideID; }
    public SideID getController()       { return sideID; }
    public SideID getUser()             { return sideID; }
    public int getInstanceID()          { return instanceID; }
    public int getPriority()            { return priority; }
    public List<TargetInstance> getTarget() { return target; }
    public List<TargetInstance> getDeclaredTarget() { return declaredTargets; }
    public Position getInstancePosition()           { return position; }
    /// for a commander, being visible to the other commander means they can see pile contents and material count.
    public boolean getCommanderOneVis() { return sideID == SideID.ONE || opponentVis; }
    public boolean getCommanderTwoVis() { return sideID == SideID.TWO || opponentVis; }
    public boolean isFaceUp()           { return true; }
    public boolean isRevealed()         { return revealed; }
    public boolean isShrouded()         { return false; }
    public boolean wasShroudedThisTurn() { return false; }
    public Position getUndisplacementPosition() { return position; }

    public boolean isDestroyed()        { return isDestroyed; } // Winning the game checks isDestroyed.
    public boolean isExcavated()        { return false; }
    public boolean isSearched()         { return false; }
    public boolean isTokenInstance()    { return false; }
    public boolean isDecisiveInstance() { return false; }
    public boolean isOccupying()        { return false; }
    public EffectInstance getInstancedPlaceCost() { return null; }
    public List<Integer> getUsedByEffectID() { return usedByEffectID; }

    public Pile getHand()          { return hand; }
    public Pile getDeck()          { return drawPile; }
    public Pile getDestroyedPile() { return destroyedPile; }
    public Pile getDiscardPile()   { return discardPile; }
    public Pile getDisplacedPile() { return displacedPile; }
    public Pile getDecisivePile()  { return decisivePile; }

    public List<Pile> getPiles() { return List.of(hand, drawPile, destroyedPile, discardPile, displacedPile, decisivePile); }

    /** Doesn't return cards a commander controls on the field. Use field.getCards() for that. */
    public List<CardInstance> getCards() {
        return Stream.of(hand, drawPile, destroyedPile, discardPile, displacedPile, decisivePile)
            .map(pile -> pile.contents)
            .flatMap(List::stream)
            .toList();
    }

    /// <p>Returns the remaining cards in the deck if numOfCards is greater than {@code drawPile.size()}.
    /// <p>if {@code numOfCards < 0}, doesn't return any cards.
    public List<CardInstance> getCardsFromTopOfDeck(int numOfCards) {
        if (numOfCards < 0) return List.of();
        // The top of the deck is the end of the list. A copy, since the cards are usually moved out of the deck after.
        final int size = drawPile.contents.size();
        return new ArrayList<>(drawPile.contents.subList(Math.max(size - numOfCards, 0), size)).reversed();
    }

    // Exceptions may be thrown for LivingObject cases that do not apply to Commanders.
    public void setInstancedEffects(List<EffectInstance> newEffects) { this.instancedEffects = newEffects; }
    public void setHealthInstance(int v)         { this.health = v; }
    public void setHealthMaxInstance(int v) { this.healthMaxInstance = v; }
    public void setOpportunities(List<EffectInstance> newOpportunities) { this.instancedEffects = newOpportunities; }
    public void setMaterial(int v)          { this.material = v; }
    public void setCollectionBase(int v)    { this.collectionBase = v; }
    public void setStartingMaterialPayment(int v) { this.startingMaterialPayment = v; }
    public void setBonusCollection(int v)   { this.bonusCollection = v; }
    public void setMaxHandSizeInstance(int v) { this.maxHandSizeInstance = v; }
    public void setDrawDamageInstance(int v)  { this.drawDamageInstance = v; }
    public void setPassed(boolean v)        { this.passed = v; }
    public void setInstancedPlaceCost(EffectInstance newPlaceCost) { throw new ClassCastException("Attempted to change place cost of " + this); }
    public void setTypeInstance(CardType newType) { throw new ClassCastException("Attempted to set " + this + " CardType."); }
    public void setNameInstance(String newName) { throw new ClassCastException("Attempted to set " + this + " name."); }
    public void setOwnerInstance(SideID newOwner) { throw new ClassCastException("Attempted to set " + this + " owner instance."); }
    public void setAttributeInstance(CardAttribute attribute) { throw new ClassCastException("Attempted to set " + this + " attribute."); }
    public void setPriority(int priority) { throw new ClassCastException("Attempted to set " + this + " priority."); }
    public void setPosition(Position newPosition) { throw new ClassCastException("Attempted to set " + this + " position."); }
    // changing *commander* control is actually so funny, but I won't allow it for now.
    public void setController(SideID newController) { throw new ClassCastException("Attempted to change " + this + " control"); }
    public void setUser(SideID newUser)     { throw new ClassCastException("Attempted to set " + this + " user."); }
    public void setX(int x)                 { Xvariable = x; }
    public void setQ(int q)                 { Qvariable = q; }

    //  Changing the visibility a commander has of themselves is also pretty interesting, but isn't allowed for now.
    public void setCommanderOneVis(boolean vis) { if (sideID == SideID.ONE) throw new ClassCastException("Attempted to change " + this + " visibility of themselves."); else opponentVis = vis; }
    public void setCommanderTwoVis(boolean vis) { if (sideID == SideID.ONE) opponentVis = vis; else throw new ClassCastException("Attempted to change " + this + " visibility of themselves."); }
    public void setFaceUp(boolean faceUp)       { throw new ClassCastException("Attempted to set " + this + " faceUp / faceDown status."); }
    public void setRevealed(boolean revealed)   { this.revealed = revealed; }
    public void setShrouded(boolean shrouded)   { throw new ClassCastException("Attempted to shroud " + this + "."); }
    public void setShroudedThisTurn(boolean shroudedThisTurn) { throw new ClassCastException("Attempted to set whether " + this + " was shrouded this turn."); }
    public void setUndisplacementPosition(Position pos) { throw new ClassCastException("Attempted to set " + this + " undisplacement position."); }

    // No cards currently negate the commander (rendering them unable to use their opportunity to play effects, except skipping, as that's not an change).
    public void setNegated(boolean negated)         { this.negated = negated; }
    public void setZoneOccupation(boolean occupies) { throw new ClassCastException("Attempted to change " + this + " zonePlacedOn occupation."); }
    public void setExcavated(boolean excavated)     { throw new ClassCastException("Attempted to change " + this + " excavation state."); }
    public void setSearched(boolean searched)       { throw new ClassCastException("Attempted to change " + this + " searched occupation"); }
    public void setDestroyedState(boolean destroyed) { this.isDestroyed = destroyed; }
    public void setDecisiveState(boolean isDecisive) { throw new ClassCastException("Attempted to change decisive state of " + this); }
    public void setTokenState(boolean isToken) { throw new ClassCastException("Attempted to change token state of " + this); }
    public void setUsedByEffectID(List<Integer> usingEffectID) { this.usedByEffectID = usingEffectID; }

    /**
     * Adds a card to a specified position. Removes the original card from its position.
     * If you want to make a commander add one of their cards to the opponent, then make them add it themselves.
     * Does not change face-up face-down status of the card.
     */
    public boolean moveCard(CardInstance card, Position newPosition, Position undisplacementPosition) {
        Consumer<Pile> move = p -> {
            removeCard(card, card.getInstancePosition().getBoardLocation());
            p.contents.add(card);
            card.setPosition(newPosition);
            card.setUndisplacementPosition(undisplacementPosition);
        };
        boolean wasRemoved = true;
        switch (newPosition.getBoardLocation()) {
            case DECK_ONE, DECK_TWO -> move.accept(drawPile); // It's the engine's job to shuffle after adding a card to the deck.

            case HAND_ONE, HAND_TWO -> move.accept(hand);

            case DESTROYED_PILE_ONE, DESTROYED_PILE_TWO -> move.accept(destroyedPile);

            case DISCARD_PILE_ONE , DISCARD_PILE_TWO -> move.accept(discardPile);

            case DISPLACED_PILE_ONE, DISPLACED_PILE_TWO -> move.accept(displacedPile);

            case DECISIVE_PILE_ONE, DECISIVE_PILE_TWO -> move.accept(decisivePile);

            default -> throw new IllegalArgumentException(this + " cannot add a card to " + newPosition);
        }
        return wasRemoved;
    }

    /** Removes a card from a commander's lists if it's in the location. */
    public void removeCard(CardInstance card, BoardLocation location) throws IllegalStateException {
        Consumer<Pile> remove = p -> {
            for (int i = 0; i < p.contents.size(); i++) {
                if (p.contents.get(i).equals(card)) {
                    p.contents.remove(i);
                    return;
                }
            }
            throw new IllegalArgumentException(card + " not fount at " + location + " for " + this);
        };
        switch(location) {
            case DECK_ONE, DECK_TWO -> { remove.accept(drawPile); }
            case HAND_ONE, HAND_TWO -> { remove.accept(hand); }
            case DESTROYED_PILE_ONE, DESTROYED_PILE_TWO -> { remove.accept(destroyedPile); }
            case DISCARD_PILE_ONE , DISCARD_PILE_TWO -> { remove.accept(discardPile); }
            case DISPLACED_PILE_ONE, DISPLACED_PILE_TWO -> { remove.accept(displacedPile); }
            case DECISIVE_PILE_ONE, DECISIVE_PILE_TWO -> { remove.accept(decisivePile); }
        }
    }

    /**
     * Precision = 5 minus the largest difference among the terminator piles, min 0
     * (CR13.12.1). The terminator piles are the destroyed, discarded, and displaced piles.
     */
    public int getPrecision() {
        int des = destroyedPile.contents.size();
        int dis = discardPile.contents.size();
        int disp = displacedPile.contents.size();
        int max = Math.max(des, Math.max(dis, disp)); // Get greatest size
        int min = Math.min(des, Math.min(dis, disp)); // Get lowest size
        return Math.max(0, 5 - (max - min));
    }
}
