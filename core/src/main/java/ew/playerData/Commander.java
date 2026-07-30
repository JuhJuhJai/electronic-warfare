package ew.playerData;

import java.util.ArrayList;
import java.util.List;

public class Commander {
    final long playerID;
    String name;
    final CardCollection collection;
    final ArrayList<Deck> savedDecks;
    final List<Integer> controllerIDs = new ArrayList<>();
    int selectedDeck = 0;
    int wins = 0;
    int losses = 0;

    public Commander(long playerID, String name) {
        this.playerID = playerID;
        this.name = name;
        this.collection = new CardCollection(playerID);
        this.savedDecks = new ArrayList<>();
    }

    public Commander(long playerID, String name, CardCollection collection, ArrayList<Deck> savedDecks) {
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
    public List<Integer> getControllerIDs() { return controllerIDs; }

    public void setName(String newName) { this.name = newName; }
    public void setSelectedDeck(int newSelection) { this.selectedDeck = newSelection; }
    public void incrementWins() { this.wins++; }
    public void incrementLoss() { this.losses++; }
    public void addControllerID(int controllerID) { controllerIDs.add(controllerID); }
    public void removeControllerID(int controllerID) { controllerIDs.remove(controllerID); }
}
