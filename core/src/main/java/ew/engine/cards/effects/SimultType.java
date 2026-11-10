package ew.engine.cards.effects;
/**
 * A list of every type for an effect.
 * 1 Pay, 2 Target, 3 Declare/Choose, 4 Reveal, 5 Unshroud, 6 Shuffle, 7 Discard,
 * 8 Draw/Return, 9 Place, 10 Search, 11 Excavate, 12 Displace, 13 Undisplace, 14 Ride,
 * 15 Swap, 16 Warp, 17 Move, 18 Gain/Lose Material, 19 Add Counters, 20 Remove Counters,
 * 21 Restore, 22 Damage, 23 Send to Decisive, 24 Destroy, 25 Change Control, 26 Add Name,
 * 27 Add Effect, 28 Unreveal, 29 Shroud, 30 Add Phase, 31 Skip Phase, 32 Remove Phase,
 * 33 Change Target, 34 Change/Remove Name, 35 Change/Remove Effect, 36 Change Attribute, 37 Negate.
 */
public enum SimultType {
    none(0),

    Pay(1),
    Target(2),
    Declare_Choose(3),
    Reveal(4),
    Unshroud(5),
    Shuffle(6),
    Discard(7),
    Draw_ReturnToHand(8),
    Place(9),
    Search(10),
    Excavate(11),
    Displace(12),
    Undisplace(13),
    Ride(14),
    Swap(15),
    Warp(16),
    Move(17),
    Gain_LoseMaterial(18),
    AddCounters(19),
    RemoveCounters(20),
    Restore(21),
    Damage(22),
    SendToDecisive(23),
    Destroy(24),
    ChangeControl(25),
    AddName(26),
    AddEffect(27),
    Unreveal(28),
    Shroud(29),
    AddPhase(30),
    SkipPhase(31),
    RemovePhase(32),
    ChangeTarget(33),
    Change_RemoveName(34),
    Change_RemoveEffect(35),
    ChangeAttribute(36),
    Negate(37),

    StateContinuous(-1),
    LivingObjectContinuous(-2),
    EffectInstanceContinuous(-3),
    ConditionPortionContinuous(-4),
    EffectChangeContinuous(-5),
    VariableGameNumContinuous(-6),
    ;
    private final int index;
    SimultType(int num) {
        index = num;
    }
    public static SimultType get(int num) {
        for (SimultType type : values()) {
            if (type.index == num) return type;
        }
        throw new IllegalArgumentException("Given SimultNumNumber (" + num + ") has no respective type.");
    }
}
