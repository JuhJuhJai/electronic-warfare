package ew.engine.resolver;

import ew.engine.board.LivingObject;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.ImmutableEffectStipulationObject;
import ew.engine.board.state.GameState;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.resolver.info.EventInfo;
import ew.server.controller.Chooseable;
import ew.server.controller.Controller;
import ew.server.controller.RandomControllerInstance;

import java.util.ArrayList;
import java.util.List;

public class VariableGameNum {
    final int baseValue;
    final VariableGameNum min;
    final VariableGameNum max;
    final VariableNumType type;
    /** May multiply or add to the final result, depending on the VariableGameNumType. */
    final VariableGameNum modifier;

    public String toString() {
        if (type != VariableNumType.Num) {
            if (max.baseValue != 99) {
                return type + " (" + min + " to " + max + ") " + " for " + baseValue + " modified: (" + modifier + ")";
            }
            return type + " for " + baseValue + " modified: (" + modifier + ")";
        }
        return "" + baseValue;
    }

    private VariableGameNum(int baseValue, VariableNumType type, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        this.baseValue = baseValue;
        this.min = min;
        this.max = max;
        this.type = type;
        this.modifier = modifier;
    }

    public VariableGameNum returnPlus(int bonusBase) {
        return new VariableGameNum(this.baseValue + bonusBase, this.type, this.modifier, this.min, this.max); }

    public static VariableGameNum Copy(VariableGameNum copyNum) {
        return new VariableGameNum(copyNum.baseValue, copyNum.type, copyNum.modifier, copyNum.min, copyNum.max);
    }

    public static VariableGameNum CopyDifferentType(VariableGameNum copyNum, VariableNumType newType) {
        return new VariableGameNum(copyNum.baseValue, newType, copyNum.modifier, copyNum.min, copyNum.max);
    }

    /// Returns a new VariableGameNum with the base strength changed to the given strength.
    public static VariableGameNum CopyDifferentBase(VariableGameNum copyNum, int newBaseStrength) {
        return new VariableGameNum(newBaseStrength, copyNum.type, copyNum.modifier, copyNum.min, copyNum.max);
    }

    /** Returns the copyNum's min if it has one, ONE otherwise. */
    public static VariableGameNum MinCopy(VariableGameNum copyNum) {
        if (copyNum.min != null) return copyNum.min;
        return ONE();
    }

    public static VariableGameNum ZERO() {
        return Num(0);
    }

    public static VariableGameNum ONE() {
        return Num(1);
    }

    public static VariableGameNum MAX() { return Num(99); }

    public static VariableGameNum MIN() { return Num(-99); }

    /** Normal num. */
    public static VariableGameNum Num(int value) {
        return new VariableGameNum(value, VariableNumType.Num, null, null, null);
    }

    public static VariableGameNum Random(int minChoice, int maxChoice) {
        return new VariableGameNum(minChoice, VariableNumType.RandomNum, VariableGameNum.Num(maxChoice), Num(0), Num(99));
    }

    public static VariableGameNum Variable(int baseValue, VariableNumType type, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(baseValue, type, modifier, min, max);
    }

    public static VariableGameNum Variable(int baseValue, VariableNumType type, int modifier, VariableGameNum min, VariableGameNum max) {
        return Variable(baseValue, type, Num(modifier), min, max);
    }

    /** Sets the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(int baseValue, VariableNumType type, int modifier) {
        return Variable(baseValue, type, modifier, MIN(), MAX());
    }

    /** Sets the modifier to 1, the minimum to 0, and the maximum to 99. */
    public static VariableGameNum Variable(int baseValue, VariableNumType type) {
        return Variable(baseValue, type, ONE(), MIN(), MAX());
    }

    /** Sets the base value to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type, VariableGameNum modifier) {
        return Variable(0, type, modifier, MIN(), MAX());
    }

    /** Sets the base value to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type, int modifier) {
        return Variable(0, type, modifier, MIN(), MAX());
    }

    /** Sets the base value to 0, the modifier to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type) {
        return Variable(0, type, 0, MIN(), MAX()); }

    /** When X has been defined before in the same change, use this instead of defining X again. */
    public static VariableGameNum PreviousX() {
        return new VariableGameNum(0, VariableNumType.PreviousX, null, null, null);
    }

    public static VariableGameNum PreviousXHalvedRoundedDown() {
        return new VariableGameNum(0, VariableNumType.HalvedRoundedDown, PreviousX(), null, null);
    }

    public static VariableGameNum PreviousXRoundedUp() {
        return new VariableGameNum(0, VariableNumType.HalvedRoundedUp, PreviousX(), null, null);
    }

    /** When ? has been defined before in the same change, use this instead of defining X again. */
    public static VariableGameNum PreviousQ() {
        return new VariableGameNum(0, VariableNumType.PreviousQ, null, null, null);
    }

    public static VariableGameNum PreviousQRoundedUp() {
        return new VariableGameNum(0, VariableNumType.HalvedRoundedUp, PreviousQ(), null, null);
    }

