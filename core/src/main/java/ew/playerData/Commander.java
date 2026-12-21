package ew.playerData;

import ew.engine.cards.CardDefinition;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.random.RandomGenerator;

/** This is an information class that the server uses. */
public class Commander {
    final long playerID;
    String name;
    final CardCollection collection;
    final List<Deck> savedDecks;
    int datagrams = 0;
    int selectedDeck = 0;
    int wins = 0;
    int losses = 0;
    int draws = 0;

    /** Returns a commander which has the starter collection and starter decks. */
    public static Commander starter(long playerID, String name) {
        throw new IllegalArgumentException("Not implemented.");
    }

    /** Returns a commander which has a random collection of at least 77 cards (~75 cards + 2 decisive)
     * and a deck of 50-75 cards from that collection. */
    public static Commander random(long playerID, String name, RandomGenerator random) {
        CardCollection randomCollection = new CardCollection(playerID);
        for (int i = 0; i < Deck.MAX_DECK_SIZE;) {
            // Doesn't restrict the card to add, since I don't have enough cards to even make 50.
            int numToAdd = random.nextInt(1, 3);
            i += numToAdd;
            // starts from 2 to not hit Zone or Commander
            int addNum = random.nextInt(2, CardDefinition.values().length);
            for (int a = i; a > 0; a--) {
                CardStored stored = new CardStored(addNum, CardModifier.NORMAL);
                if (CardDefinition.fromInt(stored))
                randomCollection.addCard(new CardStored(addNum, CardModifier.NORMAL));
            }
        }
        Deck deck;
        int attempts = 0;
        do {
            deck = new Deck(playerID, name + "RandomDeck");
            for (int i = 0; i < random.nextInt(Deck.MIN_DECK_SIZE, Deck.MAX_DECK_SIZE); i++) {
                deck.addCard(Collections.list(randomCollection.getStorage().keys()).get(i));
            }
            attempts++;
        } while (!deck.isValid() && attempts <= 10);
        if (attempts == 10) throw new IllegalArgumentException("Real unlucky.");
        return new Commander(playerID, name, randomCollection, List.of(deck));
    }

    /** Returns a commander which has a collection every card in the deck and a deck of the given deck. */
    public static Commander givenDeck(long playerID, String name, Deck deck) {
        return new Commander(playerID, name, new CardCollection(playerID, deck.getCards()), List.of(deck));
    }

    public static Commander empty(long playerID, String name) {
        return new Commander(playerID, name, new CardCollection(playerID), new ArrayList<Deck>());
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Commander)) return false;
        return ((Commander) obj).getPlayerID() == playerID;
    }

    public String toString() {
        return name + " (" + wins + " - " + losses + " - " + draws + ")";
    }

    private Commander(long playerID, String name, CardCollection collection, List<Deck> savedDecks) {
        this.playerID = playerID;
        this.name = name;
        this.collection = collection;
        this.savedDecks = savedDecks;
    }

    public long getPlayerID() { return playerID; }
    public CardCollection getCardCollection() { return collection; }
    public String getName() { return name; }
    public List<Deck> getSavedDecks() { return savedDecks; }
    public int getSelectedDeck() { return selectedDeck; }
    public int getDatagrams() { return datagrams; }

    public void setName(String newName) { this.name = newName; }
    public void setSelectedDeck(int newSelection) { this.selectedDeck = newSelection; }
    public void setDatagrams(int datagrams) { this.datagrams = datagrams; }
    public void incrementWins() { this.wins++; }
    public void incrementLoss() { this.losses++; }
    public void incrementDraws() { this.draws++; }
}
