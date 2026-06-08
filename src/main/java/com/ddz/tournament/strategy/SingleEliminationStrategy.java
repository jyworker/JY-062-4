package com.ddz.tournament.strategy;

import com.ddz.tournament.model.*;
import java.util.*;
import java.util.stream.Collectors;

public class SingleEliminationStrategy implements PairingStrategy {

    @Override
    public List<Match> generatePairings(Tournament tournament, int roundNumber) {
        List<TournamentPlayer> activePlayers = tournament.getActivePlayers();
        Collections.shuffle(activePlayers);

        List<Match> matches = new ArrayList<>();
        int playersPerMatch = tournament.getConfig().getPlayersPerMatch();
        int totalGameRounds = tournament.getConfig().getRoundsPerMatch();
        int tableNumber = 0;

        for (int i = 0; i < activePlayers.size(); i += playersPerMatch) {
            List<String> tablePlayers = new ArrayList<>();
            for (int j = i; j < Math.min(i + playersPerMatch, activePlayers.size()); j++) {
                tablePlayers.add(activePlayers.get(j).getId());
            }

            if (tablePlayers.size() < 2) {
                TournamentPlayer bye = activePlayers.get(i);
                bye.incrementMatchWins();
                bye.addTournamentScore(3);
                continue;
            }

            tableNumber++;
            Match match = new Match(roundNumber, tableNumber, tablePlayers, totalGameRounds);
            matches.add(match);
        }

        return matches;
    }

    @Override
    public List<String> calculateAdvancements(Tournament tournament, int roundNumber) {
        if (roundNumber < 1 || roundNumber > tournament.getRounds().size()) {
            return Collections.emptyList();
        }

        Round round = tournament.getRounds().get(roundNumber - 1);
        List<String> advancing = new ArrayList<>();

        for (Match match : round.getMatches()) {
            if (match.getResult() == null) continue;

            MatchResult result = match.getResult();
            if (result.isDraw()) {
                int maxScore = result.getPlayerScores().values().stream()
                        .max(Integer::compareTo).orElse(0);
                for (Map.Entry<String, Integer> entry : result.getPlayerScores().entrySet()) {
                    if (entry.getValue() == maxScore) {
                        advancing.add(entry.getKey());
                        break;
                    }
                }
            } else if (result.getWinnerId() != null) {
                advancing.add(result.getWinnerId());
            }

            for (String playerId : match.getPlayerIds()) {
                TournamentPlayer player = tournament.getPlayer(playerId);
                if (player == null) continue;

                int score = result.getPlayerScore(playerId);
                player.addCumulativeGameScore(score);

                if (result.getForfeitedPlayerId() != null && result.getForfeitedPlayerId().equals(playerId)) {
                    player.incrementMatchLosses();
                    player.setEliminated(true);
                } else if (result.getWinnerId() != null && result.getWinnerId().equals(playerId)) {
                    player.incrementMatchWins();
                    player.addTournamentScore(3);
                } else {
                    player.incrementMatchLosses();
                    player.setEliminated(true);
                }
            }
        }

        return advancing;
    }

    @Override
    public boolean isTournamentComplete(Tournament tournament) {
        List<TournamentPlayer> active = tournament.getActivePlayers();
        return active.size() <= 1;
    }
}
