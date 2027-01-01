package ew.engine.cards.effects;

import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;
import ew.engine.resolver.VariableNumType;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

/**
 * Conditions (along with the change's type) are what determine when an change can be used.
 * This is an information class.
 */
public class Condition implements hasOriginal, isOriginal {
    /// The conditions for whether the condition is checked. If any of these are false, the condition is considered true.
    final List<Condition> conditions;
    final ConditionType type;
    final List<TargetType> targetType; // Multiple targets indicates more stipulations checked cards must meet
    final VariableGameNum check;
    final int originalID;

    /// If every condition on a condition is true, then the condition itself is true, without checking it.
    public List<Condition> getCheckConditions() {
        return conditions;
    }
    public ConditionType getType() {
        return type;
    }
    public List<TargetType> getTarget() {
        return targetType;
    }
    public VariableGameNum getCheck() {
        return check;
    }
    public int getOriginalID() { return originalID; }

    protected Condition(List<Condition> checkConditions, ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        if (check.getType().isChoosing()) throw new IllegalArgumentException("Conditions cannot have choosing VariableGameNum type: " + check.getType());
        this.originalID = CardDefinition.getNextOriginalEffectID();
        this.conditions = checkConditions;
        this.type = type;
        this.targetType = targetType;
        this.check = check;
    }

    /// <p> {@code ConditionType.minThings}
    /// <p> ({@code TargetType.self}, {@code usableState})
    /// <p> {@code 1}
    public static Condition inPosition(List<TargetType> usableState) {
        return new Condition(List.of(), ConditionType.MinThings,
            Stream.concat(Stream.of(TargetType.Self), usableState.stream()).toList(), VariableGameNum.ONE());
    }

    /// <p> {@code ConditionType.minThings}
    /// <p> ({@code TargetType.self}, {@code usableState})
    /// <p> {@code 1}
    public static Condition inPosition(TargetType... usableState) {
        return inPosition(List.of(usableState));
    }

    public static Condition UsesPerTurn(int perTurn) {
        return new Condition(List.of(), ConditionType.MaxEffectPerTurn, List.of(TargetType.Self), VariableGameNum.Num(perTurn));
    }

    public static Condition UsesPerPhase(int perPhase) {
        return new Condition(List.of(), ConditionType.MaxEffectPerPhase, List.of(TargetType.Self), VariableGameNum.Num(perPhase));
    }

    public static Condition Exclusive() {
        return new Condition(List.of(), ConditionType.ExclusivePerTurn, List.of(TargetType.Self), VariableGameNum.ONE());
    }

    public static Condition Exclusive(int perTurn) {
        return new Condition(List.of(), ConditionType.ExclusivePerTurn, List.of(TargetType.Self), VariableGameNum.Num(perTurn));
    }

    /// The using commander has less health than the opponent
    public static Condition LowerHealthThanOpponent() {
        return HasLowerHealth(TargetType.UsingCommander, VariableNumType.OpponentCommanderHealth);
    }

    public static Condition HasLowerHealth(TargetType has, VariableNumType than) {
        return HasLowerHealth(List.of(has), than);
    }

    public static Condition HasLowerHealth(List<TargetType> has, VariableNumType than) {
        // Min health of has
        return of(ConditionType.MaxHealth, has,
            // Is greater than the num of than + 1
            VariableGameNum.Variable(-1, than));
    }


    /// The using commander has more health than the opponent.
    public static Condition HigherHealthThanOpponent() {
        return HasHigherHealth(TargetType.UsingCommander, VariableNumType.OpponentCommanderHealth);
    }

    public static Condition HasHigherHealth(TargetType has, VariableNumType than) {
        return HasHigherHealth(List.of(has), than);
    }

    public static Condition HasHigherHealth(List<TargetType> has, VariableNumType than) {
        // Min health of has
        return of(ConditionType.MinHealth, has,
            // Is greater than the num of than + 1
            VariableGameNum.Variable(1, than));
    }

    /// Only use AndIfYouDo for EffectChange Condition.
    public static Condition AndIfYouDo() {
        return new Condition(List.of(), ConditionType.IfLastChangeResolved, List.of(TargetType.Self), VariableGameNum.ONE());
    }