    public static VariableGameNum PreviousQRoundedDown() {
        return new VariableGameNum(0, VariableNumType.HalvedRoundedDown, PreviousQ(), null, null);
    }

    public static VariableGameNum DefineX(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.SetAndReturnX, null, min, max);
    }
    /// Max cannot just be a number, it usually has another bound. Unless it doesn't. Sets min to 1.
    public static VariableGameNum DefineX(VariableGameNum max) {
        return DefineX(ONE(), max);
    }

    public static VariableGameNum DefineXEven(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.SetAndReturnEvenX, null, min, max);
    }

    public static VariableGameNum DefineXEven(int min, int max) {
        return DefineXEven(Num(min), Num(max));
    }

    public static VariableGameNum DefineXOdd(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.SetAndReturnOddX, null, min, max);
    }

    public static VariableGameNum DefineXOdd(int min, int max) {
        return DefineXOdd(Num(min), Num(max));
    }

    public static VariableGameNum DefineQ(int baseValue, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(baseValue, VariableNumType.SetAndReturnQ, modifier, min, max);
    }

    public static VariableGameNum DefineQ(int baseValue, VariableGameNum modifier, int min, int max) {
        return DefineQ(baseValue, modifier, Num(min), Num(max));
    }

    /** Abbreviation for defining Q that sets the minimum to 0 and the maximum to 99 */
    public static VariableGameNum DefineQ(int baseValue, VariableGameNum modifier) {
        return DefineQ(baseValue, modifier, 0, 99);
    }

    /** Abbreviation for defining Q that sets the base value to 0, the minimum to 0, and the maximum to 99 */
    public static VariableGameNum DefineQ(VariableGameNum modifier) {
        return DefineQ(0, modifier, 0, 99);
    }

    public VariableNumType getType() { return type; }

    public VariableGameNum getModifier() { return modifier; }

    public int getBaseValue() { return baseValue; }

    public int getValue(Engine e,
                        Controller chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, List.of(), activeContinuous, true);
    }

    public int getValue(Engine e,
                        Controller chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        LivingObject target,
                        List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, List.of(target), activeContinuous, true);
    }

    public int getValue(Engine e,
                        Controller chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        List<LivingObject> target, // May be empty
                        List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, target, activeContinuous, true);
    }

    /// Returns the chooser's single choice from the {@code List<Integer>}
    private static int getNum(Controller chooser, List<Integer> choices) {
        return chooser.setChoice(Chooseable.Num.class, List.of(choices.stream().map(Chooseable.Num::new).toList())).getFirst().num();
    }

    /// Returns the sum of the chooser's given choices
    private static List<Integer> getNumFrom(Controller chooser, List<List<Integer>> choices) {
        return chooser.setChoice(Chooseable.Num.class, choices.stream().map(l -> l.stream().map(Chooseable.Num::new).toList()).toList())
            .stream().map(Chooseable.Num::num).toList();
    }

    private static int getSumFrom(Controller chooser, List<List<Integer>> choices) {
        return getNumFrom(chooser, choices).stream().mapToInt(i -> i).sum();
    }

    /**
     * Determines the value of a number.
     * May also set the declared values of the livingObject user.
     * @param chooser should be null for effects which shouldn't be chosen.
     * @param f Means first when true. Should always be false when called recursively.
     */
    private int getValue(Engine e,
                         Controller chooser,
                         ImmutableEffectStipulationObject effectUsing,
                         List<LivingObject> target, // May be empty
                         List<ContinuousInstance> activeContinuous,
                         boolean f) {
        GameState state = e.state;
        final LivingObject user = effectUsing.getUser();
        final EffectChangeInstance change = effectUsing.getEffectChangeFrom(); // May be null, meaning it's a condition.

        final int v;
        double multMod = 1;
        int bonus = 0;
        switch (this.type) {
            // normal number.
            case Num -> {
                v = baseValue;
            }

            case RandomNum ->
                v = baseValue + getNum(new RandomControllerInstance(chooser.getRoom(), chooser.getCommander(), e.random), getRange(
                        min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        null)); // Since it's a list of size 1, getFirst() is fine.

            case ChosenNum ->
                v = baseValue + getNum(chooser, getRange(
                    min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    null));

            case HalvedRoundedDown ->
                v = modifier.getValue(e, chooser, effectUsing, target, activeContinuous, true) / 2;

            case HalvedRoundedUp -> {
                int i = modifier.getValue(e, chooser, effectUsing, target, activeContinuous, true);
                if (i % 2 == 1) i++;
                v = i;
            }

            case SetAndReturnX -> {
                if (chooser != null) {
                    final int choice = baseValue + getNum(chooser, getRange(
                        min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        null)
                    );
                    user.setX(choice);
                    v = choice;
                }
                else v = baseValue;
            }
            case SetAndReturnEvenX -> {
                if (chooser != null) {
                    final int choice = baseValue + getNum(chooser, getRange(
                        min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        true)
                    );
                    user.setX(choice);
                    v = choice;
                }
                else v = baseValue;
            }

            case SetAndReturnOddX -> {
                if (chooser != null) {
                    final int choice = baseValue + getNum(chooser, getRange(
                        min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        false)
                    );
                    user.setX(choice);
                    v = choice;
                }
                else v = baseValue;
            }

            case PreviousX -> v = user.getX();

            // ?. Also sets the user's ?.
            case SetAndReturnQ -> {
               v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
               user.setQ(v);
            }

            case PreviousQ -> v = user.getQ();

            case FirstDeclaredNum -> {
                v = user.getDeclaredNums().getFirst();
            }
            case SecondDeclaredNum -> {
                v = user.getDeclaredNums().get(1);
            }

            // Specific case
            case BonusForThisOnOpponentsSide -> {
                for (ZoneInstance zoneInstance : state.field.getSide(user.getController().opponentOf())) {
                    for (CardInstance card : zoneInstance.getCards()) {
                        if (user.getInstanceID() == card.getInstanceID()) bonus = modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
                    }
                }
                v = baseValue;
            }

            case PerUniqueDamagedTarget -> {
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false)
                    * Math.toIntExact(state.justHappened.stream()
                    .flatMap(List::stream)
                    .filter(t -> t.getChange().getTypeInstance() == EffectChangeType.Damage
                        && t.getChange().getUser().equals(user) && t.info().as(EventInfo.Strength.class)
                        .map(EventInfo.Strength::strength).orElse(0) > 0) // 1 is how much actual damage impacted health
                    .map(g -> g.info().allAs(LivingObject.class))
                    .flatMap(List::stream)
                    .map(LivingObject::getInstanceID)
                    .distinct()
                    .count());
            }

            case UsersPrecision -> {
                v = baseValue + state.getCommander(user.getUser()).getPrecision()
                    * modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case PerCardThisCardUses -> {
                // When displacing for material, a card's Q value is set to the number of cards used.
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false) * user.getQ();
            }

            case MinCardThisCardUses -> {
                // When checking for material available, a card's Q value is set to the minimum number of cards required.
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false) * user.getQ();
            }

            case ThisTargetsOriginalHealth -> {
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false) + target.stream().mapToInt(LivingObject::getHealthInstance).sum();
            }

            case UsersHealth -> {
                v = baseValue + user.getHealthInstance() * modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case UsersCommanderHealth -> {
                v = baseValue + e.state.getCommander(user.getUser()).getHealthInstance() * modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case OpponentCommanderHealth -> {
                v = baseValue + e.state.getCommander(user.getUser().opponentOf()).getHealthInstance() * modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case ThisCardsLanePos -> {
                v = user.getInstancePosition().getLane() + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case ThisCardsEnergyCounters -> {
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            default -> throw new IllegalArgumentException("VariableGameNum type (" + type + ") not implemented.");
        }

        // --- Editing the number based on activeContinuous ---
        if (!f) { // Doesn't edit checks for min/max/modifier
            // If the change is dealing damage
            if (List.of(EffectChangeType.Damage, EffectChangeType.DamageAll).contains(change.getTypeInstance())) {
                // From an action
                if (effectUsing.getEffectFrom().getTypeInstance() == EffectType.Action) {
                    multMod /= e.getContinuousThatApplyOnObjects(target, activeContinuous, c ->
                        c.effect().getTypeInstance() == EffectChangeType.HalveDamageOnThis).size();
                    // For the target to resolve correctly, damage must be calculated individually per target.
                }
            }
        }
        // This always rounds down. Rounding up must be done by incrementing above.
        int value = (int) (v * multMod + bonus);
        if (min != null) value = Math.max(value, min.getValue(e, chooser, effectUsing, target, activeContinuous, false));
        if (max != null) value = Math.min(value, max.getValue(e, chooser, effectUsing, target, activeContinuous, false));
        return value;
    }

    /**
     * Returns a list of Integer between the range, inclusive, if evens is null.
     * If evens is true, the retuned list only contains even numbers, otherwise it contains only odd numbers.
     */
    private static List<Integer> getRange(int min, int max, Boolean evens) {
        List<Integer> nums = new ArrayList<>();
        if (evens == null) {
            for (int i = min; i <= max; i++) {
                nums.add(i);
            }
        } else if (evens) {
            if (min % 2 == 0) {
                for (int i = min; i <= max; i += 2) {
                    nums.add(i);
                }
            }
            else for (int i = min + 1; i <= max; i += 2) {
                nums.add(i);
            }
        }
        else {
            if (min % 2 == 1) {
                for (int i = min; i <= max; i += 2) {
                    nums.add(i);
                }
            }
            else for (int i = min + 1; i <= max; i += 2) {
                nums.add(i);
            }
        }
        return nums;
    }
}
