package ew.playerData;

import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.random.RandomGenerator;

public class Deck {
    public final static int MIN_NORMAL_DECK_SIZE = 50;
    public final static int MAX_NORMAL_DECK_SIZE = 75;
    public final static int MAX_PRODUCTION_DECISIVE = 1;
    public final static int MAX_ATTACK_DECISIVE = 1;
    /// Should be set to 3 once I have enough cards.
    public final static int MAX_COPIES_PER_CARD = 8;
    private final static AtomicLong nextDeckID = new AtomicLong(1);

    private final Commander owner;
    private final long id;
    private String name;
    private final ConcurrentHashMap<CardStored, Integer> cards;

    public String toString() {
        StringBuilder builder = new StringBuilder();
        builder.append("Deck ").append(name).append(" by ").append(owner).append(" (").append(id).append(")");
        if (cards.isEmpty()) return builder.append(" is empty.").toString();
        record cardWithDefinition(CardDefinition card, CardModifier mod, int count) {}
        List<cardWithDefinition> cards = this.cards.entrySet().stream()
            .map(e ->
                new cardWithDefinition(CardDefinition.fromStored(e.getKey()),
                    e.getKey().modifier(),
                    e.getValue()))
            .toList();

        builder.append("\nDecisive Attack: ");
        cards.stream().filter(c -> c.card.isDecisive && c.card.type == CardType.ATTACK)
            .forEach(attackDecisive ->
                builder.append(attackDecisive.card.name).append(" (").append(attackDecisive.mod).append(")")
                    .append(" x").append(attackDecisive.count).append(" "));

        builder.append("\nDecisive Production: ");
        cards.stream().filter(c -> c.card.isDecisive && c.card.type == CardType.PRODUCTION)
            .forEach(productionDecisive ->
                builder.append(productionDecisive.card.name).append(" (").append(productionDecisive.mod).append(")")
                    .append(" x").append(productionDecisive.count).append(" "));

        List<cardWithDefinition> attackCards = cards.stream()
            .filter(c -> !c.card.isDecisive && c.card.type == CardType.ATTACK).toList();
        builder.append("\nAttack (").append(attackCards.stream().mapToInt(a -> a.count).sum()).append("): | ");
        attackCards.forEach(attack ->
                builder.append(attack.card.name).append(" (").append(attack.mod).append(")")
                    .append(" x").append(attack.count).append(" | "));

        List<cardWithDefinition> productionCards = cards.stream()
            .filter(c -> !c.card.isDecisive && c.card.type == CardType.PRODUCTION).toList();
        builder.append("\nProduction (").append(productionCards.stream().mapToInt(a -> a.count).sum()).append("): | ");
        productionCards.forEach(production ->
                builder.append(production.card.name).append(" (").append(production.mod).append(")")
                    .append(" x").append(production.count).append(" | "));
        return builder.toString();
    }

    public Deck(Commander owner, String name) {
        this.owner = owner;
        this.name = name;
        this.cards = new ConcurrentHashMap<>(77);
        this.id = nextDeckID.getAndIncrement();
    }

    /// Returns a new deck with the given map
    public Deck(Commander owner, String name, ConcurrentHashMap<CardStored, Integer> cards) {
        this.owner = owner;
        this.name = name;
        this.cards = cards;
        this.id = nextDeckID.getAndIncrement();
    }

