package ew.engine.resolver;

public enum VariableNumType {
    Num,
    ChosenNum, // x
    SetNum, // ?

    // Below are declared values which are saved in the card until being received by its respective type.
    DeclaredNum,
    DeclaredName,
    DeclaredAttribute,
    DeclaredPile,
    DeclaredDirection,
    DeclaredChoice,

    // Below are types for derived values that may change automatically with the gamestate.
    BonusOnOpponentsSide,
    PerUniqueDamagedTarget, // for Piranha
    PerCardThisCardUses,
    MinCardThisCardUses,
    ThisTargetsHealth,
    Precision,
}
