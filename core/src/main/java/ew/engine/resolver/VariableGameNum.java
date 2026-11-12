package ew.engine.resolver;

import ew.engine.board.LivingObject;
import ew.engine.board.cardInstance.CardInstance;
import ew.engine.board.effectInstance.ContinuousInstance;
import ew.engine.board.effectInstance.EffectChangeInstance;
import ew.engine.board.effectInstance.ImmutableEffectStipulationObject;
import ew.engine.board.state.GameState;
import ew.engine.board.zoneInstance.ZoneInstance;
import ew.engine.cards.CardDefinition;
import ew.engine.cards.effects.EffectChangeType;
import ew.engine.cards.effects.EffectType;
import ew.engine.resolver.log.GameEvent;
import ew.server.ControllerInstance;

import java.util.ArrayList;
import java.util.List;

public class VariableGameNum {
    final int baseValue;
    final VariableGameNum min;
    final VariableGameNum max;
    final VariableNumType type;
    /** May multiply or add to the final result, depending on the VariableGameNumType. */
    final VariableGameNum modifier;
    final boolean isSet;

    public String toString() {
        if (type != VariableNumType.Num) {
            if (max.baseValue != 99) {
                return type + " (" + min + " to " + max + ") " + " for " + baseValue + " modified: (" + modifier + ")";
            }
            return type + " for " + baseValue + " modified: (" + modifier + ")";
        }
        return "" + baseValue;
    }

    private VariableGameNum(int baseValue, VariableNumType type, VariableGameNum modifier, VariableGameNum min, VariableGameNum max, boolean isSet) {
        this.baseValue = baseValue;
        this.min = min;
        this.max = max;
        this.type = type;
        this.modifier = modifier;
        this.isSet = isSet;
    }

    public static VariableGameNum Copy(VariableGameNum copyNum) {
        return new VariableGameNum(copyNum.baseValue, copyNum.type, copyNum.modifier, copyNum.min, copyNum.max, copyNum.isSet);
    }

    public static VariableGameNum CopyDifferentType(VariableGameNum copyNum, VariableNumType newType) {
        return new VariableGameNum(copyNum.baseValue, newType, copyNum.modifier, copyNum.min, copyNum.max, copyNum.isSet);
    }

    /// Returns a new VariableGameNum with the base strength changed to the given strength.
    public static VariableGameNum CopyDifferentBase(VariableGameNum copyNum, int newBaseStrength) {
        return new VariableGameNum(newBaseStrength, copyNum.type, copyNum.modifier, copyNum.min, copyNum.max, copyNum.isSet);
    }

    /** Returns the copyNum's min if it has one, VariableGameNum.ONE otherwise. */
    public static VariableGameNum MinCopy(VariableGameNum copyNum) {
        if (copyNum.min != null) return copyNum.min;
        return VariableGameNum.ONE();
    }

    public static VariableGameNum ZERO() {
        return VariableGameNum.Num(0);
    }

    public static VariableGameNum ONE() {
        return VariableGameNum.Num(1);
    }

    /** Normal num. */
    public static VariableGameNum Num(int value) {
        return new VariableGameNum(value, VariableNumType.Num, null, null, null, true);
    }


    public static VariableGameNum Variable(int baseValue, VariableNumType type, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(baseValue, type, modifier, min, max, true);
    }

    public static VariableGameNum Variable(int baseValue, VariableNumType type, int modifier, VariableGameNum min, VariableGameNum max) {
        return VariableGameNum.Variable(baseValue, type, VariableGameNum.Num(modifier), min, max);
    }

    /** Sets the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(int baseValue, VariableNumType type, int modifier) {
        return VariableGameNum.Variable(baseValue, type, modifier, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /** Sets the base value to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type, VariableGameNum modifier) {
        return VariableGameNum.Variable(0, type, modifier, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /** Sets the base value to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type, int modifier) {
        return VariableGameNum.Variable(0, type, modifier, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /** Sets the base value to 0, the modifier to 0, the minimum to 0 and the maximum to 99. */
    public static VariableGameNum Variable(VariableNumType type) {
        return VariableGameNum.Variable(0, type, 0, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /** When X has been defined before in the same effect, use this instead of defining X again. */
    public static VariableGameNum PreviousX() {
        return new VariableGameNum(0, VariableNumType.XNum, null, null, null, false);
    }

    public static VariableGameNum PreviousXRoundedDown() {
        return new VariableGameNum(0, VariableNumType.XHalvedDown, null, null, null, false);
    }

    public static VariableGameNum PreviousXRoundedUp() {
        return new VariableGameNum(0, VariableNumType.XHalvedUp, null, null, null, false);
    }

    /** When ? has been defined before in the same effect, use this instead of defining X again. */
    public static VariableGameNum PreviousQ() {
        return new VariableGameNum(0, VariableNumType.QNum, null, null, null, false);
    }

    public static VariableGameNum PreviousQRoundedUp() {
        return new VariableGameNum(0, VariableNumType.QHalvedUp, null, null, null, false);
    }

    public static VariableGameNum PreviousQRoundedDown() {
        return new VariableGameNum(0, VariableNumType.QHalvedDown, null, null, null, false);
    }

    public static VariableGameNum DefineX(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.XNum, null, min, max, true);
    }
    /// Max cannot just be a number, it usually has another bound. Unless it doesn't. Sets min to 1.
    public static VariableGameNum DefineX(VariableGameNum max) {
        return VariableGameNum.DefineX(VariableGameNum.ONE(), max);
    }

    public static VariableGameNum DefineXEven(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.EvenXNum, null, min, max, true);
    }

