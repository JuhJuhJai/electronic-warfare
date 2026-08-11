package ew.server;

import ew.playerData.Commander;

import java.util.List;

public record GameResult(Commander commandersInGame, GameResultType commanderResult) {}
