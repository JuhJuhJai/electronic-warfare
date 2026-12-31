package ew.engine.board.commanderInstance;

import ew.engine.board.BoardLocation;
import ew.engine.board.Position;
import ew.engine.board.SideID;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.cardInstance.CardRideState;

import java.util.List;
import java.util.Random;
import java.util.random.RandomGenerator;

public class Pile {
    public final PileType type;
    public final SideID owner;
    public List<CardInstance> contents;
    public final Position position;

    public String toString() {
        StringBuilder builder = new StringBuilder(type.toString());
        if (!contents.isEmpty()) {
            builder.append(" with ").append(contents.stream().map(CardInstance::toStringNoPosition).toList());
        }
        return builder.toString();
    }

    /** Owner should not be SideID.Neutral. */
    public Pile(PileType type, SideID owner, List<CardInstance> contents) {
        this.type = type;
        this.owner = owner;
        this.contents = contents;
        this.position = Position.pile(getBoardLocation(), CardRideState.NORMAL);
    }
    /** Shuffles using the Fisher-Yates algorithm. */
    public void shuffle(long shuffleRandomness) {
        RandomGenerator random = new Random(shuffleRandomness);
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
    private BoardLocation getBoardLocation() {
        if (owner == SideID.ONE)
            return switch (type) {
                case DrawPile -> BoardLocation.DECK_ONE;
                case DecisivePile -> BoardLocation.DECISIVE_PILE_ONE;
                case Hand -> BoardLocation.HAND_ONE;
                case DestroyedPile -> BoardLocation.DESTROYED_PILE_ONE;
                case DiscardPile -> BoardLocation.DISCARD_PILE_ONE;
                case DisplacedPile -> BoardLocation.DISPLACED_PILE_ONE;
            };
        else if (owner == SideID.TWO)
            return switch (type) {
                case DrawPile -> BoardLocation.DECK_TWO;
                case DecisivePile -> BoardLocation.DECISIVE_PILE_TWO;
                case Hand -> BoardLocation.HAND_TWO;
                case DestroyedPile -> BoardLocation.DESTROYED_PILE_TWO;
                case DiscardPile -> BoardLocation.DISCARD_PILE_TWO;
                case DisplacedPile -> BoardLocation.DISPLACED_PILE_TWO;
            };
        else return BoardLocation.BOARD;
    }
}
