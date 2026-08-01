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

    public static VariableGameNum ZERO() {
        return new VariableGameNum(0);
    }

    public static VariableGameNum ONE() {
        return new VariableGameNum(1);
    }

    public VariableGameNum(VariableGameNum copyNum) {
        this.baseValue = copyNum.baseValue;
        this.min = copyNum.min;
        this.max = copyNum.max;
        this.type = copyNum.type;
        this.modifier = copyNum.modifier;
        this.isSet = copyNum.isSet;
    }

    /** Normal num. */
    public VariableGameNum(int value) {
        this.baseValue = value;
        this.type = VariableNumType.Num;
        this.isSet = true;
    }

    /**
     * Num dependent on x or ? defined before.
     * @param type ChosenNum or SetNum
     */
    public VariableGameNum(VariableNumType type) {
        baseValue = 0; // not used in resolution
        this.type = type;
        this.isSet = false;
    }

    /** "[do] x..." effects, whose value is chosen by the user at use */
    public VariableGameNum(VariableGameNum min, VariableGameNum max) {
        baseValue = 0;
        this.min = min;
        this.max = max;
        this.type = VariableNumType.ChosenNum;
        this.isSet = true;
    }

    /** Defines the ? in "?, where ? is..." effects */
    public VariableGameNum(int baseValue,
                           VariableNumType type,
                           int modifier,
                           VariableGameNum min,
                           VariableGameNum max) {
        this.baseValue = baseValue;
        this.type = type;
        this.modifier = new VariableGameNum(modifier);
        this.min = min;
        this.max = max;
        this.isSet = true;
    }

    /**
     * Abbreviation for defining the ? in "?, where ? is..." effects.
     * Sets the minimum to 0 and the maximum to 99.
     */
    public VariableGameNum(int baseValue,
                           VariableNumType type,
                           int modifier) {
        this.baseValue = baseValue;
        this.type = type;
        this.modifier = new VariableGameNum(modifier);
        this.min = new VariableGameNum(0);
        this.max = new VariableGameNum(99);
        this.isSet = true;
    }

    /**
     * Abbreviation for defining the ? in "?, where ? is..." effects.
     * Sets the base value to 0, the minimum to 0 and the maximum to 99.
     */
    public VariableGameNum(VariableNumType type,
                           int modifier) {
        this.baseValue = 0;
        this.type = type;
        this.modifier = new VariableGameNum(modifier);
        this.min = new VariableGameNum(0);
        this.max = new VariableGameNum(99);
        this.isSet = true;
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
            case ChosenNum -> {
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
            case SetNum -> {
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