    /// @return A random valid deck using cards from the given collection.
    /// @throws IllegalArgumentException if a valid deck cannot be made with the given collection.
    public static Deck random(CardCollection collection, Commander owner, RandomGenerator random) {
        if (collection.getStorage().entrySet().stream()
            .mapToInt(e ->
                CardDefinition.fromStored(e.getKey()).isDecisive
                    ? 0 : e.getValue())
            .sum() < Deck.MIN_NORMAL_DECK_SIZE) {
            throw new IllegalArgumentException("Collection of (" + collection.getOwner() + ") is not valid.");
        }
        ConcurrentHashMap<CardStored, Integer> randomDeck = new ConcurrentHashMap<>(77);

        List<CardDefinition> validCards = collection.getStorage().keySet().stream().map(CardDefinition::fromStored).toList();

        Map<Integer, Integer> validNormalCount = new HashMap<>(CardDefinition.values().length);
        validCards.stream()
            .filter(p -> !p.isDecisive)
            .forEach(c -> validNormalCount.put(c.cardID, 0));
        final List<CardDefinition> validNormalCards = validNormalCount.keySet().stream().map(CardDefinition::fromInt).toList();
        final int maxNormal = validNormalCards.size();
        int invalidAdds = 0;
        int RANDOM_DECK_SIZE = 75;
            // random.nextInt(Deck.MIN_NORMAL_DECK_SIZE, Deck.MAX_NORMAL_DECK_SIZE + 1);
        for (int i = 0; i < RANDOM_DECK_SIZE;) {
            // Get the card of what to add
            int cardID = validNormalCards.get(random.nextInt(0, maxNormal)).cardID;
            CardStored toAdd = new CardStored(cardID, CardModifier.NORMAL);
            // Get the random number to add
            int numToAdd = random.nextInt(1, Deck.MAX_COPIES_PER_CARD);
            // Get the maximum to add below the max copies
            int maxToAdd = Math.min(numToAdd, Deck.MAX_COPIES_PER_CARD - validNormalCount.get(cardID));
            // Get the minimum that wouldn't go over the max deck size
            int actuallyAdd = Math.min(maxToAdd, RANDOM_DECK_SIZE - i);
            if (maxToAdd == 0) { invalidAdds++; }
            randomDeck.merge(toAdd, actuallyAdd, Integer::sum);
            validNormalCount.merge(cardID, actuallyAdd, Integer::sum);
            i += actuallyAdd;

            if (invalidAdds > Deck.MIN_NORMAL_DECK_SIZE * 4)
                throw new RuntimeException("Unable to create collection with " + Deck.MAX_NORMAL_DECK_SIZE
                    + " and " + Deck.MAX_COPIES_PER_CARD + " maximum each of the "
                    + CardDefinition.getPlayableCards().size() + " cards that currently exist.");
        }

        List<CardDefinition> validDecisiveCards = validCards.stream()
            .filter(p -> p.isDecisive).toList();

        List<CardDefinition> validAttack = validDecisiveCards.stream()
            .filter(c -> c.type == CardType.ATTACK).toList();
        final int maxAttack = validAttack.size();
        if (!validAttack.isEmpty()) {
            for (int i = 0; i < Deck.MAX_ATTACK_DECISIVE; i++) {
                int cardID = validAttack.get(random.nextInt(0, maxAttack)).cardID;
                randomDeck.merge(new CardStored(cardID, CardModifier.NORMAL), 1, Integer::sum);
            }
        }

        List<CardDefinition> validProduction = validDecisiveCards.stream()
            .filter(c -> c.type == CardType.PRODUCTION).toList();
        final int maxProduction = validProduction.size();
        if (!validProduction.isEmpty()) {
            for (int i = 0; i < Deck.MAX_PRODUCTION_DECISIVE; i++) {
                int cardID = validProduction.get(random.nextInt(0, maxProduction)).cardID;
                randomDeck.merge(new CardStored(cardID, CardModifier.NORMAL), 1, Integer::sum);
            }
        }
        Deck deck = new Deck(owner, "Random", randomDeck);
        if (deck.isValid()) return deck;
        throw new RuntimeException("Deck.random() constructed an invalid deck.\n" + deck);
    }

    public void addCard(CardStored card, int num) {
        cards.merge(card, num, Integer::sum);
    }
    public void removeCard(CardStored card, int num) {
        cards.merge(card, num, (a, b) -> a - b);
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
    public boolean allCardsPlayable(CardCollection collection) {
        for (Map.Entry<CardStored, Integer> entry : collection.getStorage().entrySet()) {
            if (!cards.containsKey(entry.getKey()) || cards.get(entry.getKey()) <= 0) return false;
        }
        return true;
    }

    /// @return {@code true} if the deck is valid.
    /// @apiNote Should only be checked before a game is played with the deck, not when constructing a deck.
    public boolean isValid() {
        List<CardStored> inDeck = Collections.list(cards.keys());
        List<CardDefinition> cards = inDeck.stream().map(c -> CardDefinition.fromInt(c.cardID())).toList();

        // Check deck size
        Optional<Integer> numbers = this.cards.values().stream().reduce(Integer::sum);
        if (numbers.isEmpty()) return false;
        int totalCardNum = numbers.get();
        if (totalCardNum < MIN_NORMAL_DECK_SIZE || totalCardNum > MAX_NORMAL_DECK_SIZE
            + MAX_ATTACK_DECISIVE + MAX_PRODUCTION_DECISIVE) return false;

        // Check the copies per card
        if (this.cards.entrySet().stream().anyMatch(c ->
            c.getValue() > MAX_COPIES_PER_CARD))
            return false;

        // Check that all are allowed in deck
        if (cards.stream().anyMatch(c -> !c.isStorable())) return false;

        // Check the max attack and production decisive
        List<CardDefinition> decisive = cards.stream()
            .filter(c -> c.isDecisive)
            .toList();
        return decisive.size() <= MAX_ATTACK_DECISIVE + MAX_PRODUCTION_DECISIVE
            && decisive.stream().filter(c -> c.type == CardType.ATTACK).count() <= MAX_ATTACK_DECISIVE
            && decisive.stream().filter(c -> c.type == CardType.PRODUCTION).count() <= MAX_PRODUCTION_DECISIVE;
    }
}
