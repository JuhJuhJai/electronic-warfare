package ew.playerData;

import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;

import javax.smartcardio.Card;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.random.RandomGenerator;

public class CardCollection {
    private final ConcurrentHashMap<CardStored, Integer> storage;
    private final Commander owner;

    public CardCollection(Commander owner) {
        this.owner = owner;
        storage = new ConcurrentHashMap<>();
    }

    public CardCollection(Commander owner, Map<CardStored, Integer> startingCollection) {
        this.owner = owner;
        this.storage = (ConcurrentHashMap<CardStored, Integer>) startingCollection;
    }

    /// @return A random collection with the given number of normal attack, normal production, production decisive, and attack decisive.
    public static CardCollection random(Commander owner, int attackCards, int productionCards, int attackDecisive, int productionDecisive, RandomGenerator random) {
        HashMap<CardStored, Integer> store = new HashMap<>();
        Set<CardDefinition> reference = CardDefinition.getPlayableCards();

        List<CardDefinition> attackList = reference.stream().filter(e -> e.type == CardType.ATTACK && !e.isDecisive).toList();
        if (!attackList.isEmpty()) for (int i = 0; i < attackCards; i++) {
            CardStored card = new CardStored(attackList.get(random.nextInt(0, attackList.size())).cardID, CardModifier.NORMAL);
            store.merge(card, 1, Integer::sum);
        }

        List<CardDefinition> productionList = reference.stream().filter(e -> e.type == CardType.PRODUCTION && !e.isDecisive).toList();
        if (!productionList.isEmpty()) for (int i = 0; i < productionCards; i++) {
            CardStored card = new CardStored(productionList.get(random.nextInt(0, productionList.size())).cardID, CardModifier.NORMAL);
            store.merge(card, 1, Integer::sum);
        }

        List<CardDefinition> attackDecisiveList = reference.stream().filter(e -> e.type == CardType.ATTACK && e.isDecisive).toList();
        if (!attackDecisiveList.isEmpty()) for (int i = 0; i < attackDecisive; i++) {
            CardStored card = new CardStored(attackDecisiveList.get(random.nextInt(0, attackDecisiveList.size())).cardID, CardModifier.NORMAL);
            store.merge(card, 1, Integer::sum);
        }

        List<CardDefinition> productionDecisiveList = reference.stream().filter(e -> e.type == CardType.PRODUCTION && e.isDecisive).toList();
        if (!productionDecisiveList.isEmpty()) for (int i = 0; i < productionDecisive; i++) {
            CardStored card = new CardStored(productionDecisiveList.get(random.nextInt(0, productionDecisiveList.size())).cardID, CardModifier.NORMAL);
            store.merge(card, 1, Integer::sum);
        }

        return new CardCollection(owner, new ConcurrentHashMap<>(store));
    }

    public ConcurrentHashMap<CardStored, Integer> getStorage() { return storage; }
    public Commander getOwner() { return owner; }

    public void addCard(CardStored card) { storage.put(card, 1); }
    public void addCard(CardStored card, int amount) { storage.put(card, amount); }
    public void addCards(Map<CardStored, Integer> cards) { storage.putAll(cards); }

    public void removeCard(CardStored card, int amount) {
        if (storage.get(card) - amount < 0) throw new RuntimeException("Unable to remove " + amount + " of " + card +
            " from (" + owner.name + ", " + owner.getPlayerID() + " CardCollection.");
        storage.replace(card, storage.get(card) - amount);
    }
}
