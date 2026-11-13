package ew.engine.resolver.log;

import ew.engine.board.LivingObject;
import ew.engine.board.effectInstance.Direction;
import ew.engine.board.state.GameState;

import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

/** Class used to denote every kind of */
public sealed interface ChangeInfo {
    List<Integer> info();

    // --- Terminal Values Info ---
    record FailedUse() implements ChangeInfo {
        private final static List<Integer> failure = List.of(1);
        public List<Integer> info() { return failure; }
    }

    record NotUsed() implements ChangeInfo {
        private final static List<Integer> failure = List.of(2);
        public List<Integer> info() { return failure; }
    }

    record Optional() implements ChangeInfo {
        private final static List<Integer> failure = List.of(3);
        public List<Integer> info() { return failure; }
    }

    record EffectOptional() implements ChangeInfo {
        private final static List<Integer> failure = List.of(4);
        public List<Integer> info() { return failure; }
    }

    // --- Effect Change ---
    record None() implements ChangeInfo {
        public List<Integer> info() { return List.of(); }
    }

    record Arbitrary(List<Integer> nums) implements ChangeInfo {
        public List<Integer> info() { return nums; }
    }

    record Strength(int strength) implements ChangeInfo {
        public List<Integer> info() { return List.of(strength); }
    }

    record NegateEffect(int effectID, int originalID) implements ChangeInfo {
        public List<Integer> info() { return List.of(effectID, originalID); }
    }

    record ReturnToHandInstead(int cardToReturnInstead) implements ChangeInfo {
        public List<Integer> info() { return List.of(-1, -1 ,cardToReturnInstead); }
    }

    record Placement(int zoneID, int baseMaterial, int actualMaterial,
                     int materialIncrease, LivingObjects usedCards) implements ChangeInfo {
        public List<Integer> info() {
            return Stream.of(
                List.of(zoneID, baseMaterial, actualMaterial, materialIncrease),
                usedCards.info()
            ).flatMap(List::stream).toList();
        }
        /// Doesn't try to resolve the targets of the Placement info
        public static Placement fromListNoTargets(List<Integer> info) {
            return new Placement(info.get(0), info.get(1), info.get(2),
                info.get(4), new LivingObjects(List.of()));
        }
        /// Resolves the targetIDs in the placement info.
        public static Placement fromList(GameState state, List<Integer> info) {
            int n = info.get(3);
            return new Placement(info.get(0), info.get(1), info.get(2),
                info.get(4), switch(n) {
                case 0 -> new LivingObjects(List.of());
                case 1 -> new LivingObjects(Collections.singletonList(state.getLivingObject(info.get(5))));
                default -> {
                    final List<Integer> ids = info.subList(5, 5+n);
                    yield new LivingObjects(state.getLivingObjects(e -> ids.contains(e.getInstanceID())));
                }
            });
        }
    }

    /// @param effectID the effectID of the effect this continuous is targeting, -1 when not targeting anything.
    /// @param originalID the originalID of the effect this continuous is targeting, -1 when not targeting anything.
    /// @param additional Any other info the continuous may use than their effect targets
    record ContinuousInfo(int effectID, int originalID, ChangeInfo additional) implements ChangeInfo {
        public List<Integer> info() {
            return Stream.of(
                List.of(effectID, originalID),
                additional.info()
            ).flatMap(List::stream).toList();
        }
        public static ContinuousInfo fromList(List<Integer> info) {
            return new ContinuousInfo(info.get(0), info.get(1), Info.Arbitrary(info));
        }
    }

    record StrengthInDirection(int strength, Direction direction) implements ChangeInfo {
        public List<Integer> info() {
            return List.of(strength, direction.toDeclared());
        }
        public static StrengthInDirection fromList(List<Integer> info) {
            return new StrengthInDirection(info.get(0), Direction.fromDeclared(info.get(1)));
        }
    }

    record LivingObjects(List<LivingObject> objects) implements ChangeInfo {
        public LivingObjects(GameState state, List<Integer> info) {
            this(
                state.getLivingObjects(l -> info.contains(l.getInstanceID()))
            );
        }
        public List<Integer> info() { return objects.stream().map(LivingObject::getInstanceID).toList(); }
    }
}
