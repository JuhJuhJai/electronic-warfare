package ew.engine.resolver;

public enum VariableNumType {
    Num,
    RandomNum,
    ChosenNum,

    // This type returns the Modifier halved
    HalvedRoundedDown,
    HalvedRoundedUp,

    // On the variable effects, the modifier is a multiplier.
    SetAndReturnX,
    SetAndReturnEvenX,
    SetAndReturnOddX,
    PreviousX,

    SetAndReturnQ,
    PreviousQ,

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
