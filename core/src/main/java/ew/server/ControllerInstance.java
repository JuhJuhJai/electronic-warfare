package ew.server;

import ew.engine.resolver.GameChoice;
import ew.engine.resolver.GameChoiceChange;
import ew.playerData.Commander;

import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

/** Class that saves future actions the commander will make. It is Match's only method of communication out, and way to recieve input. */
public class ControllerInstance {
    final Commander commander;
    final Room room;

    public ControllerInstance(Room room, Commander controller) {
        this.commander = controller;
        this.room = room;
    }

    /** Just randomly chooses a GameChoice from the list for now. */
    public GameChoice getChoice(List<GameChoice> availableChoices, SplittableRandom random) {
        return availableChoices.get(random.nextInt(0, availableChoices.size() - 1));
    }

    /** Just randomly chooses a DeliveredGameChoice from the list for now. */
    public GameChoiceChange getEffectChoice(List<GameChoiceChange> availableChoices, SplittableRandom random) {
        return availableChoices.get(random.nextInt(0, availableChoices.size() - 1));
    }

    /** Just returns a random num for now. */
    public int getNum(int min, int max) {
        Random random = new Random((int) (Math.random() * 100));
        return random.nextInt(min, max);
    }
}