    public static VariableGameNum DefineXEven(int min, int max) {
        return VariableGameNum.DefineXEven(VariableGameNum.Num(min), VariableGameNum.Num(max));
    }

    public static VariableGameNum DefineXOdd(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.OddXNum, null, min, max, true);
    }

    public static VariableGameNum DefineXOdd(int min, int max) {
        return VariableGameNum.DefineXOdd(VariableGameNum.Num(min), VariableGameNum.Num(max));
    }

    public static VariableGameNum DefineQ(int baseValue, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(baseValue, VariableNumType.QNum, modifier, min, max, true);
    }

    public static VariableGameNum DefineQ(int baseValue, VariableGameNum modifier, int min, int max) {
        return DefineQ(baseValue, modifier, VariableGameNum.Num(min), VariableGameNum.Num(max));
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
                        ControllerInstance chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, List.of(), activeContinuous, true);
    }

    public int getValue(Engine e,
                        ControllerInstance chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        LivingObject target,
                        List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, List.of(target), activeContinuous, true);
    }

    public int getValue(Engine e,
                         ControllerInstance chooser,
                         ImmutableEffectStipulationObject effectUsing,
                         List<LivingObject> target, // May be empty
                         List<ContinuousInstance> activeContinuous) {
        return getValue(e, chooser, effectUsing, target, activeContinuous, true);
    }

    /**
     * Determines the value of a number.
     * May also set the declared values of the livingObject user.
     */
    private int getValue(Engine e,
                        ControllerInstance chooser,
                        ImmutableEffectStipulationObject effectUsing,
                        List<LivingObject> target, // May be empty
                        List<ContinuousInstance> activeContinuous,
                        boolean firstValue) {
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

            // x. Also sets the user's x.
            case XNum -> {
                if (isSet) {
                    final int choice = baseValue + chooser.addNumChoice(getRange(
                        min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                        null)
                    );
                    user.setX(choice);
                    v = choice;
                }
                else v = user.getX();
            }

            case EvenXNum -> {
                final int choice = baseValue + chooser.addNumChoice(getRange(
                    min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    true)
                );
                user.setX(choice);
                v = choice;
            }

            case OddXNum -> {
                final int choice = baseValue + chooser.addNumChoice(getRange(
                    min.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    max.getValue(e, chooser, effectUsing, target, activeContinuous, false),
                    false)
                );
                user.setX(choice);
                v = choice;
            }

            case XHalvedUp -> {
                final int x = user.getX();
                v = x % 2 == 0? x / 2 : x / 2 + 1;
            }

            case XHalvedDown -> {
                v = user.getX() / 2;
            }

            // ?. Also sets the user's ?.
            case QNum -> {
                if (isSet) {
                    final int gameValue = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
                    user.setQ(gameValue);
                    v = gameValue;
                }
                else v = user.getQ();
            }

            case QHalvedUp -> {
                final int q = user.getQ();
                v = q % 2 == 0? q / 2 : q / 2 + 1;
            }

            case QHalvedDown -> {
                v = user.getQ() / 2;
            }

            // *Declaring* is an effect change type that must be used beforehand.
            case DeclaredNum -> {
                v = user.getDeclaredNum();
            }

            case DeclaredName -> {
                v = CardDefinition.nameToInteger(user.getDeclaredName());
            }

            case DeclaredAttribute -> {
                v = user.getDeclaredAttribute().toDeclared();
            }

            case DeclaredPile -> {
                v = user.getDeclaredPile().position.getBoardLocation().toDeclared();
            }

            case DeclaredDirection -> {
                v = user.getDeclaredDirection().toDeclared();
            }

            case DeclaredLane -> {
                v = user.getDeclaredLane();
            }

            // Specific case
            case BonusOnOpponentsSide -> {
                for (ZoneInstance zoneInstance : state.field.getSide(user.getController().opponentOf())) {
                    for (CardInstance card : zoneInstance.getCards()) {
                        if (user.getInstanceID() == card.getInstanceID()) bonus = modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
                    }
                }
                v = baseValue;
            }

            case PerUniqueDamagedTarget -> {
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false)
                    * Math.toIntExact(state.getJustHappened().stream()
                    .flatMap(List::stream)
                    .filter(t -> t.getChange().getTypeInstance() == EffectChangeType.Damage && t.getChange().getUser().equals(user) && t.getEventInfo().get(1) > 0) // 1 is how much actual damage impacted health
                    .map(GameEvent::getTarget)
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

            case ThisCardsLanePos -> {
                v = user.getPosition().getLane() + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            case ThisCardsEnergyCounters -> {
                v = baseValue + modifier.getValue(e, chooser, effectUsing, target, activeContinuous, false);
            }

            default -> throw new IllegalArgumentException("VariableGameNum type (" + type + ") not implemented.");
        }

        // --- Editing the number based on activeContinuous ---
        if (!firstValue) { // Doesn't edit checks for min/max/modifier
            // If the effect is dealing damage
            if (List.of(EffectChangeType.Damage, EffectChangeType.DamageAll).contains(change.getTypeInstance())) {
                // From an action
                if (effectUsing.getEffectFrom().getTypeInstance() == EffectType.Action) {
                    multMod /= e.getContinuousThatApplyOnObjects(target, activeContinuous, c ->
                        c.effect().getTypeInstance() == EffectChangeType.HalveDamageOnThis).size();
                    // For the target to resolve correctly, damage must be calculated individually per target.
                }
            }
        }
        return (int) (v * multMod + bonus);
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
