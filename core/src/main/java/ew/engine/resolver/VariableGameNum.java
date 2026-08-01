package ew.engine.resolver;

import ew.engine.board.*;
import ew.engine.cards.effects.EffectChangeType;
import ew.server.ControllerInstance;

import java.util.List;

public class VariableGameNum {
    final int baseValue;
    VariableGameNum min;
    VariableGameNum max;
    final VariableNumType type;
    /** May multiply or add to the final result, depending on the VariableGameNumType. */
    VariableGameNum modifier;
    final boolean isSet;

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

    /** Normal num. */
    public static VariableGameNum Num(int value) {
        return new VariableGameNum(value, VariableNumType.Num, null, null, null, true);
    }

    public static VariableGameNum ZERO() {
        return VariableGameNum.Num(0);
    }

    public static VariableGameNum ONE() {
        return VariableGameNum.Num(1);
    }

    /** When X has been defined before in the same effect, use this instead of defining X again. */
    public static VariableGameNum PreviousX() {
        return new VariableGameNum(0, VariableNumType.XNum, null, null, null, false);
    }

    /** When X has been defined before in the same effect, use this instead of defining X again. */
    public static VariableGameNum PreviousQ() {
        return new VariableGameNum(0, VariableNumType.QNum, null, null, null, false);
    }


    public static VariableGameNum DefineX(VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(0, VariableNumType.XNum, null, min, max, true);
    }

    public static VariableGameNum DefineX(int min, int max) {
        return VariableGameNum.DefineX(VariableGameNum.Num(min), VariableGameNum.Num(max));
    }


    public static VariableGameNum DefineQ(int baseValue, VariableNumType type, VariableGameNum modifier, VariableGameNum min, VariableGameNum max) {
        return new VariableGameNum(baseValue, type, modifier, min, max, true);
    }

    public static VariableGameNum DefineQ(int baseValue, VariableNumType type, int modifier, VariableGameNum min, VariableGameNum max) {
        return VariableGameNum.DefineQ(baseValue, type, VariableGameNum.Num(modifier), min, max);
    }

    /**
     * Abbreviation for defining the ? in "?, where ? is..." effects.
     * Sets the base value to 0, the minimum to 0 and the maximum to 99.
     */
    public static VariableGameNum DefineQ(int baseValue, VariableNumType type, int modifier) {
        return VariableGameNum.DefineQ(baseValue, type, modifier, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /**
     * Abbreviation for defining the ? in "?, where ? is..." effects.
     * Sets the base value to 0, the minimum to 0 and the maximum to 99.
     */
    public static VariableGameNum DefineQ(VariableNumType type, int modifier) {
        return VariableGameNum.DefineQ(0, type, modifier, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /**
     * Abbreviation for defining the ? in "?, where ? is..." effects.
     * Sets the base value to 0, the modifier to 0, the minimum to 0 and the maximum to 99.
     */
    public static VariableGameNum DefineQ(VariableNumType type) {
        return VariableGameNum.DefineQ(0, type, 0, VariableGameNum.ZERO(), VariableGameNum.Num(99));
    }

    /**
     * Determines the value of a number.
     * May also set the declared values of the livingObject user.
     */
    public int getValue(GameState state,
                        ControllerInstance chooser,
                        EffectStipulationObject effectUsing,
                        LivingObject target, // For conditions, the target is the card using the effect. Target may be null, in which case, the target is the gamestate.
                        List<EffectChangeInstance> activeContinuous) {
        final LivingObject user = effectUsing.getUser();

        switch (this.type) {
            // normal number. Edit with activeContinuous based on effectUsing. Every continuous that affects ANY number goes here.
            case Num -> {
                return baseValue;
            }

            // x. Also sets the user's x.
            case XNum -> {
                if (isSet) {
                    final int choice = baseValue + chooser.getNum(
                        min.getValue(state, chooser, effectUsing, target, activeContinuous),
                        max.getValue(state, chooser, effectUsing, target, activeContinuous)
                    );
                    user.setX(choice);
                    return choice;
                }
                else return user.getX();
            }

            // ?. Also sets the user's ?.
            case QNum -> {
                if (isSet) {
                    final int gameValue = baseValue + modifier.getValue(state, chooser, effectUsing, target, activeContinuous);
                    user.setQ(gameValue);
                    return gameValue;
                }
                else return user.getQ();
            }

            // *Declaring* is an effect change type that must be used beforehand.
            case DeclaredNum -> {
                return user.getDeclaredNum();
            }

            case DeclaredName -> {
                return user.getDeclaredName();
            }

            case DeclaredAttribute -> {
                return user.getDeclaredAttribute();
            }

            case DeclaredPile -> {
                return user.getDeclaredPile();
            }

            case DeclaredDirection -> {
                return user.getDeclaredDirection();
            }

            case DeclaredChoice -> {
                return user.getDeclaredChoice();
            }

            // Specific case
            case BonusOnOpponentsSide -> {
                for (ZoneInstance zoneInstance : state.getField().getSide(user.getController().opponent())) {
                    for (CardInstance card : zoneInstance.getCards()) {
                        if (user.getInstanceID() == card.getInstanceID()) return baseValue + modifier.getValue(state, chooser, effectUsing, target, activeContinuous);
                    }
                }
                return baseValue;
            }

            case PerUniqueDamagedTarget -> { // basically just for Piranha
                return baseValue + modifier.getValue(state, chooser, effectUsing, target, activeContinuous) *
                    Math.toIntExact(state.getJustHappened().stream()
                    .flatMap(List::stream)
                    .filter(t -> t.getChange().getType() != EffectChangeType.Damage || !(t.getChange().getUser().equals(user)))
                    .map(GameEvent::getTarget)
                    .distinct()
                    .count());
            }

            case Precision -> {
                return baseValue + state.getCommander(user.getUser()).getPrecision()
                    * modifier.getValue(state, chooser, effectUsing, target, activeContinuous);
            }

            case PerCardThisCardUses -> {
                // When displacing for material, a card's Q value is set to the number of cards used.
                return baseValue + modifier.getValue(state, chooser, effectUsing, target, activeContinuous) * user.getQ();
            }

            case MinCardThisCardUses -> {
                // When checking for material available, a card's Q value is set to the minimum number of cards required to equal the strength
                return baseValue + modifier.getValue(state, chooser, effectUsing, target, activeContinuous) * user.getQ();
            }

            default -> throw new IllegalArgumentException("Unexpected VariableGameNum Type for Effect: " + type);
        }
    }
}
