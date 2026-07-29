package ew.engine.resolver;

import ew.playerData.Commander;

import java.util.List;
import java.util.Random;
import java.util.SplittableRandom;

public class ControllerInstance {
    final long controllerID;
    final long commanderID;

    public ControllerInstance(long controllerID, Commander controller) {
        this.controllerID = controllerID;
        this.commanderID = controller.getPlayerID();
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
