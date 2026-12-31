package ew.engine.board.commanderInstance;

public enum PileType {
    DrawPile,
    DecisivePile,
    Hand,
    DestroyedPile,
    DiscardPile,
    DisplacedPile;

    public int toDeclared() { return this.ordinal(); }
    public static PileType fromDeclared(int pile) { return values()[pile]; }
}
