package ew.engine.board;

public enum BoardLocation {
    /// This position is used only for a place that is not usable in the game.
    BOARD(false),

    FIELD(true),

    /// used for direct targets on commander one
    COMMANDER_ONE(true),
    DECK_ONE(false),
    HAND_ONE(false),
    DECISIVE_PILE_ONE(false),
    DESTROYED_PILE_ONE(true),
    DISCARD_PILE_ONE(true),
    DISPLACED_PILE_ONE(true),

    /// used for direct targets on commander two
    COMMANDER_TWO(true),
    DECK_TWO(false),
    HAND_TWO(false),
    DECISIVE_PILE_TWO(false),
    DESTROYED_PILE_TWO(true),
    DISCARD_PILE_TWO(true),
    DISPLACED_PILE_TWO(true),

    REMOVED_FROM_GAME(true);

    /// Things in a public board location are set to be face up while in the location,
    /// unless otherwise set by something else.
    private final boolean isPublic;

    BoardLocation(boolean isPublic) { this.isPublic = isPublic; }

    public boolean isPublicLocation() { return this.isPublic; }
    public int toDeclared() {
        return this.ordinal();
    }
    public static BoardLocation fromDeclared(int declared) {
        return values()[declared];
    }
    public boolean isOne() { return this.ordinal() >= 2 && this.ordinal() <= 8; }
    public boolean isTwo() { return this.ordinal() >= 9 && this.ordinal() <= 15; }


    /// This position is used only for a place that is not usable in the game.
    public boolean isBoard() {
        return this == BOARD;
    }

    public boolean isField() {
        return this == FIELD;
    }

    public boolean isCommander() {
        return this == COMMANDER_ONE || this == COMMANDER_TWO;
    }

    public boolean isFieldOrCommander() { return isField() || isCommander(); }

    public boolean isHand() {
        return this == HAND_ONE || this == HAND_TWO;
    }

    public boolean isDeck() {
        return this == DECK_ONE || this == DECK_TWO;
    }

    public boolean isDecisivePile() {
        return this == DECISIVE_PILE_ONE || this == DECISIVE_PILE_TWO;
    }

    public boolean isDestroyedPile() {
        return this == DESTROYED_PILE_ONE || this == DESTROYED_PILE_TWO;
    }

    public boolean isDiscardPile() {
        return this == DISCARD_PILE_ONE || this == DISCARD_PILE_TWO;
    }

    public boolean isDisplacedPile() {
        return this == DISPLACED_PILE_ONE || this == DISPLACED_PILE_TWO;
    }
}
