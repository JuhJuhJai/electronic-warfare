package ew.playerData;

import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class Deck {
    public final static int MIN_DECK_SIZE = 50;
    public final static int MAX_DECK_SIZE = 75;
    public final static int MAX_PRODUCTION_DECISIVE = 1;
    public final static int MAX_ATTACK_DECISIVE = 1;
    public final static int MAX_COPIES_PER_CARD = 3;

    private final long owner;
    private String name;
    private final ConcurrentHashMap<CardStored, Integer> cards;

    public Deck(long owner, String name) {
        this.owner = owner;
        this.name = name;
        this.cards = new ConcurrentHashMap<>();
    }

    public Deck(long owner, String name, ConcurrentHashMap<CardStored, Integer> cards) {
        this.owner = owner;
        this.name = name;
        this.cards = cards;
    }

    public void addCard(CardStored card) {
        cards.put(card, cards.get(card) + 1);
    }
    public void removeCard(CardStored card) {
        cards.put(card, cards.get(card) - 1);
        if (cards.get(card) <= 0) cards.remove(card);
    }

    /// @return The name of the deck.
    public String getName() { return name; }
    public int getSize() { return cards.size(); }
    public Map<CardStored, Integer> getCards() { return cards; }

    public void changeName(String name) { this.name = name; }

    /**
     * @return {@code true} If, given a card collection, every card
     * (not counting modifier) in the deck is also in the collection.
     */
    public boolean allCardsOwned(CardCollection collection) {
        for (Map.Entry<CardStored, Integer> entry : collection.getStorage().entrySet()) {
            if (!cards.containsKey(entry.getKey()) || cards.get(entry.getKey()) <= 0) return false;
        }
        return true;
    }

    /// @return {@code true} if the deck is valid.
    public boolean isValid() {
        List<CardStored> inDeck = Collections.list(cards.keys());
        List<CardDefinition> cards = inDeck.stream().map(c -> CardDefinition.fromInt(c.cardID())).toList();

        long normalCardNum = cards.stream().filter(c -> !c.isDecisive).count();
        if (normalCardNum < MIN_DECK_SIZE || normalCardNum > MAX_DECK_SIZE) return false;

        // Not enough cards yet.
        // if (cards.stream().anyMatch(c -> cards.stream().filter(card -> card.equals(c)).count() > MAX_COPIES_PER_CARD))

        List<CardDefinition> decisive = cards.stream()
            .filter(c -> c.isDecisive)
            .toList();
        return decisive.size() <= MAX_ATTACK_DECISIVE + MAX_PRODUCTION_DECISIVE
            && decisive.stream().filter(c -> c.type == CardType.ATTACK).count() <= MAX_ATTACK_DECISIVE
            && decisive.stream().filter(c -> c.type == CardType.PRODUCTION).count() <= MAX_PRODUCTION_DECISIVE;
    }
}
