package ew.server;

import ew.playerData.Commander;

import java.util.List;

public record GameResult(List<Commander> commandersInGame, List<GameResultType> commanderResult) {}
