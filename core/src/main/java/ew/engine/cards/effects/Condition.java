package ew.engine.cards.effects;

import ew.engine.cards.CardDefinition;
import ew.engine.resolver.VariableGameNum;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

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
        Condition condition = new Condition(List.of(), ConditionType.MinThings, new ArrayList<>(List.of(TargetType.Self)), VariableGameNum.Num(1));
        condition.getTarget().addAll(usableState);
        return condition;
    }

    /// <p> {@code ConditionType.minThings}
    /// <p> ({@code TargetType.self}, {@code usableState})
    /// <p> {@code 1}
    public static Condition inPosition(TargetType usableState) {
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
        return of(ConditionType.MinThings, List.of(TargetType.Target, TargetType.DestroyedCards), 1); }

    public static Condition CardInFrontOfThis() {
        return of(ConditionType.MinThings, List.of(TargetType.ZonesInFrontOfThis, TargetType.Cards), 1); }

    public static Condition Exists(TargetType... target) {
        return of(ConditionType.MinThings, Arrays.asList(target), 1);
    }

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

    public static Condition conditional(List<Condition> checkConditions, ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        return new Condition(checkConditions, type, targetType, check);
    }

    public static Condition conditional(List<Condition> checkConditions, ConditionType type, List<TargetType> targetType, int check) {
        return conditional(checkConditions, type, targetType, VariableGameNum.Num(check));
    }

    public static Condition conditional(List<Condition> checkConditions, ConditionType type, TargetType targetType, VariableGameNum check) {
        return conditional(checkConditions, type, List.of(targetType), check);
    }

    public static Condition conditional(List<Condition> checkConditions, ConditionType type, TargetType targetType, int check) {
        return conditional(checkConditions, type, List.of(targetType), VariableGameNum.Num(check));
    }

    public static Condition conditional(Condition checkCondition, ConditionType type, List<TargetType> targetType, VariableGameNum check) {
        return new Condition(List.of(checkCondition), type, targetType, check);
    }

    public static Condition conditional(Condition checkConditions, ConditionType type, List<TargetType> targetType, int check) {
        return conditional(checkConditions, type, targetType, VariableGameNum.Num(check));
    }

    public static Condition conditional(Condition checkCondition, ConditionType type, TargetType targetType, VariableGameNum check) {
        return conditional(checkCondition, type, List.of(targetType), check);
    }

    public static Condition conditional(Condition checkCondition, ConditionType type, TargetType targetType, int check) {
        return conditional(checkCondition, type, List.of(targetType), VariableGameNum.Num(check));
    }

    public static Condition TRUE() {
        return of(ConditionType.ALWAYS_MET, TargetType.Self, 0);
    }

    public static Condition FALSE() {
        return of(ConditionType.NOT_MET, TargetType.Self, 0);
    }
}
