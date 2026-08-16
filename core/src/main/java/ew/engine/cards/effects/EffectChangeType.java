package ew.engine.cards.effects;

/**
 * <p>Every possible effect type that can occur in the game.
 * <p>This requires every effect (including type) because there are many possible types for each
 * effect change, past strength, which *could* be made into something like an index system for
 * each type in the Effect Change (1 = EnergyCounter, 2 = BountyCounter, etc. with AddCounter
 * being the one type) but then the cards wouldn't be human-readable from just their descriptions.
 *
 * <p>Includes all effects in the Simultaneous Resolution Order:
 * Pay → Target → Declare → Reveal → Unshroud → Shuffle → Discard → Draw → Place → Search →
 * Excavate → Displace → Undisplace → Ride → Swap → Warp → Move → Gain/Lose Material →
 * Add Counters → Remove Counters → Restore → Damage → Destroy → Send to Decisive Deck →
 * Change Control → Add Name → Add Effect → Unreveal → Shroud → Add Phase → Skip Phase →
 * Remove Phase → Change Target → Change/Remove Name → Change/Remove Effect → Negate
 */
public enum EffectChangeType {
    // The following are effects referenced in the Simultaneous Resolution Order
    PayMaterial, PayHealth,
    Target, RandomTarget,
    DeclareNum, DeclareName, DeclareAttribute, DeclarePile, DeclareDirection, Choose, RandomChoose, // Strength determines reference. There are too many options.
    Reveal,
    Unshroud,
    Shuffle, ShuffleMaterial,
    Discard, SendToDiscard, DiscardMaterial,
    Draw, DrawFromOpponentsDeck, ReturnToHand, ReturnMaterialToHand,
    Place, PlaceOnTarget, PlaceWithNoCost,
        PlaceConspiracyToken, PlaceTreeToken, PlaceAirToken, PlaceScrapToken, PlaceSporeToken, PlaceShrubToken, PlaceSpiritToken,
        PlacePilotFishToken, PlaceHillToken, PlaceEchoToken, PlaceRatToken, PlaceDemonToken, PlaceImitationToken,
        PlaceLabSubject00Token, PlaceSoulToken, PlaceOpenMindToken, PlacePureEnergyToken, PlaceTravestyToken,
        PlaceTargetNameToken,
        // PlaceUsing adds the targetInstance that defines the cards that can be used to the card.
        PlaceUsingHand, PlaceUsingYourCardsOnField, PlaceUsingDestroyed, PlaceUsingDiscard, PlaceUsingDisplaced, PlaceUsingDeck,
        PlaceUsingDecisivePile, PlaceUsingCardsOnField, PlaceUsingOpponentsCardsOnField, PlaceUsingTarget, PlaceUsingOrWithEffect,
        PlaceUsingZonesYouControl,
    Search,
    Excavate,
    // For displace, strength is the number of cards. Displace material's strength is the number of material.
    // Displace material also stores the number of cards displaced in the card's Qvariable.
    Displace, DisplaceMaterial,
    Undisplace,
    RideAdjacent, /* the following ride effects make the choice ride the target */
        RideByEffect, RideWithoutCost, RideWithoutCostHeedingRestrictions,
    SwapWithTarget, SecretlySwapWithTarget, Swap2Choices, SecretlySwap2Choices, // Swap can also be used on cards not on the field, if not specified
    Warp,
    MoveForwards, MoveBackwards, MoveLeftOrRight, MoveForwardsOrBackwards, MoveAnyDirection, // orthogonal
    GainMaterial, LoseMaterial,

