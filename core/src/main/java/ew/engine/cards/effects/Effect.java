package ew.engine.cards.effects;

import ew.engine.cards.CardDefinition;
import ew.engine.cards.CardType;
import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class Effect implements hasOriginal, isOriginal {
    final List<Condition> conditions;
    final List<EffectChange> cost;
    final List<EffectChange> effect;
    public final EffectType type;
    final String effectText;
    final boolean usableWhileShrouded;
    final boolean optional;
    /// Strategic
    final boolean usableBetweenEffects;
    /// Refers to the effects in the order they were created.
    /// The exact same change, copied, has a different originalID.
    final int originalID;

    public List<Condition> getConditions() { return conditions; }
    public List<EffectChange> getCostChanges() { return cost; }
    public List<EffectChange> getEffectChanges() { return effect; }
    public EffectType getType() { return type; }
    public int getOriginalID() { return originalID; }
    public String getEffectText() { return effectText; }
    public boolean isUsableWhileShrouded() { return usableWhileShrouded; }
    public boolean isUsableBetweenEffects() { return usableBetweenEffects; }
    public boolean isOptional() { return optional; }

    protected Effect(String effectText,
                   boolean optional,
                   boolean usableWhileShrouded,
                   boolean usableBetweenEffects,
                   EffectType type,
                   List<Condition> conditions,
                   List<EffectChange> cost,
                   List<EffectChange> effect) {
        this.originalID = CardDefinition.getNextOriginalEffectID();
        this.effectText = effectText;
        this.optional = optional;
        this.usableWhileShrouded = usableWhileShrouded;
        this.usableBetweenEffects = usableBetweenEffects;
        this.type = type;
        this.conditions = conditions;
        this.cost = cost;
        this.effect = effect;
    }

    public static Effect EMPTY(EffectType type) { return
        new Effect("", false, false, false, type, List.of(), List.of(), List.of()); }

    public static Effect PASS() {
        return new Effect("Pass.", true, false, false,
            EffectType.Activatable, List.of(), List.of(),
            List.of(EffectChange.duration(EffectChangeType.pass, TargetType.UsingCommander, 1, EffectDuration.PHASE_END())));
    }

    public static Effect EMPTY_ACTION() {
        return new Effect("Empty Action.", true, false, false,
            EffectType.Action, List.of(), List.of(), List.of());
    }

    public static Effect OPPORTUNITY(String effectText, boolean optional, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, optional, false, true, EffectType.Opportunity, conditions, cost, effect);
    }

    public static Effect OPPORTUNITY(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return OPPORTUNITY(effectText, true, conditions, cost, effect);
    }

    public static Effect OPPORTUNITY(String effectText, List<Condition> conditions, List<EffectChange> effect) {
        return OPPORTUNITY(effectText, true, conditions, List.of(), effect);
    }

    public static Effect OPPORTUNITY(String effectText, List<EffectChange> effect) {
        return OPPORTUNITY(effectText, true, List.of(), List.of(), effect);
    }

    public static Effect OPPORTUNITY(String effectText, EffectChange effect) {
        return OPPORTUNITY(effectText, true, List.of(), List.of(), List.of(effect));
    }

    // There's a world where there's placeCost with multiple effects, where it's optional,
    // and where usableWhileShrouded is true (meaning it actually does occur on a shrouded placement)
    /** The selfPlacementEffect must be added manually. */
    public static Effect PLACE_COST(String effectText, boolean optional, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        if (effect.stream().noneMatch(e -> e.getType() == EffectChangeType.selfPlacementEffect))
            throw new IllegalArgumentException("Place cost (" + effectText + ") doesn't have the selfPlacementEffect as an change.");
        return new Effect(effectText, optional, usableWhileShrouded, true, EffectType.PlaceCost, conditions, cost, effect);
    }

    /** The selfPlacementEffect must be added manually. */
    public static Effect PLACE_COST(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost) {
        return PLACE_COST(effectText, false, usableWhileShrouded, conditions, cost, List.of());
    }

    /** The selfPlacementEffect must be added manually. */
    public static Effect PLACE_COST(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return PLACE_COST(effectText, false, false, conditions, cost, effect);
    }

    /** The selfPlacementEffect must be the effect. */
    public static Effect PLACE_COST(String effectText, List<Condition> conditions, List<EffectChange> cost, EffectChange effect) {
        return PLACE_COST(effectText, false, false, conditions, cost, List.of(effect));
    }

    /** The selfPlacementEffect must be added manually. */
    public static Effect PLACE_COST(String effectText, List<EffectChange> cost, List<EffectChange> effect) {
        return PLACE_COST(effectText, List.of(), cost, effect);
    }

    /** The selfPlacementEffect must be the effect. */
    public static Effect PLACE_COST(String effectText, List<EffectChange> cost, EffectChange effect) {
        return PLACE_COST(effectText, List.of(), cost, List.of(effect));
    }

    /** Automatically adds the selfPlacementEffect, based on the given CardType. */
    public static Effect PLACE_COST(CardType type, String effectText, List<Condition> conditions, List<EffectChange> cost) {
        return PLACE_COST(effectText, conditions, cost, List.of(
            switch(type) {
                case ATTACK -> EffectChange.of(EffectChangeType.selfPlacementEffect, TargetType.OnlyAttackZonesOnYourSide, 1);
                case PRODUCTION -> EffectChange.of(EffectChangeType.selfPlacementEffect, TargetType.OnlyProductionZonesOnYourSide, 1);
                default -> throw new IllegalArgumentException(type + " is not valid CardType for PLACE_COST.");
            }
        ));
    }

    /** Automatically adds the selfPlacementEffect, based on the given CardType. */
    public static Effect PLACE_COST(CardType type, String effectText, List<EffectChange> cost) {
        return PLACE_COST(type, effectText, List.of(), cost);
    }

    /** Abbreviation for PLACE_COST that must manually define the placement restriction.
     * @param placementRestriction Must be a zone target. */
    public static Effect BASIC_MATERIAL(String effectText, int placeMaterialCost, TargetType... placementRestriction) {
        return PLACE_COST(effectText, List.of(EffectChange.PayMaterial(placeMaterialCost)),
            List.of(EffectChange.PlacementZones(placementRestriction)));
    }

    /** Abbreviation for PLACE_COST that generates change text. */
    public static Effect BASIC_MATERIAL(CardType type, int placeMaterialCost) {
        if (!(type == CardType.ATTACK || type == CardType.PRODUCTION))
            throw new IllegalArgumentException("Invalid card type (" + type + ") for Basic Material Cost.");
        return PLACE_COST(type, placeMaterialCost + " Material",
            List.of(
                EffectChange.of(EffectChangeType.PayMaterial, TargetType.UsingCommander, placeMaterialCost)
            )
        );
    }

    /** A token has no cost, usually. The cost, still, if any, is paid in the change that makes the token. */
    public static Effect TOKEN_COST(CardType type) {
        return PLACE_COST("", List.of(), List.of(
            switch(type) {
                case ATTACK -> EffectChange.of(EffectChangeType.selfPlacementEffect, List.of(TargetType.OnlyAttackZonesOnYourSide), 1);
                case PRODUCTION -> EffectChange.of(EffectChangeType.selfPlacementEffect, List.of(TargetType.OnlyProductionZonesOnYourSide), 1);
                default -> throw new IllegalArgumentException(type + " is not valid CardType for PLACE_COST.");
            }
        ));
    }

    /**
     * Abbreviation for PLACE_COST designed for cards that must be placed by a change which uses cards
     * and follow the multiple of 3 rule for placement cost. (Displace cards until end of next
     * aftermath whose material cost totals [x] material, then pay [x / 3] material per card used).
     */
    public static Effect RITUAL_COST(CardType type, int materialCostTotal) {
        if (!(type == CardType.ATTACK || type == CardType.PRODUCTION)) throw new IllegalArgumentException("Invalid card type (" + type + ") for Ritual Place Cost.");
        final int paymentPerCard = (materialCostTotal + 1) / 3; // +1 for proper rounding on rituals without an exact multiple of 3 for total cost
        return PLACE_COST(type, "By an change that uses cards, displace cards until the end of the next Aftermath Phase " +
            "whose material cost totals " + materialCostTotal + " material, then pay " + paymentPerCard + " for each card used.",
            new ArrayList<EffectChange>(List.of(
                EffectChange.duration(EffectChangeType.DisplaceMaterial, List.of(TargetType.CurrentlyUsable, TargetType.CardsNotDisplaced),
                    materialCostTotal, EffectDuration.of(Condition.of(ConditionType.AftermathPhaseEnds, TargetType.Gamestate, 1), 2)),
                EffectChange.of(EffectChangeType.PayMaterial, TargetType.UsingCommander,
                    VariableGameNum.Variable(VariableNumType.PerCardThisCardUses, paymentPerCard))
            ))
        );
    }

    // Unshroud's other condition to only be used when the card is unshrouded isn't controlled by the card, it always happens when the card unshrouds. Handled by the resolver.
    public static Effect UNSHROUD(String effectText, boolean optional, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, optional, false, false, EffectType.Unshroud, conditions, cost, effect);
    }

    public static Effect UNSHROUD(String effectText, boolean optional, List<EffectChange> cost, List<EffectChange> effect) {
        return UNSHROUD(effectText, optional, List.of(Condition.inPosition(TargetType.CardsOnTheField)), cost, effect);
    }

    public static Effect UNSHROUD(String effectText, List<EffectChange> cost, List<EffectChange> effect) {
        return UNSHROUD(effectText, false, cost, effect);
    }

    public static Effect UNSHROUD(String effectText, List<EffectChange> effect) {
        return UNSHROUD(effectText, List.of(), effect);
    }

    public static Effect UNSHROUD(String effectText, List<EffectChange> cost, EffectChange effect) {
        return UNSHROUD(effectText, cost, List.of(effect));
    }

    public static Effect UNSHROUD(String effectText, EffectChange effect) {
        return UNSHROUD(effectText, List.of(), List.of(effect));
    }


    // Placed ALWAYS must remain on the field before it resolves.
    public static Effect PLACED(String effectText, boolean optional, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, optional, false, false, EffectType.Placed, Stream.of(List.of(Condition.inPosition(TargetType.CardsOnTheField)), conditions).flatMap(List::stream).toList(), cost, effect);
    }

    public static Effect PLACED(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return PLACED(effectText, false, conditions, cost, effect);
    }

    public static Effect PLACED(String effectText, List<EffectChange> cost, List<EffectChange> effect) {
        return PLACED(effectText, List.of(), cost, effect);
    }

    public static Effect PLACED(String effectText, List<EffectChange> effect) {
        return PLACED(effectText, List.of(), List.of(), effect);
    }


    /// A Strategic trigger may have its condition met between changes and resolve then. Normal triggers may not.
    /// Also adds optional.
    public static Effect STRATEGIC_TRIGGER(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, true, usableWhileShrouded, true, EffectType.Trigger, conditions, cost, effect);
    }

    public static Effect STRATEGIC_TRIGGER(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return STRATEGIC_TRIGGER(effectText, false, conditions, cost, effect);
    }

    /// A Strategic trigger may have its condition met between changes and resolve then. Normal triggers may not.
    /// Also adds optional.
    public static Effect OPTIONAL_TRIGGER(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, true, usableWhileShrouded, false, EffectType.Trigger, conditions, cost, effect);
    }

    public static Effect OPTIONAL_TRIGGER(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return OPTIONAL_TRIGGER(effectText, false, conditions, cost, effect);
    }

    public static Effect TRIGGER(String effectText, boolean optional, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, optional, usableWhileShrouded, false, EffectType.Trigger, conditions, cost, effect);
    }

    public static Effect TRIGGER(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return TRIGGER(effectText, false, usableWhileShrouded, conditions, cost, effect);
    }

    public static Effect TRIGGER(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return TRIGGER(effectText, false, conditions, cost, effect);
    }

    public static Effect FIELD_TRIGGER(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return TRIGGER(effectText, usableWhileShrouded, Stream.concat(Stream.of(Condition.inPosition(TargetType.CardsOnTheField)), conditions.stream()).toList(), cost, effect);
    }

    public static Effect FIELD_TRIGGER(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return FIELD_TRIGGER(effectText, false, conditions, cost, effect);
    }

    public static Effect FIELD_TRIGGER(String effectText, List<Condition> conditions, List<EffectChange> effect) {
        return FIELD_TRIGGER(effectText, false, conditions, List.of(), effect);
    }


    public static Effect ACTIVATABLE(String effectText, boolean mandatory, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, !mandatory, usableWhileShrouded, false, EffectType.Activatable, conditions, cost, effect);
    }

    public static Effect ACTIVATABLE(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return ACTIVATABLE(effectText, false, usableWhileShrouded, conditions, cost, effect);
    }

    public static Effect ACTIVATABLE(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return ACTIVATABLE(effectText, false, conditions, cost, effect);
    }

    public static Effect ACTIVATABLE(String effectText, List<Condition> conditions, List<EffectChange> effect) {
        return ACTIVATABLE(effectText, conditions, List.of(), effect);
    }

    public static Effect FIELD_ACTIVATABLE(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return ACTIVATABLE(effectText, usableWhileShrouded, Stream.concat(Stream.of(Condition.inPosition(TargetType.CardsOnTheField)), conditions.stream()).toList(), cost, effect);
    }

    public static Effect FIELD_ACTIVATABLE(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return FIELD_ACTIVATABLE(effectText, false, conditions, cost, effect);
    }

    public static Effect FIELD_ACTIVATABLE(String effectText, List<EffectChange> cost, List<EffectChange> effect) {
        return FIELD_ACTIVATABLE(effectText, List.of(), cost, effect);
    }

    /// @param mandatory true if the effect is mandatory. Normally, Actions are marked as optional.
    public static Effect ACTION(String effectText, boolean mandatory, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, !mandatory, usableWhileShrouded, false, EffectType.Action, conditions, cost, effect);
    }

    public static Effect ACTION(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return ACTION(effectText, false, usableWhileShrouded, conditions, cost, effect);
    }

    public static Effect ACTION(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return Effect.ACTION(effectText, false, conditions, cost, effect);
    }

    // Actions don't always need conditions as the resolver already checks for the base condition
    // of it being the combat phase and their lane being selected, while the card is on the field.
    public static Effect ACTION(String effectText, List<EffectChange> cost, List<EffectChange> effect) {
        return Effect.ACTION(effectText, List.of(), cost, effect);
    }

    /** Action abbreviation that assumes no stipulations on the pattern and generates change text.
     * @param pattern must be a 7 x 7 array. The center of it is the card targeting. */
    public static Effect ACTION(String actionName, int actionDamage, Boolean[][] pattern) {
        return Effect.ACTION(actionName + " - " + actionDamage + " Damage.",
            List.of(),
            List.of(Target.pattern(pattern)),
            List.of(EffectChange.of(EffectChangeType.Damage, TargetType.Target, actionDamage)));
    }

    public static Effect OPTIONAL_CONTINUOUS(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        if (effect.stream().anyMatch(e -> e.duration.tickNum.getBaseValue() == 0))
            throw new IllegalArgumentException("Optional Continuous change (" + effect + ") doesn't have a duration.");
        return new Effect(effectText, true, usableWhileShrouded, true, EffectType.Continuous, conditions, cost, effect);
    }

    /** You probably shouldn't being using this to define a continuous, unless that continuous has multiple effects, and the vast majority don't. */
    public static Effect OPTIONAL_CONTINUOUS(String effectText, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return Effect.OPTIONAL_CONTINUOUS(effectText, false, conditions, cost, effect);
    }

    public static Effect OPTIONAL_CONTINUOUS(String effectText, List<Condition> conditions, List<EffectChange> cost, EffectChange effect) {
        return Effect.OPTIONAL_CONTINUOUS(effectText, false, conditions, cost, List.of(effect));
    }

    public static Effect FIELD_OPTIONAL_CONTINUOUS(String effectText, boolean usableWhileShrouded, int usesPerTurn, EffectChange effect) {
        return Effect.OPTIONAL_CONTINUOUS(effectText, usableWhileShrouded, List.of(
            Condition.inPosition(TargetType.CardsOnTheField),
            Condition.UsesPerTurn(usesPerTurn)), List.of(), List.of(effect));
    }

    public static Effect FIELD_OPTIONAL_CONTINUOUS(String effectText, int usesPerTurn, EffectChange effect) {
        return Effect.FIELD_OPTIONAL_CONTINUOUS(effectText, false, usesPerTurn, effect);
    }


    public static Effect CONSTANT_CONTINUOUS(String effectText, boolean usableWhileShrouded, List<Condition> conditions, List<EffectChange> cost, List<EffectChange> effect) {
        return new Effect(effectText, false, usableWhileShrouded, true, EffectType.Continuous, conditions, cost, effect);
    }

    /** You probably shouldn't being using this to define a continuous, unless that continuous has multiple effects, and the vast majority don't. */
    public static Effect CONSTANT_CONTINUOUS(String effectText, List<Condition> conditions, List<EffectChange> effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText, false, conditions, List.of(), effect);
    }

    public static Effect CONSTANT_CONTINUOUS(String effectText, List<Condition> conditions, EffectChange effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText, conditions, List.of(effect));
    }

    /** You probably shouldn't be using this to define a continuous, unless that continuous has multiple effects, and the vast majority don't. */
    public static Effect CONSTANT_CONTINUOUS(String effectText, Condition condition, List<EffectChange> effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText, List.of(condition), effect);
    }

    public static Effect CONSTANT_CONTINUOUS(String effectText, Condition condition, EffectChange effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText, List.of(condition), List.of(effect));
    }

    public static Effect FIELD_CONSTANT_CONTINUOUS(String effectText, EffectChange effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText, Condition.inPosition(TargetType.FieldZones), List.of(effect));
    }

    public static Effect FIELD_CONSTANT_CONTINUOUS(String effectText, List<Condition> conditions, EffectChange effect) {
        return Effect.CONSTANT_CONTINUOUS(effectText,
            Stream.of(List.of(Condition.inPosition(TargetType.FieldZones)), conditions)
                .flatMap(List::stream).toList(), List.of(effect));
    }

    public static Effect RIDEABLE(String effectText, List<Condition> conditions, List<TargetType> validRideable, List<EffectChange> cost) {
        if (!effectText.toLowerCase().contains("rideable"))
            throw new IllegalArgumentException("Rideable change (" + effectText + ") doesn't contain \"rideable\"");
        return Effect.CONSTANT_CONTINUOUS(effectText, false,
            // A rideable card that is riding cannot be ridden
            Stream.concat(Stream.of(Condition.Exists(TargetType.Self, TargetType.NotRidingCards)), conditions.stream()).toList(),
            cost,
            // The actual rideable change
            List.of(EffectChange.of(EffectChangeType.Rideable,
                // The targetType of the rideable effect determines which types of cards can ride.
                validRideable.isEmpty() ? List.of(TargetType.Cards) : validRideable,
                VariableGameNum.ONE()))); // strength doesn't matter
    }

    /** No restriction on what types of cards can ride this card. */
    public static Effect RIDEABLE(String effectText, List<Condition> conditions, List<EffectChange> cost) {
        return RIDEABLE(effectText, conditions, List.of(), cost);
    }

    public static Effect FIELD_RIDEABLE(String effectText, List<TargetType> validRideable, List<EffectChange> cost) {
        return Effect.RIDEABLE(effectText, List.of(Condition.inPosition(TargetType.CardsOnTheField)), validRideable, cost);
    }

    /** No restriction on what types of cards can ride this card. */
    public static Effect FIELD_RIDEABLE(String effectText, List<EffectChange> cost) {
        return Effect.FIELD_RIDEABLE(effectText, List.of(), cost);
    }

    /** Basic rideable cost of just material. Generates change text. Every type of card can ride this card. */
    public static Effect FIELD_RIDEABLE(int rideableMaterialCost) {
        return Effect.FIELD_RIDEABLE(rideableMaterialCost > 0 ? "Rideable: pay " + rideableMaterialCost + " material." : "Rideable.",
            List.of(EffectChange.of(EffectChangeType.PayMaterial, TargetType.UsingCommander, rideableMaterialCost)));
    }

    /** Field Constant Continuous production abbreviation. */
    public static Effect PRODUCTION(int production) {
        return PRODUCTION("Production: +" + production, VariableGameNum.Num(production));
    }

    /** Field Constant Continuous production abbreviation. */
    public static Effect PRODUCTION(String effectText, VariableGameNum production) {
        if (!effectText.toLowerCase().contains("production")) {
            throw new IllegalArgumentException("Production continuous (" + effectText + ") doesn't contain \"rideable\"");
        }
        return Effect.FIELD_CONSTANT_CONTINUOUS(effectText,
            EffectChange.of(EffectChangeType.Production, TargetType.UsingCommander, production)
        );
    }

    /** Field Trigger */
    public static Effect OVERCLOCKED(int strength) {
        return Effect.FIELD_TRIGGER("Overclocked " + strength + ".",
            new ArrayList<Condition>(List.of(
                Condition.of(ConditionType.MinThings, List.of(TargetType.Self, TargetType.JustUsedEffect), 1)
            )),
            new ArrayList<EffectChange>(List.of(
                EffectChange.of(EffectChangeType.Damage, TargetType.Self, strength)
            ))
        );
    }

    /** Field Continuous */
    public static Effect IMMOBILE() {
        return Effect.FIELD_CONSTANT_CONTINUOUS("Immobile.",
            EffectChange.of(EffectChangeType.Immobile, TargetType.Self)
        );
    }
}
