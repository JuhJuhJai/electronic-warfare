package ew.engine.resolver;

public enum VariableNumType {
    Num,
    RandomNum,
    ChosenNum,

    /// Returns the modifier doubled.
    Doubled,
    /// Returns the modifier halved, rounded down.
    HalvedRoundedDown,
    /// Returns the modifier halved, rounded up.
    HalvedRoundedUp,

    // On the variable effects, the modifier is a multiplier.
    SetAndReturnX,
    SetAndReturnEvenX,
    SetAndReturnOddX,
    PreviousX,

    SetAndReturnQ,
    PreviousQ,

    FirstDeclaredNum,
    SecondDeclaredNum,

    // Below are types for derived values that may change automatically with the gamestate.
    // These can be displayed for the player as changing numbers.
    BonusForThisOnOpponentsSide,
    PerUniqueDamagedTarget, // for Piranha
    PerCardThisCardUses,
    MinCardThisCardUses,
    UsersPrecision,
    ThisCardsLanePos,
    ThisCardsEnergyCounters,
    UsersHealth,
    UsersOriginalHealth,
    UsersCommanderHealth,
    OpponentCommanderHealth,
    FaceUpShroudableCardsControlled,
    TriggerChainLength,

    // Below MUST resolve during resolution, as it checks something that can only happen during EffectChange
    // These are just displayed as ?, until the actual resolution
    ThisTargetsOriginalHealth,
    /// Do not use on a Condition.
    NumberAffectedByLastEffect;

    /// @return Whether the VariableNumType must be chosen by a player.
    /// @apiNote Condition cannot have a variableGameNum that is chosen.
    public boolean isChoosing() {
        return this == SetAndReturnX || this == SetAndReturnEvenX || this == SetAndReturnOddX;
    }
}
