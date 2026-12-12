package ew.engine.board.commanderInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.LivingObject;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;

import java.util.List;
import java.util.Random;

public class Pile {
    public PileType type; // There's a world where these change. .
    public SideID owner;
    public List<CardInstance> contents;
    public Position position;

    /** Owner should not be SideID.Neutral. */
    public Pile(PileType type, SideID owner, List<CardInstance> contents) {
        this.type = type;
        this.owner = owner;
        this.contents = contents;
        this.position = getPosition(getBoardLocation());
    }

    public void updatePosition(BoardLocation location) {
        this.position = getPosition(location);
    }
    public Position getPosition() {
        return position;
    }
    /** Shuffles using the Fisher-Yates algorithm. */
    public void shuffle(long shuffleRandomness) {
        Random random = new Random(shuffleRandomness);
        for (int i = contents.size() - 1; i > 0; i--) {
            int j = random.nextInt(i); // random index from 0 to i
            CardInstance temp = contents.get(i);
            contents.remove(i);
            contents.add(i, contents.get(j));
            contents.remove(j);
            contents.add(j, temp);
        }
    }
    /// The card is first added to the new index, then removed from its old index.
    public void changePilePosition(CardInstance inPile, int newIndex) {
        contents.add(newIndex, inPile);
        for (int i = 0; i < contents.size(); i++) {
            if (i != newIndex && contents.get(i).equals(inPile)) {
                contents.remove(i);
                break;
            }
        }
    }

    private Position getPosition(BoardLocation location) {
        return Position.Pile(location, CardRideState.NORMAL, -1);
    }
    private BoardLocation getBoardLocation() {
        if (owner == SideID.ONE)
            return switch (type) {
                case Deck -> BoardLocation.DECK_ONE;
                case DecisiveDeck -> BoardLocation.DECISIVE_PILE_ONE;
                case Hand -> BoardLocation.HAND_ONE;
                case DestroyedPile -> BoardLocation.DESTROYED_PILE_ONE;
                case DiscardPile -> BoardLocation.DISCARD_PILE_ONE;
                case DisplacedPile -> BoardLocation.DISPLACED_PILE_ONE;
            };
        else if (owner == SideID.TWO)
            return switch (type) {
                case Deck -> BoardLocation.DECK_TWO;
                case DecisiveDeck -> BoardLocation.DECISIVE_PILE_TWO;
                case Hand -> BoardLocation.HAND_TWO;
                case DestroyedPile -> BoardLocation.DESTROYED_PILE_TWO;
                case DiscardPile -> BoardLocation.DISCARD_PILE_TWO;
                case DisplacedPile -> BoardLocation.DISPLACED_PILE_TWO;
            };
        else return BoardLocation.BOARD;
    }
}