    /// Only use optional for EffectChange Condition.
    public static Condition OPTIONAL() {
        return new Condition(List.of(), ConditionType.Optional, List.of(), VariableGameNum.ONE());
    }

    public static Condition Timing(ConditionType timingPoint) {
        return new Condition(List.of(), timingPoint, List.of(TargetType.Gamestate), VariableGameNum.ONE());
    }

    public static Condition CHOICE1() {
        return of(ConditionType.Choice, TargetType.Self, 1);
    }

    public static Condition CHOICE2() {
        return of(ConditionType.Choice, TargetType.Self, 2);
    }

    public static Condition CHOICE3() {
        return of(ConditionType.Choice, TargetType.Self, 3);
    }

    public static Condition CHOICE4() {
        return of(ConditionType.Choice, TargetType.Self, 4);
    }

    public static Condition CHOICE5() {
        return of(ConditionType.Choice, TargetType.Self, 5);
    }

    public static Condition CHOICE6() {
        return of(ConditionType.Choice, TargetType.Self, 6);
    }

    public static Condition TargetDestroyed() {
        return of(ConditionType.MinThings, List.of(TargetType.Target, TargetType.DestroyedCardsOnField), 1); }

    public static Condition CardInFrontOfThis() {
        return of(ConditionType.MinThings, List.of(TargetType.ZonesInFrontOfThis, TargetType.Cards), 1); }

    public static Condition Exists(TargetType... target) {
        return of(ConditionType.MinThings, Arrays.asList(target), 1);
    }

    public static Condition Exists(int num, TargetType... target) {
        return of(ConditionType.MinThings, Arrays.asList(target), VariableGameNum.Num(num));
    }

    public static Condition Exists(List<TargetType> target) {
        return of(ConditionType.MinThings, target, VariableGameNum.ONE());
    }

    public static Condition Exists(int num, List<TargetType> target) {
        return of(ConditionType.MinThings, target, VariableGameNum.Num(num));
    }

    public static Condition MET() { return of(ConditionType.ALWAYS_MET, TargetType.Self); } // Self is probably just the fastest targetType.

    public static Condition NOT_MET() { return of(ConditionType.NOT_MET, TargetType.Self); } // Self is probably just the fastest targetType.

    public static Condition of(ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        return new Condition(List.of(), type, targetType, check);
    }

    public static Condition of(ConditionType type, List<TargetType> targetType, int check) {
        return of(type, targetType, VariableGameNum.Num(check));
    }

    public static Condition of(ConditionType type, TargetType targetType, VariableGameNum check) {
        return of(type, List.of(targetType), check);
    }

    public static Condition of(ConditionType type, TargetType targetType, int check) {
        return of(type, List.of(targetType), VariableGameNum.Num(check));
    }

    /// Sets check to 1.
    public static Condition of(ConditionType type, TargetType targetType) {
        return of(type, List.of(targetType), VariableGameNum.ONE());
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(List<Condition> checkConditions, ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        return new Condition(checkConditions, type, targetType, check);
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(List<Condition> checkConditions, ConditionType type, List<TargetType> targetType, int check) {
        return conditional(checkConditions, type, targetType, VariableGameNum.Num(check));
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(List<Condition> checkConditions, ConditionType type, TargetType targetType, VariableGameNum check) {
        return conditional(checkConditions, type, List.of(targetType), check);
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(List<Condition> checkConditions, ConditionType type, TargetType targetType, int check) {
        return conditional(checkConditions, type, List.of(targetType), VariableGameNum.Num(check));
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(Condition checkCondition, ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        return new Condition(List.of(checkCondition), type, targetType, check);
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(Condition checkConditions, ConditionType type, List<TargetType> targetType, int check) {
        return conditional(checkConditions, type, targetType, VariableGameNum.Num(check));
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(Condition checkCondition, ConditionType type, TargetType targetType, VariableGameNum check) {
        return conditional(checkCondition, type, List.of(targetType), check);
    }

    /// A conditional condition is also legal when it's conditions are true.
    public static Condition conditional(Condition checkCondition, ConditionType type, TargetType targetType, int check) {
        return conditional(checkCondition, type, List.of(targetType), VariableGameNum.Num(check));
    }
}
