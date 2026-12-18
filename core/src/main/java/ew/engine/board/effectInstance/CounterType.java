package ew.engine.board.effectInstance;

import java.util.Arrays;
import java.util.List;

public enum CounterType {
    Any,
    AnyEcho,

    Energy,
    Bounty,
    Scrap,
    Tide,
    Rage,
    Sturdy,
    SiGNL,
    Travel,
    Fervor,
    Storage,
    Undead,
    Virtue,
    Sin,
    Dream,
    Injection,
    Veil,
    Overcharge,

    Fortification,
    Frozen,
    Flame,
    Infection,
    Ethereal,
    Momentum,

    RevealEcho,
    UnshroudEcho,
    NameChangeEcho,
    DiscardEcho,
    DrawEcho,
    SearchEcho,
    ExcavateEcho,
    DisplaceEcho,
    UndisplaceEcho,
    RideEcho,
    SwapEcho,
    WarpEcho,
    MoveEcho,
    AddCounterEcho,
    RestoreEcho,
    DamageEcho,
    DestroyEcho,
    ChangeControlEcho,
    AddNameEcho,
    AddEffectEcho,
    UnrevealEcho,
    ShroudEcho,
    ChangeNameEcho,
    EffectRemoveEcho,
    NegateEcho,
    EmptyEcho;

    public static boolean notCollection(CounterType type) {
        return type.ordinal() >= 2;
    }

    public static boolean isInherent(CounterType type) {
        return type.ordinal() >= 19;
    }

    public static List<CounterType> getEchoCounters() {
        return Arrays.asList(RevealEcho,
            UnshroudEcho,
            NameChangeEcho,
            DiscardEcho,
            DrawEcho,
            SearchEcho,
            ExcavateEcho,
            DisplaceEcho,
            UndisplaceEcho,
            RideEcho,
            SwapEcho,
            WarpEcho,
            MoveEcho,
            AddCounterEcho,
            RestoreEcho,
            DamageEcho,
            DestroyEcho,
            ChangeControlEcho,
            AddNameEcho,
            AddEffectEcho,
            UnrevealEcho,
            ShroudEcho,
            ChangeNameEcho,
            EffectRemoveEcho,
            NegateEcho,
            EmptyEcho);
    }

    public static boolean isEchoCounter(CounterType counter) {
        return getEchoCounters().contains(counter);
    }
}
