package ew.engine.board.cardInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.board.commanderInstance.Pile;
import ew.engine.board.effectInstance.*;
import ew.engine.cards.CardAttribute;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.cards.effects.AffectingType;
import ew.engine.cards.effects.Effect;
import ew.engine.resolver.view.View;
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
    private final static List<AffectingType> affecting = List.of(AffectingType.Card, AffectingType.CardOrCommander);
    public List<AffectingType> affectsThis() { return affecting; }
    public CardDefinition original() { return original; }
    public Class<? extends View> viewClass() { return View.CardView.class; }

    final CardDefinition original;
    final CardModifier modifier; // for displaying the card

    CardType typeInstance;
    int healthMaxInstance;
    int healthInstance;
    CardAttribute attributeInstance;
    String nameInstance;
    EffectInstance instancedPlaceCost;
    List<EffectInstance> instancedEffects = new ArrayList<EffectInstance>();
    int cardInstanceId;
    int cardPriority;
    final CommanderInstance owner;
    SideID ownerInstance;
    SideID controller = SideID.NEUTRAL;
    SideID user;
    ArrayList<CounterType> counters = new ArrayList<>();
    Position position;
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
    Position undisplacementPosition = null;
    EffectDurationInstance undisplacementTime = null;
    List<Integer> usedByEffectID;

    List<TargetInstance> target = new ArrayList<>();
    int Xvariable = 0;
    int Qvariable = 0;
    int declaredNum = 0;
    String declaredName = ""; // x = cardID associated with declared name in CardDefinition
    int declaredLane = 0;
    CardAttribute declaredAttribute = null;
    Pile declaredPile = null;
    Direction declaredDirection = null;
    List<Integer> declaredChoice =  new ArrayList<>(2); // for "Choose x: ..." effects.
    List<ContinuousInstance> continuousList = new ArrayList<>();

    CardInstance thisCardsRider = null;

    public static CardInstance of(CommanderInstance owner, CardStored card, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        return new CardInstance(owner, CardDefinition.fromInt(card.cardID()), card.modifier(), nextCardIDs, nextEffectIDs);
    }

    /// For any card made during the course of the game.
    /// @param modifier set to the modifier of the card that created the card
    public static CardInstance token(CommanderInstance owner, CardDefinition newCard, CardModifier modifier, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        return new CardInstance(owner, newCard, modifier, nextCardIDs, nextEffectIDs);
    }

    private CardInstance(CommanderInstance owner, CardDefinition reference, CardModifier mod, AtomicInteger nextCardIDs, AtomicInteger nextEffectIDs) {
        this.original = reference;
        this.typeInstance = reference.type;
        this.healthInstance = reference.health;
        this.attributeInstance = reference.attribute;
        this.nameInstance = reference.name;
        this.isTokenInstance = reference.isToken;
        this.isDecisiveInstance = reference.isDecisive;

        this.owner = owner;
        this.ownerInstance = owner.getUser();
        this.user = owner.getSide();
        this.position = owner.getSide() == SideID.ONE ?
            Position.Pile(BoardLocation.DECK_ONE, CardRideState.NORMAL, owner.getDeck().contents.size())
            : Position.Pile(BoardLocation.DECK_TWO, CardRideState.NORMAL, owner.getDeck().contents.size());
        this.modifier = mod;
        this.cardInstanceId = this.cardPriority = nextCardIDs.getAndIncrement();
        this.instancedPlaceCost = new EffectInstance(reference.placeCost, this, 0, nextEffectIDs);
        for (Effect effect : reference.effects) instancedEffects.add(new EffectInstance(effect, this, 0, nextEffectIDs));
    }

    public CardModifier getModifier() { return modifier; }
    public LivingObject getSelf() { return this; }
    // Getters and setters for resolution purposes.
    public CardType getCardTypeInstance() { return typeInstance; }
    public String getNameInstance()     { return nameInstance; }
    public List<EffectInstance> getInstancedEffects() { return instancedEffects; }
    public EffectInstance getInstancedPlaceCost() { return instancedPlaceCost; }
    public Position getPosition()       { return position; }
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
    public int getDeclaredNum()         { return declaredNum; }
    public String getDeclaredName()        { return declaredName; }
    public int getDeclaredLane()        { return declaredLane; }
    public CardAttribute getDeclaredAttribute()   { return declaredAttribute; }
    public Pile getDeclaredPile()        { return declaredPile; }
    public Direction getDeclaredDirection() { return declaredDirection; }
    public List<Integer> getDeclaredChoices() { return declaredChoice; }
    public boolean isNegated()          { return isNegated; }
    public List<CounterType> getCounters()  { return counters; }
    public boolean hasCounter(CounterType counter) { return counters.contains(counter); }
    /** True if any counter in the list matches with a counterType of the obj */
    public boolean hasCounter(List<CounterType> counters) { return !counters.stream().filter(this.counters::contains).toList().isEmpty(); }    public List<TargetInstance> getTarget() { return target; }
    public boolean getCommanderOneVis() { return commanderOneVis; }
    public boolean getCommanderTwoVis() { return commanderTwoVis; }
    public boolean isFaceUp()           { return faceUp; }
    public boolean isRevealed()         { return revealed; }
    public boolean isShrouded()         { return shrouded; }
    public boolean wasShroudedThisTurn() { return shroudedThisTurn; }
    public Position getUndisplacementLocation() { return undisplacementPosition; }
    public EffectDurationInstance getUndisplacementTime() { return undisplacementTime; }
    public boolean isDestroyed()        { return isDestroyed; }
    public boolean isExcavated()        { return isExcavated; }
    public boolean isSearched()         { return isSearched; }
    public boolean isTokenInstance()    { return isTokenInstance; }
    public boolean isDecisiveInstance() { return isDecisiveInstance; }
    public boolean isOccupying()        { return occupiesZone; }
    public List<Integer> getUsedByEffectID() { return usedByEffectID; }
    public CardInstance getThisCardsRider() { return thisCardsRider; }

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
    public void setDeclaredNum(int d)   { declaredNum = d; }
    public void setDeclaredName(String d) { declaredName = d; }
    public void setDeclaredLane(int d)  { declaredLane = d; }
    public void setDeclaredAttribute(CardAttribute d)   { declaredAttribute = d; }
    public void setDeclaredPile(Pile d)  { declaredPile = d; }
    public void setDeclaredDirection(Direction d)   { declaredDirection = d; }
    public void setDeclaredChoices(List<Integer> choice) { declaredChoice = choice; }

    public void addCounter(CounterType counter, int amount) {
        if (amount < 0) return;
        while (amount > 0) {
            this.counters.add(counter);
            amount--;
        }
    }
    public void removeCounter(CounterType counter, int amount) {
        for (int i = 0; i < counters.size(); i++) {
            if (counters.get(i) == counter) {
                counters.remove(i);
                amount--;
                if (amount == 0) break;
                i--;
            }
        }
        if (amount != 0) throw new RuntimeException(cardInstanceId + " doesn't have enough " + counter + " counters to remove.");
    }
    public void setCommanderOneVis(boolean vis)     { this.commanderOneVis = vis; }
    public void setCommanderTwoVis(boolean vis)     { this.commanderTwoVis = vis; }
    public void setFaceUp(boolean faceUp)           { this.faceUp = faceUp; }
    public void setRevealed(boolean revealed)       { this.revealed = revealed; }
    public void setShrouded(boolean shrouded)       { this.shrouded = shrouded; }
    public void setShroudedThisTurn(boolean shroudedThisTurn) { this.shroudedThisTurn = shroudedThisTurn; }
    public void setUndisplacementPosition(Position pos) { this.undisplacementPosition = pos; }
    public void setUndisplacementTime(EffectDurationInstance undisplacementTime) { this.undisplacementTime = undisplacementTime; }
    public void setNegated(boolean negated)         { this.isNegated = negated; }
    public void setZoneOccupation(boolean occupies) { this.occupiesZone = occupies; }
    public void setExcavated(boolean excavated)     { this.isExcavated = excavated; }
    public void setSearched(boolean searched)       { this.isSearched = searched; }
    public void setDestroyedState(boolean destroyed) { this.isDestroyed = destroyed; }
    public void addTarget(TargetInstance target)     { this.target.add(target); }
    public void addTarget(List<TargetInstance> target) { this.target.addAll(target); }
    public void clearTargets()                       { this.target = new ArrayList<>(); }
    public void setDecisiveState(boolean isDecisive) { this.isDecisiveInstance = isDecisive; }
    public void setTokenState(boolean isToken)       { this.isTokenInstance = isToken; }
    public void setUsedByEffectID(List<Integer> usingEffectID) { this.usedByEffectID = usingEffectID; }
    public void setThisCardsRider(CardInstance rider) { this.thisCardsRider = rider; }

    public boolean equals(Object o) {
        if (!(o instanceof CardInstance other)) return false;
        return other.getInstanceID() == cardInstanceId;
    }
    public int hashCode() {
        return Objects.hash(original, cardInstanceId);
    }
    public String toString() { return nameInstance + " cardID " + cardInstanceId + " at " + position; }
}
