package ew.playerData;

import ew.engine.cards.CardDefinition;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

public class CardCollection {
    private final ConcurrentHashMap<CardStored, Integer> storage;
    private final long ownerID;

    public CardCollection(long ownerID) {
        this.ownerID = ownerID;
        storage = new ConcurrentHashMap<>();
    }

    public CardCollection(long ownerID, Map<CardStored, Integer> startingCollection) {
        this.ownerID = ownerID;
        this.storage = (ConcurrentHashMap<CardStored, Integer>) startingCollection;
    }

    /// Returns a random collection of at least 77 cards (~75 cards + 2 decisive)
    public static CardCollection random(long ownerID, RandomGenerator random) {
        Map<CardStored, Integer> randomCollection = new ConcurrentHashMap<>();
        Set<CardDefinition> validCards = CardDefinition.getPlayableCards();
        List<CardDefinition> validNormalCards = validCards.stream()
            .filter(p -> !p.isDecisive).toList();
        final int maxInt = validNormalCards.size();
        for (int i = 0; i < Deck.MAX_DECK_SIZE;) {
            // Doesn't restrict from previous choices since there aren't enough cards yet.
            int cardID = random.nextInt(0, maxInt);
            int numToAdd = random.nextInt(1, 3);
            i += numToAdd;
            for (int a = i; a > 0; a--) {
                randomCollection.put(new CardStored(cardID, CardModifier.NORMAL), i);
            }
        }
        List<CardDefinition> validDecisiveCards = validCards.stream()
            .filter(p -> p.isDecisive).toList();
        // Then sort by finding one decisive card. It should not throw from the loop.
        return new CardCollection(ownerID, randomCollection);
    }

    public ConcurrentHashMap<CardStored, Integer> getStorage() { return storage; }

    public void addCard(CardStored card) { storage.put(card, 1); }
    public void addCard(CardStored card, int amount) { storage.put(card, amount); }
    public void addCards(Map<CardStored, Integer> cards) { storage.putAll(cards); }

    public void removeCard(CardStored card, int amount) {
        if (storage.get(card) - amount < 0) throw new RuntimeException("Unable to remove " + amount + " of " + card + " from " + ownerID + " CardCollection.");
        storage.replace(card, storage.get(card) - amount);
    }
}
