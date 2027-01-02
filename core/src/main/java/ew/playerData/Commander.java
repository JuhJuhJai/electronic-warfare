package ew.playerData;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.random.RandomGenerator;

/** This is an information class that the server uses. */
public class Commander {
    private final static AtomicLong nextCommanderID = new AtomicLong(1);
    final long playerID;
    String name;
    /// Must be immediately set by any constructor.
    CardCollection collection;
    final List<Deck> savedDecks = new ArrayList<>();
    int datagrams = 0;
    int selectedDeck = 0;
    int wins = 0;
    int losses = 0;
    int draws = 0;

    /** Returns a commander which has the starter collection and starter decks. */
    public static Commander starter(String name) {
        throw new IllegalArgumentException("Starter Commander not implemented.");
    }

    /** Returns a commander which has a random collection and random deck from that collection. */
    public static Commander random(String name, RandomGenerator random) {
        long playerID = nextCommanderID.getAndIncrement();
        Commander c =  new Commander(playerID, name);
        CardCollection randomCollection =
            CardCollection.random(c, 50, 50, 1, 1, random);
        c.collection = randomCollection;
        c.savedDecks.add(Deck.random(randomCollection, c, random));
        return c;
    }

    /** Returns a commander with the given function for a deck, once the commander is created.
     * @param deck is a function since a deck also points to its creator.
     */
    public static Commander withDeck(String name, Function<Commander, Deck> deck) {
        long playerID = nextCommanderID.getAndIncrement();
        Commander c =  new Commander(playerID, name);
        Deck start = deck.apply(c);
        c.collection = new CardCollection(c, start.getCards());
        c.savedDecks.add(start);
        return c;
    }

    public static Commander empty(String name) {
        long playerID = nextCommanderID.getAndIncrement();
        Commander c = new Commander(playerID, name);
        c.collection = new CardCollection(c);
        return c;
    }

    @Override
    public boolean equals(Object obj) {
        if (!(obj instanceof Commander)) return false;
        return ((Commander) obj).getPlayerID() == playerID;
    }

    public String toString() {
        return name;
    }

    private Commander(long playerID, String name) {
        this.playerID = playerID;
        this.name = name;
    }

    public long getPlayerID() { return playerID; }
    public CardCollection getCardCollection() { return collection; }
    public String getName() { return name; }
    public List<Deck> getSavedDecks() { return savedDecks; }
    public int getDeckSelection() { return selectedDeck; }
    public Deck getCurrentDeck() { return getSavedDecks().get(getDeckSelection()); }
    public int getDatagrams() { return datagrams; }

    public void setName(String newName) { this.name = newName; }
    public void setSelectedDeck(int newSelection) { this.selectedDeck = newSelection; }
    public void setDatagrams(int datagrams) { this.datagrams = datagrams; }
    public void incrementWins() { this.wins++; }
    public void incrementLoss() { this.losses++; }
    public void incrementDraws() { this.draws++; }
}