    // Card readability prioritized over adding a type variable
    AddEnergyCounters, AddBountyCounters, AddScrapCounters, AddTideCounters, AddRageCounters, AddSturdyCounters,
        AddSiGNLCounters, AddTravelCounters, AddFervorCounters, AddStorageCounters, AddUndeadCounters,
        AddVirtueCounters, AddSinCounters, AddDreamCounters, AddInjectionCounters, AddVeilCounters,
        AddOverchargeCounters, AddFortificationCounters, AddFrozenCounters, AddFlameCounters, AddInfectionCounters,
        AddEtherealCounters, AddMomentumCounters,
        AddDamageEcho, AddRestoreEcho,
        AddRageCountersToMaterial, // there's a card that does this
    RemoveCounters, RemoveEnergyCounters, RemoveBountyCounters, RemoveScrapCounters, RemoveTideCounters,
        RemoveRageCounters, RemoveSturdyCounters, RemoveSiGNLCounters, RemoveTravelCounters, RemoveFervorCounters,
        RemoveStorageCounters, RemoveUndeadCounters, RemoveVirtueCounters, RemoveSinCounters, RemoveDreamCounters,
        RemoveInjectionCounters, RemoveVeilCounters, RemoveOverchargeCounters, RemoveFortificationCounters,
        RemoveFrozenCounters, RemoveFlameCounters, RemoveInfectionCounters, RemoveEtherealCounters,
        RemoveMomentumCounters,
        RemoveEcho, RemoveDamageEcho, RemoveRestoreEcho,

    Restore, DoubleHealth,
    Damage, HalveHealthRoundedUp, HalveHealthRoundedDown,
    SendToDecisiveDeck, SendMaterialToDecisiveDeck,
    Destroy, SendToDestroyed, DestroyMaterial,
    GainControl,
    CopyName, AddNameDoomed,
    AddEffect,
    Unreveal,
    Shroud,
    AddDrawPhase, AddBuildPhase, AddCombatPhase, AddAftermathPhase,
    SkipPhase,
    RemoveDrawPhase, RemoveBuildPhase, RemoveCombatPhase, RemoveAftermathPhase,
    ChangeName, RemoveName,
    ChangeEffect, RemoveEffect, ChangeType,
    ChangeTarget,
    Negate,

    // Continuous effects will be verbose and specific. They can't be modular.
    // The following are Constant Continuous effects
    Production,
    IncreaseAttackDamage,
    IfCardYouControlWouldBeNegatedDestroyThisCard,
    IfYouWouldNegateACardAddThisCardToHand,
    IncreaseHandSize,

    RideablePayMaterial,

    // The following are Optional Continuous effects (That are chosen at effect resolution)
    IfYouExcavateCanAddSiGNLtoExcavatedCardBeforeShuffle,
    IfYouExcavateCanExcavateMore,
    IfAttackCanAddDamage,

    // The following effects are System Effect Changes
    MatchStart, MatchEnd, Surrender, Disconnect,

    ShuffleDeck, ShuffleHand,

    SetupAddOrDraw, Draw4OrRetry, ClearJustHappened,

    BeginDrawPhase, GainCollectionMaterial, DrawPhaseDraw, EndDrawPhase,
    BeginBuildPhase, CommanderOpportunity, Pass, EndBuildPhase,
    BeginCombatPhase, CommanderLaneSelection, CommanderActionListSelection, DoNextAction, EndCombatPhase,
    BeginAftermathPhase, CheckForWin, EndAftermathPhase,

    CommanderAftermathMovement, FrozenRemoval, FlameRemoval, FlameDamage, EtherealDouble, EtherealDisplace,
    AftermathDiscard,

    RemoveFromGame;
    /**
     * Returns the simultaneity number of an effect, as it is in the simultaneous resolution order.
     * As there some have several types of effect per reference, many ordinal are assigned to the same value.
     */
    public int getSimultNum() {
        final int n = this.ordinal();
        if (n <= 1) return 1;
        if (n == 2) return 2;
        if (n <= 7) return 3;
        if (n == 8) return 4;
        if (n == 9) return 5;
        if (n == 10) return 6;
        if (n <= 13) return 7;
        if (n <= 15) return 8;
        if (n <= 19) return 9;
        if (n <= 53) return 10;
        // etc

        return 0;
    }
}
