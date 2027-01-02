package ew.engine.cards;

import ew.engine.board.commanderInstance.CommanderInstance;
import ew.engine.cards.effects.*;
import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;
import ew.playerData.CardStored;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

public enum CardDefinition {
    Commander(0),
    Zone(1),
    TestCard(2),
    Win(22),

    // Ordered by attribute.
    PikeTrooper(3),
    BackroomDealer(4),
    ConspiracyToken(5),
    Conscript(20),
    TotalBlackoutProtocol(21),

    BombardWagon(6),
    Gadget(10),

    IronSmelter(7),

    SolarCollector(8),
    TreeToken(15),

    Piranha(9),

    WindMagician(11),

    RawAllConsumer(12),

    Raptor(13),
    TradeElephant(14),

    Plantsheep(16),
    SacrificialImp(23),

    InterceptNode(17),
    SliceSnatcher(18),
    PacketSniffer(19),
    ;
    // next id: 24

    public final int cardID;
    boolean isStorable = true;
    public final CardRarity rarity;
    public final String cardArt;
    public final String name;
    public final CardType type;
    public final CardAttribute attribute;
    public final int health;
    public final boolean isToken;
    public final boolean isDecisive;
    public final Effect placeCost;
    public final List<Effect> effects;

    CardDefinition(int id) {
        this.cardID = id;
        cardArt = "Card Placeholder.jpg";
        // cardArt = originalName + ".png";

        switch(name()) {
            case "Commander" -> {
                isStorable = false;
                rarity = CardRarity.COMMON;
                name = "Commander";
                type = CardType.COMMANDER;
                attribute = CardAttribute.none;
                health = CommanderInstance.STARTING_HEALTH;
                isToken = false;
                isDecisive = false;
                placeCost = Effect.EMPTY(EffectType.PlaceCost);

                /*
                 * A commander's Opportunity to Play are Effect they have.
                 * The base uses for an opportunity to play, which they automatically get, are:
                 *  a) place 1 card from their hand by paying its placement cost
                 *  b) place 1 face down decisive card or face up card in their decisive deck by paying its placement cost
                 *  c) activate one Activatable change whose activation condition is met and whose cost can be paid (not included, is an change of the card)
                 *  d) unshroud a shrouded card they own, if it hasn’t been shrouded this turn
                 *  e) destroy a production card they control on a production zone
                 *  f) make a card they control ride a rideable card they control adjacent to it.
                 */
                effects = List.of(
                    Effect.OPPORTUNITY(
                        "Place a card from your hand.",
                        EffectChange.of(
                            EffectChangeType.Place,
                            List.of(TargetType.CardsInYourHand, TargetType.PlacementCostIsMet),
                            1)
                    ),
                    Effect.OPPORTUNITY(
                        "Place a face down decisive card from your decisive deck.",
                        EffectChange.of(
                            EffectChangeType.Place,
                            List.of(TargetType.CardsInYourDecisiveDeck, TargetType.DecisiveCards, TargetType.FaceDownCards, TargetType.PlacementCostIsMet),
                            1)
                    ),
                    Effect.OPPORTUNITY(
                        "Place a face up card from your decisive deck.",
                        EffectChange.of(
                            EffectChangeType.Place,
                            List.of(TargetType.CardsInYourDecisiveDeck, TargetType.FaceUpCards, TargetType.PlacementCostIsMet),
                            1)
                    ),
                    Effect.OPPORTUNITY(
                        "Unshroud a card you control that wasn't shrouded this turn.",
                        EffectChange.of(
                            EffectChangeType.Unshroud,
                            List.of(TargetType.CardsYouControl, TargetType.ShroudedCards, TargetType.CardsNotShroudedThisTurn),
                            1)
                    ),
                    /*
                    A random bot is equally likely to place a card as it is to destroy its own production card.
                    So, this is commented out for now.
                    Effect.OPPORTUNITY(
                        "Destroy a production card you control on a production zone.",
                        EffectChange.of(
                            EffectChangeType.Destroy,
                            List.of(TargetType.CardsYouControl, TargetType.ProductionZones, TargetType.ProductionCards),
                            1)
                    ), */
                    Effect.OPPORTUNITY(
                        "Make a card you control ride a rideable card adjacent to it, paying its rideable cost.",
                        EffectChange.of(
                            EffectChangeType.RideAdjacent,
                            TargetType.CardsYouControl,
                            1)
                    )
                );
            }

            case "Zone" -> {
                isStorable = false;
                name = "Zone";
                rarity = CardRarity.COMMON;
                type = CardType.ZONE;
                attribute = CardAttribute.none;
                health = 0;
                isToken = false;
                isDecisive = false;
                placeCost = Effect.EMPTY(EffectType.PlaceCost);
                effects = List.of(); // Zones will usually not have any Effect
            }

            case "PikeTrooper" -> {
                rarity = CardRarity.COMMON;
                name = "Pike Trooper";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Human;
                health = 2;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 3);

                effects = List.of(
                    Effect.UNSHROUD(
                        "Move this card forwards 1 zone.",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.MoveForwards, TargetType.Self, 1)
                        ))
                    ),
                    Effect.ACTION("""
                            Thrust
                            3 Damage, +1 if this card is on your opponent's side.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(
                                EffectChangeType.Damage,
                                TargetType.Target,
                                VariableGameNum.Variable(3, VariableNumType.BonusForThisOnOpponentsSide, 1))
                        ))
                    )
                );
            }

            case "BombardWagon" -> {
                rarity = CardRarity.COMMON;
                name = "Bombard Wagon";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Machine;
                health = 5;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 4);

                effects = List.of(
                    Effect.ACTION(
                        "Bombard - Cannot Target Production Zones. Multiattack 3. 1 Damage.",
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(EffectChangeType.MultiTarget,
                                TargetType.AttackZones,
                                3,
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(1)
                        ))
                    )
                );
            }

            case "IronSmelter" -> {
                rarity = CardRarity.COMMON;
                name = "Iron Smelter";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Rock;
                health = 4;

                placeCost = Effect.BASIC_MATERIAL(CardType.PRODUCTION, 4);

                effects = List.of(
                    Effect.PRODUCTION(1),
                    Effect.FIELD_TRIGGER(
                        "Once per turn, if a production card you own is discarded or destroyed → gain 2 material.",
                        new ArrayList<Condition>(List.of(
                            Condition.UsesPerTurn(1),
                            Condition.Exists(TargetType.CardsJustDestroyedOrDiscarded, TargetType.CardsYouOwn, TargetType.ProductionCards)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.GainMaterial, TargetType.UsingCommander, 2)
                        ))
                    )
                );
            }

            case "SolarCollector" -> {
                rarity = CardRarity.COMMON;
                name = "Solar Collector";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Plant;
                health = 2;

                placeCost = Effect.BASIC_MATERIAL(CardType.PRODUCTION, 3);

                effects = List.of(
                    Effect.PRODUCTION(2),
                    Effect.FIELD_TRIGGER(
                        "If the build phase ends → add 1 Energy Counter to this card.",
                        new ArrayList<Condition>(List.of(
                            Condition.Timing(ConditionType.BuildPhaseEnds)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddEnergyCounters, TargetType.Self, 1)
                        ))
                    ),
                    Effect.ACTION("""
                        Collect
                        Remove x Energy Counters from cards you control and target a card → the target restores x (max 2).
                        """,
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.RemoveEnergyCounters, TargetType.CardsYouControl,
                                VariableGameNum.DefineX( // Min is 0
                                    VariableGameNum.Variable(0, VariableNumType.ThisCardsEnergyCounters, 1,
                                        // Max is this card's num of Energy Counters
                                        VariableGameNum.ZERO(), VariableGameNum.Num(2))) // max 2
                            ),
                            Target.of(TargetType.CardsOnTheField)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.Restore, TargetType.Target, VariableGameNum.PreviousX())
                        ))
                    )
                );
            }

            case "Piranha" -> {
                rarity = CardRarity.COMMON;
                name = "Piranha";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Water;
                health = 1;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 2);

                effects = List.of(
                    Effect.UNSHROUD(
                        "Move this card 1 zone forwards, backwards, left, or right.",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.MoveAnyDirection, TargetType.Self, 1)
                        ))
                    ),
                    Effect.FIELD_TRIGGER(
                        "If the combat phase begins, remove 1 Tide Counter from this card → move this card forwards or backwards 1 zone.",
                        new ArrayList<Condition>(List.of(
                            Condition.Timing(ConditionType.CombatPhaseBegins)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.RemoveTideCounters, TargetType.Self, 1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.MoveForwardsOrBackwards, TargetType.Self, 1)
                        ))
                    ),
                    Effect.ACTION(
                        """
                            Nip
                            Multiattack: 2 different zones.
                            1 Damage.
                            This card gains 1 Tide Counter for each unique card this attack damages.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(EffectChangeType.UniqueTarget, 2,
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(1),
                            EffectChange.of(EffectChangeType.AddTideCounters, TargetType.Self,
                                VariableGameNum.Variable(0, VariableNumType.PerUniqueDamagedTarget, 1))
                        ))
                    )
                );
            }

            case "BackroomDealer" -> {
                rarity = CardRarity.RARE;
                name = "Backroom Dealer";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Human;
                health = 6;

                placeCost = Effect.BASIC_MATERIAL(CardType.PRODUCTION, 6);

                effects = List.of(
                    Effect.PRODUCTION(2),
                    Effect.FIELD_ACTIVATABLE(
                        "While you control a shrouded card in attack zone(s), pay 3 material → " +
                            "place a shrouded Conspiracy Token, then you can secretly swap the positions of " +
                            "two shrouded cards you own in attack zones.",
                        new ArrayList<Condition>(List.of(
                            Condition.Exists(TargetType.FieldZones, TargetType.ShroudedCards, TargetType.CardsYouControl)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.PayMaterial, TargetType.UsingCommander, 3)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.PlaceConspiracyTokenShrouded, List.of(TargetType.ZonesOnly, TargetType.AttackZones), 1),
                            EffectChange.conditional(Condition.OPTIONAL(),
                                EffectChangeType.SecretlySwap2From, List.of(TargetType.CardsYouControl, TargetType.ShroudedCards), 1)
                        ))
                    )
                );
            }

            case "ConspiracyToken" -> {
                isStorable = false;
                rarity = CardRarity.TOKEN;
                name = "Conspiracy Token";
                isToken = true;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Human;
                health = 1;

                placeCost = Effect.TOKEN_COST(type); // which is nothing

                effects = List.of(
                    Effect.UNSHROUD(
                        "Destroy this card.",
                        EffectChange.of(EffectChangeType.Destroy, TargetType.Self)
                    )
                );
            }

            case "TreeToken" -> {
                isStorable = false;
                rarity = CardRarity.TOKEN;
                name = "Tree Token";
                isToken = true;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Plant;
                health = 2;

                placeCost = Effect.TOKEN_COST(type); // which is nothing

                effects = List.of(
                    Effect.FIELD_TRIGGER("If the Aftermath Phase ends " +
                        "→ you gain 1 Energy Counter.",
                        new ArrayList<Condition>(List.of(
                            Condition.Timing(ConditionType.AftermathPhaseEnds)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddEnergyCounters, TargetType.UsingCommander, 1)
                        )))
                );
            }

            case "Gadget" -> {
                rarity = CardRarity.COMMON;
                name = "Gadget";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Machine;
                health = 3;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 2);

                effects = List.of(
                    Effect.FIELD_ACTIVATABLE(
                        "Once per turn → " +
                            "randomly choose 1: (1) Move a machine card you control backwards 1 zone. (2) Move a machine card" +
                            "you control forwards 1 zone. (3) Both players draw 1 card. (4) Draw 1 card from your opponent's deck." +
                            "(5) Return this card to the hand, and if you do, place a machine card from your hand, except this card" +
                            "paying its place cost minus 2.",
                        new ArrayList<Condition>(List.of(
                            Condition.UsesPerTurn(1)
                        )),
                        new ArrayList<EffectChange>(List.of(

                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.RandomlyChoose(5, 1),
                            EffectChange.conditional(Condition.CHOICE1(), EffectChangeType.MoveBackwards, List.of(TargetType.CardsYouControl, TargetType.MachineCards), 1),
                            EffectChange.conditional(Condition.CHOICE2(), EffectChangeType.MoveForwards, List.of(TargetType.CardsYouControl, TargetType.MachineCards), 1),
                            EffectChange.conditional(Condition.CHOICE3(), EffectChangeType.Draw, TargetType.Commanders, 1),
                            EffectChange.conditional(Condition.CHOICE4(), EffectChangeType.DrawFromOpponentsDeck, TargetType.UsingCommander, 1),
                            EffectChange.conditional(Condition.CHOICE5(), EffectChangeType.AddToHand, TargetType.Self, 1),
                            EffectChange.conditional(Condition.AndIfYouDo(), EffectChangeType.PlaceMinusStrengthMaterialMin0,
                                List.of(TargetType.CardsInHand, TargetType.MachineCards, TargetType.CardsExceptThisCard), 2)
                        ))
                    )
                );
            }

            // To test a place cost that isn't just material, and also a discard of two things, and also 2 choices.
            case "RawAllConsumer" -> {
                rarity = CardRarity.RARE;
                name = "Raw All-Consumer";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Flame;
                health = 5;

                placeCost = Effect.PLACE_COST(CardType.ATTACK,
                    "6 Material and discard 2 cards.",
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.PayMaterial(6),
                        EffectChange.of(EffectChangeType.Discard, List.of(TargetType.CardsInHand, TargetType.CardsYouUse), 2)
                    ))
                );

                effects = List.of(
                    Effect.PLACED(
                        "Target a card in this card’s lane → the target ignites 3",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.MultiTarget, List.of(TargetType.ZonesInThisLane, TargetType.Cards), 1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddFlameCounters, TargetType.Target, 3)
                        ))
                    ),
                    Effect.FIELD_TRIGGER(
                        "If this card is destroyed while it has Flame Counter(s), discard 1 card → " +
                            "Choose 2: (1) Place this card, only paying its material cost. " +
                            "(2) Add 1 discarded Flame card you own to your hand. (3) Draw 1 card.",
                        new ArrayList<Condition>(List.of(
                            Condition.Exists(TargetType.Self, TargetType.CardsJustDestroyed),
                            Condition.of(ConditionType.MinFlameCounters, TargetType.Self, 1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.Discard, List.of(TargetType.CardsInHand, TargetType.CardsYouUse), 1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Choose(3, 2),
                            EffectChange.conditional(Condition.CHOICE1(), EffectChangeType.PlaceWithOnlyMaterialCost, TargetType.Self, 1),
                            EffectChange.conditional(Condition.CHOICE2(), EffectChangeType.AddToHand,
                                List.of(TargetType.CardsInDiscardPile, TargetType.CardsYouUse, TargetType.FlameCards), 1),
                            EffectChange.conditional(Condition.CHOICE3(), EffectChangeType.Draw, TargetType.UsingCommander, 1)
                        ))
                    ),
                    Effect.ACTION("""
                            Infernize
                            2 damage.
                            If the target is destroyed, this card ignites 3.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , true , true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(2),
                            EffectChange.conditional(Condition.TargetDestroyed(), EffectChangeType.AddFlameCounters,
                                TargetType.Self, 3)
                        ))
                    )
                );
            }

            // I don't want to have to change the resolving system later for rituals, so I'm just implementing one now.
            case "Plantsheep" -> {
                rarity = CardRarity.COMMON;
                name = "Plantsheep";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Ritual;
                health = 4;

                // Recall that this is the effect text:
                // By an Effect that uses cards, displace cards until the end of the second Aftermath Phase
                // after resolution whose material cost totals 6 Material, then pay 2 material for each card used
                placeCost = Effect.RITUAL_COST(CardType.ATTACK, 6, 2);

                effects = List.of(
                    Effect.PLACED(
                        "Target a card in this card's lane → the target restores 2.",
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.ZonesInThisLane, TargetType.Cards)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.RestoreTarget(2)
                        ))
                    ),
                    Effect.FIELD_TRIGGER(
                        "Twice per turn, if a card you control is destroyed, target a card you control → " +
                            "the target restores 1.",
                        new ArrayList<Condition>(List.of(
                            Condition.Exists(TargetType.CardsJustDestroyed, TargetType.CardsYouControl),
                            Condition.UsesPerTurn(2)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.CardsYouControl)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.RestoreTarget(1)
                        ))
                    ),
                    Effect.ACTIVATABLE(
                        "While this card is in your hand, reveal this card → " +
                            "place a ritual card from your hand using card(s) from your hand.",
                        new ArrayList<Condition>(List.of(
                            Condition.inPosition(TargetType.CardsInHand)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            // Reveal implicitly lasts until the end of aftermath.
                            EffectChange.duration(EffectChangeType.Reveal, TargetType.Self, 1, EffectDuration.END_AFTERMATH())
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.PlaceUsingHand, List.of(TargetType.CardsInHand, TargetType.CardsYouUse, TargetType.RitualCards), 1)
                        ))
                    ),
                    Effect.ACTION("""
                            Chew
                            If the target's health is higher than their original health halve the target's health, rounded up.
                            1 damage.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            // Since the condition is always defined to only go off if this has a valid target,
                            // this doesn't need the condition with the WithMoreHealthThanOriginal TargetType.
                            EffectChange.of(EffectChangeType.HalveHealthRoundedUp,
                                List.of(TargetType.Target, TargetType.WithMoreHealthThanOriginal),
                                1),
                            EffectChange.DamageTarget(1)
                        ))
                    )
                );
            }

            case "SacrificialImp" -> {
                rarity = CardRarity.COMMON;
                name = "Sacrificial Imp";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Ritual;
                health = 2;

                placeCost = Effect.RITUAL_COST(CardType.PRODUCTION, 3, 1);

                effects = List.of(
                    Effect.PRODUCTION(2),
                    Effect.TRIGGER(
                        "Always, if this card is used to place a card → gain 5 material.",
                        new ArrayList<Condition>(List.of(
                            // Always just means that there's no restriction on position.
                            // This card just needs to have just been used.
                            Condition.inPosition(TargetType.JustUsed)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.GainMaterial(5)
                        ))
                    ),
                    Effect.ACTIVATABLE(
                        "While this card is in your hand, reveal this card → " +
                            "place a ritual card from your hand using card(s) from your hand, including this card.",
                        new ArrayList<Condition>(List.of(
                            Condition.inPosition(TargetType.CardsInHand)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.duration(EffectChangeType.Reveal, TargetType.Self, 1, EffectDuration.END_AFTERMATH())
                        )),
                        new ArrayList<EffectChange>(List.of(
                            // "Including this card" actually means and this card, no matter where it is.
                            EffectChange.of(EffectChangeType.PlaceUsingHandAndSelfIn, List.of(TargetType.CardsInHand, TargetType.CardsYouUse, TargetType.RitualCards), 1)
                        ))
                    )
                );
            }

            // Rideable card test 1
            case "Raptor" -> {
                rarity = CardRarity.COMMON;
                name = "Raptor";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Beast;
                health = 3;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 2);

                effects = List.of(
                    Effect.FIELD_RIDEABLE(2),
                    Effect.ACTION("""
                            Chew Charge
                            If a card you don't control is in front of this card → move this card forwards 1 zone.
                            1 damage.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.conditional(Condition.CardInFrontOfThis(),
                                EffectChangeType.MoveForwards, TargetType.Self, 1),
                            EffectChange.DamageTarget(1)
                        ))
                    )
                );
            }

            // Rideable card test 2
            case "TradeElephant" -> {
                rarity = CardRarity.COMMON;
                name = "Trade Elephant";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Beast;
                health = 7;

                placeCost = Effect.BASIC_MATERIAL("6 Material (Must be placed backline)",
                    6, TargetType.YourBackline);

                effects = List.of(
                    Effect.FIELD_RIDEABLE("Rideable: must be beast, discard 1 card.",
                        List.of(TargetType.BeastCards),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.Discard, List.of(TargetType.CardsInHand, TargetType.CardsYouUse), 1)
                        ))
                    ),
                    Effect.FIELD_TRIGGER("If the combat phase begins and this card has a rider → " +
                        "move this card left or right, and if it does, this card gains 1 Travel Counter.",
                        new ArrayList<Condition>(List.of(
                            Condition.Timing(ConditionType.CombatPhaseBegins),
                            Condition.Exists(TargetType.Self, TargetType.CardsWithARider)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.MoveLeftOrRight, TargetType.Self, 1),
                            EffectChange.conditional(Condition.AndIfYouDo(), EffectChangeType.AddTravelCounters, TargetType.Self, 1)
                        ))
                    ),
                    Effect.FIELD_ACTIVATABLE("Once per turn, remove 4 Travel Counters from this card → draw 1 card.",
                        new ArrayList<Condition>(List.of(
                            Condition.UsesPerTurn(1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.RemoveTravelCounters, TargetType.Self, 4)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.Draw, TargetType.UsingCommander, 1)
                        ))
                    ),
                    Effect.ACTION("""
                            Trample
                            2 damage.
                            If this attack destroys a card, this card gains 1 Travel Counter.
                            """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(2),
                            EffectChange.conditional(Condition.TargetDestroyed(), EffectChangeType.AddTravelCounters, TargetType.Self, 1)
                        ))
                    )
                );
            }

            // Strategic trigger test
            case "WindMagician" -> {
                rarity = CardRarity.RARE;
                name = "Wind Magician";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Wind;
                health = 1;

                placeCost = Effect.BASIC_MATERIAL("4 Material (Must be placed backline)",
                4, TargetType.YourBackline);

                effects = List.of(
                    Effect.UNSHROUD("Move this card left or right 1 zone.",
                        EffectChange.of(EffectChangeType.MoveLeftOrRight, TargetType.Self, 1)),
                    Effect.STRATEGIC_TRIGGER("Strategic, if a card targets a zone(s) in this card's lane, except this card’s zone, " +
                        "unshroud this card and declare this card's lane → change one of the targets in this card’s declared lane to a different possible target.",
                        true,
                        new ArrayList<Condition>(List.of(
                            Condition.inPosition(TargetType.CardsOnTheField),
                            Condition.Exists(TargetType.ZonesOnly, TargetType.ZonesInThisLane, TargetType.ExceptThisZone, TargetType.Targeted)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.Unshroud, TargetType.Self, 1),
                            EffectChange.duration(EffectChangeType.DeclareThisLane, TargetType.Self, 1, EffectDuration.END_RESOLUTION())
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.ChangeToAnotherValidTarget, TargetType.TargetingThisDeclaredZones, 1)
                        ))
                    ),
                    Effect.ACTION("""
                        Miasma
                        1 damage.
                        If this attack damages a card you don't control, shroud this card.
                        """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, true , false, true , false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(1),
                            EffectChange.conditional(Condition.Exists(TargetType.Target, TargetType.CardsJustDamaged, TargetType.CardsYouDontControl),
                                EffectChangeType.Shroud, TargetType.Self, 1)
                        ))
                    )
                );
            }

            // Excavation test, and optional continuous test
            case "InterceptNode" -> {
                rarity = CardRarity.RARE;
                name = "Intercept Node";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Machine;
                health = 5;

                placeCost = Effect.BASIC_MATERIAL(CardType.PRODUCTION, 6);

                effects = List.of(
                    Effect.PLACED("Excavate 5 → add 1 SiGNL Counter to every excavated card.",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Excavate(5)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddAllSiGNLCounters, TargetType.ExcavatedCards, 1)
                        ))
                    ),
                    Effect.PRODUCTION(1),
                    Effect.FIELD_OPTIONAL_CONTINUOUS("Once per turn, when you excavate, you can add 1 SiGNL Counter " +
                        "to an excavated card of your choice, after the effect but before shuffling.",
                        1,
                        EffectChange.duration(EffectChangeType.ExcavateAddSiGNLtoExcavatedCardBeforeShuffle,
                            TargetType.UsingCommander, 1, EffectDuration.END_RESOLUTION())
                    ),
                    Effect.FIELD_TRIGGER("Once per turn, if you draw a card with SiGNL Counter(s) " +
                        "→ place that card, paying its place cost minus 2 (min 0)",
                        new ArrayList<Condition>(List.of(
                            Condition.UsesPerTurn(1)
                            // Since the change checks the target, it doesn't also need to be checked for beforehand.
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.PlaceMinusStrengthMaterialMin0,
                                List.of(TargetType.CardsJustDrawn, TargetType.CardsYouUse, TargetType.WithSiGNLCounters),
                                2)
                        ))
                    )
                );
            }

            // Excavation test
            case "SliceSnatcher" -> {
                rarity = CardRarity.COMMON;
                name = "Slice Snatcher";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Machine;
                health = 3;

                placeCost = Effect.PLACE_COST(CardType.ATTACK,
                    "2 Material while you control a card that mentions \"SiGNL Counter\"",
                    new ArrayList<Condition>(List.of(
                        Condition.Exists(TargetType.CardsYouControl, TargetType.WithSiGNLCounters)
                    )),
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.PayMaterial(2)
                    ))
                );

                effects = List.of(
                    Effect.PLACED("Excavate 3 → add 1 SiGNL Counter to every excavated card." +
                            "Don't shuffle the deck after this excavation.",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Excavate(3)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddAllSiGNLCounters, TargetType.ExcavatedCards, 1),
                            EffectChange.NoExcavationShuffling()
                        ))
                    ),
                    Effect.OVERCLOCKED(1),
                    Effect.ACTION("""
                        Construct
                        1 damage.
                        If the target is destroyed, excavate 3 and add 1 excavated card with SiGNL Counter(s) to your hand.
                        """,
                        new ArrayList<EffectChange>(List.of(
                            Target.pattern(
                                new Boolean[][] {
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(1),
                            EffectChange.Excavate(List.of(Condition.Exists(TargetType.Target, TargetType.CardsJustDestroyed)), 3),
                            // Doesn't say "And if you do", both are conditional on the first condition
                            EffectChange.conditional(Condition.Exists(TargetType.Target, TargetType.CardsJustDestroyed),
                                EffectChangeType.AddToHand, List.of(TargetType.ExcavatedCards, TargetType.WithSiGNLCounters), 1)
                        ))
                    )
                );
            }

            // Excavation test
            case "PacketSniffer" -> {
                rarity = CardRarity.RARE;
                name = "Packet Sniffer";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Machine;
                health = 4;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 4);

                effects = List.of(
                    Effect.UNSHROUD("Target a face up card you don't control and excavate 5 from your deck or your opponent's deck " +
                            "→ add 1 SiGNL Counter to every excavated card with the same attribute as the target.",
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.FaceUpCards, TargetType.CardsYouDontControl),
                            EffectChange.Excavate(TargetType.Commanders, 5)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddAllSiGNLCounters, List.of(TargetType.ExcavatedCards,
                                TargetType.CardsWithTheSameAttributeAsTarget), 1)
                        ))
                    ),
                    Effect.FIELD_ACTIVATABLE("Once per turn, excavate 5 " +
                        "→ remove 1 SiGNL Counter from an excavated card, and if you do, shroud this card.",
                        new ArrayList<Condition>(List.of(
                            Condition.UsesPerTurn(1)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Excavate(5)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.RemoveSiGNLCounters, TargetType.ExcavatedCards, 1),
                            EffectChange.conditional(Condition.AndIfYouDo(), EffectChangeType.Shroud, TargetType.Self, 1)
                        ))
                    ),
                    Effect.ACTION("""
                        Detection
                        Target a card adjacent to this card with a SiGNL Counter → deal 6 damage to the target and destroy this card.
                        """,
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.ZonesAdjacentToThis, TargetType.Cards, TargetType.WithSiGNLCounters)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.DamageTarget(6),
                            EffectChange.of(EffectChangeType.Destroy, TargetType.Self)
                        ))
                    )
                );
            }

            // Search Test
            case "Conscript" -> {
                rarity = CardRarity.EPIC;
                name = "Conscript";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Machine;
                health = 4;

                placeCost = Effect.PLACE_COST("Discard 1 card (Must be placed 1 zone in front of a " +
                    "human card you control) (May be placed in Open Field)",
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.of(EffectChangeType.Discard, List.of(TargetType.CardsInHand, TargetType.CardsYouUse), 1)
                    )),
                    EffectChange.PlacementZones(TargetType.OnlyAttackZonesOnYourSideAndOpenField,
                        TargetType.Zones1ZoneInFrontOfHumanCardsYouControl)
                );

                effects = List.of(
                    Effect.PLACED("Target the card 1 zone behind this card " +
                            "→ this card gains an action of your choice the target has.",
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.Zone1b, TargetType.Cards)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.duration(EffectChangeType.ThisGainsActionOf, TargetType.Target, 1,
                                EffectDuration.FOREVER())
                        ))
                    ),
                    Effect.FIELD_TRIGGER("If this card is destroyed, search a \"Conscript\" card " +
                        "→ add the searched card to your hand with 1 Rage Counter.",
                        new ArrayList<Condition>(List.of(
                            Condition.inPosition(TargetType.CardsJustDestroyed)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Search(TargetType.NameConscript)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.AddToHandWith1Rage, TargetType.SearchedCards, 1)
                        ))
                    )
                );
            }

            // Search Test
            case "CircuitBreaker" -> {
                rarity = CardRarity.RARE;
                name = "Circuit Breaker";
                isToken = false;
                isDecisive = false;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Machine;
                health = 2;

                placeCost = Effect.BASIC_MATERIAL(CardType.PRODUCTION, 3);

                effects = List.of(
                    Effect.PRODUCTION(1),
                    Effect.FIELD_CONSTANT_CONTINUOUS("If a card you control would be negated by a non-continuous Effect, " +
                            "destroy this card instead.",
                        EffectChange.of(EffectChangeType.WouldBeNegatedExceptByContinuousDestroyThisCard, TargetType.CardsYouControl)),
                    Effect.CONSTANT_CONTINUOUS("While this card is destroyed, if you would negate a card you don't own, " +
                            "add this card to your hand instead.",
                        Condition.inPosition(TargetType.DestroyedCardsOnField),
                        EffectChange.of(EffectChangeType.YouWouldNegateTargetAddThisCardToHand, TargetType.CardsYouDontOwn))
                );
            }

            case "TotalBlackoutProtocol" -> {
                rarity = CardRarity.EXOTIC;
                name = "Total Blackout Protocol";
                isToken = false;
                isDecisive = true;
                type = CardType.PRODUCTION;
                attribute = CardAttribute.Human;
                health = 14;

                placeCost = Effect.PLACE_COST(CardType.ATTACK,
                    "15 material WHILE you control 4 or more shrouded cards on attack zones.",
                    new ArrayList<Condition>(List.of(
                        Condition.Exists(4, TargetType.CardsYouControl, TargetType.ShroudedCards)
                    )),
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.PayMaterial(15)
                    ))
                );

                effects = List.of(
                    Effect.UNSHROUD("Excavate 5 → place 1 excavated shroudable card shrouded, without paying its place cost.",
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Excavate(5)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.PlaceWithNoCostShrouded, List.of(TargetType.ExcavatedCards, TargetType.ShroudableCards))
                        ))
                    ),
                    Effect.PRODUCTION("Production: +?, where ? is the number of face up shroudable cards you control.",
                        VariableGameNum.Variable(VariableNumType.FaceUpShroudableCardsControlled)),
                    Effect.STRATEGIC_TRIGGER("Strategic, once per turn, while a card you own has unshrouded this phase, " +
                            "target a shrouded card you control or a card you control with an Unshroud effect " +
                            "→ choose 1: (1) The target unshrouds. (2) The target shrouds.",
                        new ArrayList<Condition>(List.of(
                            Condition.inPosition(TargetType.CardsOnTheField),
                            Condition.UsesPerTurn(1),
                            Condition.Exists(TargetType.CardsYouOwn, TargetType.CardsUnshroudedThisPhase)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.CardsYouControl, TargetType.ShroudableCards)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.Choose(2, 1),
                            EffectChange.conditional(Condition.CHOICE1(), EffectChangeType.UnshroudAll, TargetType.Target, 1),
                            EffectChange.conditional(Condition.CHOICE2(), EffectChangeType.ShroudAll, TargetType.Target, 1)
                        ))
                    ),
                    Effect.ACTION("""
                        Engage
                        Target a face up card adjacent to 2 or more shrouded cards you control → \
                        unshroud all cards adjacent to the target, and deal ? damage to your opponent, \
                        where ? is the number of cards unshrouded by this Effect.
                        """,
                        new ArrayList<EffectChange>(List.of(
                            Target.of(TargetType.FaceUpCards, TargetType.ZonesAdjacentTo2PlusShroudedCards)
                        )),
                        new ArrayList<EffectChange>(List.of(
                            EffectChange.of(EffectChangeType.UnshroudAll, TargetType.ZonesAdjacentToTarget),
                            EffectChange.of(EffectChangeType.Damage, TargetType.OpponentCommander,
                                VariableGameNum.Variable(VariableNumType.NumberAffectedByLastChange))
                        ))
                    )
                );
            }

            case "Win" -> {
                // Delete this card later.
                // This is here so that games actually do end. It's pretty easy to do nothing and throw.
                // isStorable = false;
                rarity = CardRarity.COMMON;
                name = "Win";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Human;
                health = 10;

                placeCost = Effect.BASIC_MATERIAL(CardType.ATTACK, 1);

                effects = List.of(
                    Effect.ACTION("Big Shot", 10,
                        new Boolean[][] {
                            {false, false, false, false, false, false, false},
                            {false, false, false, false, false, false, false},
                            {false, false, false, true , false, false, false},
                            {false, false, false, false, false, false, false},
                            {false, false, false, false, false, false, false},
                            {false, false, false, false, false, false, false},
                            {false, false, false, false, false, false, false}
                        })
                );
            }

            case "TestCard" -> {
                // This isn't an actual card in tha game, rather,
                // This is to attempt to show the different things you can do with effects.
                // isStorable = false;
                rarity = CardRarity.COMMON;
                name = "Test Card";
                isToken = false;
                isDecisive = false;
                type = CardType.ATTACK;
                attribute = CardAttribute.Human;
                health = 2;

                placeCost = Effect.PLACE_COST(
                    "1 Material. May only be placed Frontline.",
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.PayMaterial(1)
                    )),
                    new ArrayList<EffectChange>(List.of(
                        EffectChange.of(EffectChangeType.selfPlacementEffect,
                            // The target type on the self placement effect is what determines the types of zones the card can be placed on.
                            List.of(TargetType.OnlyAttackZonesOnYourSide, TargetType.FrontlineZones), VariableGameNum.ONE())
                        // This can also be written as:
                        // EffectChange.PlacementRestriction(TargetType.OnlyAttackZonesOnYourSide, TargetType.FrontlineZones)
                    ))
                );

                effects = List.of(
                    // An Effect is a List<Condition> conditions, List<EffectChange> cost portion, and → List<EffectChange> effect portion.
                    Effect.ACTIVATABLE(
                        "Twice per turn, while you have more health than your opponent " +
                            "→ restore a card you control 1, and if you do, deal 1 damage to yourself.",
                        false,
                        new ArrayList<Condition>(List.of(
                            // This is implicit for every action, unshroud and FIELD Effect.
                            // It means the card must be on the field to use its effect, which is most effects.
                            Condition.inPosition(TargetType.CardsOnTheField),
                            Condition.of(ConditionType.MaxEffectPerTurn, TargetType.Self, VariableGameNum.Num(2)),
                            Condition.of(ConditionType.MinHealth, TargetType.UsingCommander,  // Your health
                                VariableGameNum.Variable(1, VariableNumType.OpponentCommanderHealth, 1)) // Is at least the opponent's + 1
                            // The abbreviation for this is Condition.HigherHealthThanOpponent()
                        )),
                        new ArrayList<EffectChange>(),
                        new ArrayList<EffectChange>(List.of(
                            // Restores one card you control 1.
                            EffectChange.of(EffectChangeType.Restore, TargetType.CardsYouControl, 1),
                            // Effects can be conditional. This will only resolve if you resolve the Restore effect.
                            EffectChange.conditional(Condition.AndIfYouDo(), EffectChangeType.Damage, TargetType.Self, 1)
                        ))
                    ),
                    Effect.ACTION("""
                            Invisible Knife
                            While you control no other attack cards, or, if you have no cards in your hand, \
                            Multiattack: 3 different zones.
                            Displace every card in your hand until the second aftermath phase after resolution or this card leaves the field \
                            → the target restores 1, and if they have more health than their original health, deal ? damage to the target \
                            where ? is this card's health, doubled.
                            """,
                        new ArrayList<Condition>(List.of(
                            // Condition are also true if it's conditions are true. So this reads as "or". This can be chained infinitely.
                            Condition.conditional(
                                // While the maximum amount of attack cards you control that aren't this card are 0
                                Condition.of(ConditionType.MaxThings, List.of(TargetType.CardsYouControl, TargetType.AttackCards, TargetType.NotSelf), 0),
                                // OR the maximum amount of cards in --either commander's hand-- that you use (so your cards) is 0
                                ConditionType.MaxThings, List.of(TargetType.CardsInHand, TargetType.CardsYouUse), 0)
                        )),
                        new ArrayList<EffectChange>(List.of( // Since it's different zones, it's a unique target.
                            Target.pattern(EffectChangeType.UniqueTarget,
                                3, // Multiattack is just an abbreviation for making multiple targets. Putting 3 here is the same as if you had duplicated the target 3 times.
                                new Boolean[][] { // Where the array is true is where the card can target. Highlight true for it to be more visible.
                                    {false, false, false, false, false, false, false},
                                    {false, false, false, true , false, false, false},
                                    {false, true , true , false, true , false, false},
                                    {false, false, false, true , false, false, false}, // The center column of this row is the zone of the card making the target. Marked as true here.
                                    {false, false, true , false, true , true , false},
                                    {false, false, false, true , false, false, false},
                                    {false, false, false, false, false, false, false}
                                }
                            ), // You don't just have to have the target as the cost of an action.
                            EffectChange.duration(EffectChangeType.DisplaceAll, List.of(TargetType.CardsInHand, TargetType.CardsYouUse),
                                1, // Strength for this change type doesn't matter.
                                // Then, the effect has a duration.
                                // Duration end immediately if their condition is false (the first condition in this case).
                                // Duration tick when their ticksOn condition is true (checked after every simultaneous event)
                                // When a duration ticks it's tickNum number of times, it ends.
                                EffectDuration.conditional(
                                    // Ends immediately if this card isn't one of the cards on the field
                                    Condition.Exists(TargetType.Self, TargetType.CardsOnTheField),
                                    // Ticks when the aftermath phase ends
                                    Condition.of(ConditionType.AftermathPhaseEnds, TargetType.Gamestate),
                                    // Ticks twice to end
                                    2)
                            )
                        )),
                        new ArrayList<EffectChange>(List.of(
                            // Multiattack targets multiple cards, so this is RestoreAll rather than restore.
                            EffectChange.of(EffectChangeType.RestoreAll, TargetType.Target, 1),
                            // DamageAll for the same reason. This damages targets with more health than original, which is the only correct
                            // implementation that doesn't damage other targets. This doesn't need the condition since an effect does not resolve
                            // if it's change would do nothing, as determined by the condition in {@link EffectChange#getChangeCondition}, which
                            // every EffectChange goes through.
                            EffectChange.of(EffectChangeType.DamageAll, List.of(TargetType.Target, TargetType.WithMoreHealthThanOriginal),
                                VariableGameNum.DOUBLED(VariableGameNum.Variable(VariableNumType.UsersHealth)))
                            // This can ALSO be written as VariableGameNum.Variable(0, VariableNumType.UsersHealth, 2),
                            // since a modifier of 2 makes each health count as two, but that's less readable, I think.
                            // VariableGameNum without a written modifier are generally modifier 1.
                        ))
                    )
                );
            }

            default -> throw new IllegalArgumentException("Card not implemented: " + name());
        }
    }

    /// Used by the constructors to make an originalID for every EffectObject.
    private static final class EffectIDs {
        static final AtomicInteger next = new AtomicInteger(1);
    }
    public static int getNextOriginalEffectID() { return EffectIDs.next.getAndIncrement(); }

    public boolean isStorable() { return isStorable; }

    private static final Map<Integer, CardDefinition> cards = new HashMap<>();
    static {
        for (CardDefinition def : values()) {
            if (cards.put(def.cardID, def) != null)
                throw new IllegalStateException("Duplicate cardID " + def.cardID);
        }
    }

    public static Set<CardDefinition> getPlayableCards() {
        return Arrays.stream(values()).filter(c -> c.isStorable).collect(Collectors.toCollection(LinkedHashSet::new)); // In order, so seeds are repeatable
    }

    public static Set<CardDefinition> getPlayableCardsAndTokens() {
        return Arrays.stream(values()).filter(c -> c.isStorable || c.isToken).collect(Collectors.toCollection(LinkedHashSet::new)); // In order, so seeds are repeatable
    }

    public static CardDefinition fromStored(CardStored stored) {
        return fromInt(stored.cardID());
    }

    public static CardDefinition fromInt(int cardID) {
        CardDefinition def = cards.get(cardID);
        if (def == null) throw new IllegalArgumentException("No card for ID " + cardID);
        return def;
    }

    public int toInt() {
        return this.cardID;
    }

    /** Returns a token's CardDefinition based on its referenced EffectChangeType */
    public static CardDefinition getTokenID(EffectChangeType tokenPlacement) {
        if (tokenPlacement.getDetail() instanceof ChangeDetail.PlaceToken(String cardName)) {
            for (CardDefinition def : values()) if (def.name().equals(cardName)) return def;
        } if (tokenPlacement.getDetail() instanceof ReplacementChange a) {
            return getTokenID(a.getReplacing()); }
        throw new IllegalArgumentException("Token type (" + tokenPlacement + ") not yet implemented.");
    }

    public static int nameToInteger(String name) {
        for (int i = 0; i < values().length; i++) {
            if (values()[i].name.equals(name)
            || values()[i].name().equals(name)) return i;
        }
        throw new IllegalArgumentException("Invalid card name (" + name + ") for integerToName");
    }
}
