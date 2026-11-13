package ew.server;

import ew.engine.resolver.log.GameChoice;
import ew.engine.resolver.log.GameChoiceChange;
import ew.playerData.Commander;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

public class RandomControllerInstance extends ControllerInstance {
    final RandomGenerator random;

    public RandomControllerInstance(Room room, Commander controller, RandomGenerator random) {
        super(room, controller);
        this.random = random;
    }

    public GameChoice addChoice(List<GameChoice> availableChoices) {
        return availableChoices.get(random.nextInt(0, availableChoices.size() - 1));
    }

    public List<GameChoiceChange> addChangeChoice(List<List<GameChoiceChange>> availableChoices) {
        List<GameChoiceChange> choices = new ArrayList<>();
        for (List<GameChoiceChange> availableChoice : availableChoices) {
            choices.add(availableChoice.get(random.nextInt(0, availableChoice.size() - 1)));
        }
        return choices;
    }

    public int addNumChoice(List<Integer> numbers) {
        return numbers.get(random.nextInt(0, numbers.size() -1));
    }
}
