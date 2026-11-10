package ew.engine.resolver;

public enum VariableNumType {
    Num,

    /// x or the previously chosen x, sets the users x var
    XNum,
    /// set x, but the user must choose an even number
    EvenXNum,
    /// set x, but the user must choose an odd number
    OddXNum,
    /// previous x halved rounded up
    XHalvedUp,
    /// previous x halved rounded down
    XHalvedDown,

    /// ? num, sets the user's ? var
    QNum,
    /// previous ? halved rounded up
    QHalvedUp,
    /// previous ? halved rounded down
    QHalvedDown,

    // Below are declared values which are saved in the card until being received by its respective type.
    DeclaredNum,
    DeclaredName,
    DeclaredAttribute,
    DeclaredPile,
    DeclaredDirection,
    DeclaredLane,

    // Below are types for derived values that may change automatically with the gamestate.
    // These can be displayed for the player as changing numbers.
    BonusOnOpponentsSide,
    PerUniqueDamagedTarget, // for Piranha
    PerCardThisCardUses,
    MinCardThisCardUses,
    UsersPrecision,
    ThisCardsLanePos,
    ThisCardsEnergyCounters,

    // Below MUST resolve during resolution, as it checks something that can only happen during EffectChange
    // These are just displayed as ?, until the actual resolution
    ThisTargetsOriginalHealth,
    NumberOfCardsAffectedByLastEffect,
}
