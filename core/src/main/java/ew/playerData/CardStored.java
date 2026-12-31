package ew.playerData;

public record CardStored(int cardID, CardModifier modifier) {
    /// The hash of an enum is different each time the game is run, which would change the order of decks and collections,
    /// so the same seed would give different matches.
    @Override
    public int hashCode() { return 31 * cardID + modifier.ordinal(); }
}
