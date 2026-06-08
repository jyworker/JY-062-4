package com.ddz.tournament.strategy;

import com.ddz.tournament.model.*;
import java.util.*;
import java.util.stream.Collectors;

public class SwissRoundStrategy implements PairingStrategy {
    private static final int WIN_POINTS = 3;
    private static final int DRAW_POINTS = 1;
    private static final int LOSS_POINTS = 0;

    @Override
    public List<Match> generatePairings(Tournament tournament, int roundNumber) {
        List<TournamentPlayer> activePlayers = tournament.getActivePlayers();
        int playersPerMatch = tournament.getConfig().getPlayersPerMatch();
        int totalGameRounds = tournament.getConfig().getRoundsPerMatch();

        List<TournamentPlayer> sorted = activePlayers.stream()
                .sorted(Comparator.comparingInt(TournamentPlayer::getTournamentScore).reversed()
                        .thenComparingInt(TournamentPlayer::getBuchholzScore).reversed()
                        .thenComparingInt(TournamentPlayer::getCumulativeGameScore).reversed())
                .collect(Collectors.toList());

        if (roundNumber > 1) {
            sorted = avoidRepeatPairings(sorted, tournament, roundNumber);
        }

        List<Match> matches = new ArrayList<>();
        int tableNumber = 0;

        for (int i = 0; i < sorted.size(); i += playersPerMatch) {
            List<String> tablePlayers = new ArrayList<>();
            for (int j = i; j < Math.min(i + playersPerMatch, sorted.size()); j++) {
                tablePlayers.add(sorted.get(j).getId());
            }

            if (tablePlayers.size() < 2) {
                int lastTableIdx = matches.size() - 1;
                if (lastTableIdx >= 0) {
                    matches.get(lastTableIdx).addPlayer(sorted.get(i).getId());
                }
                continue;
            }

            tableNumber++;
            Match match = new Match(roundNumber, tableNumber, tablePlayers, totalGameRounds);
            matches.add(match);
        }

        return matches;
    }

    private List<TournamentPlayer> avoidRepeatPairings(List<TournamentPlayer> sorted, Tournament tournament, int roundNumber) {
        Map<String, Set<String>> previousOpponents = buildPreviousOpponentsMap(tournament);
        List<TournamentPlayer> result = new ArrayList<>(sorted);
        int playersPerMatch = tournament.getConfig().getPlayersPerMatch();

        for (int i = 0; i < result.size(); i += playersPerMatch) {
            int endIdx = Math.min(i + playersPerMatch, result.size());
            List<TournamentPlayer> table = new ArrayList<>(result.subList(i, endIdx));

            if (table.size() < playersPerMatch) continue;

            boolean hasRepeat = false;
            for (int a = 0; a < table.size() && !hasRepeat; a++) {
                for (int b = a + 1; b < table.size(); b++) {
                    String idA = table.get(a).getId();
                    String idB = table.get(b).getId();
                    if (previousOpponents.getOrDefault(idA, Collections.emptySet()).contains(idB)) {
                        hasRepeat = true;
                        break;
                    }
                }
            }

            if (hasRepeat && endIdx < result.size()) {
                TournamentPlayer temp = result.get(i + playersPerMatch - 1);
                result.set(i + playersPerMatch - 1, result.get(endIdx));
                result.set(endIdx, temp);
            }
        }

        return result;
    }

    private Map<String, Set<String>> buildPreviousOpponentsMap(Tournament tournament) {
        Map<String, Set<String>> opponentsMap = new HashMap<>();
        for (Round round : tournament.getRounds()) {
            for (Match match : round.getMatches()) {
                List<String> pids = match.getPlayerIds();
                for (String pid : pids) {
                    Set<String> opponents = opponentsMap.computeIfAbsent(pid, k -> new HashSet<>());
                    for (String other : pids) {
                        if (!other.equals(pid)) {
                            opponents.add(other);
                        }
                    }
                }
            }
        }
        return opponentsMap;
    }

    @Override
    public List<String> calculateAdvancements(Tournament tournament, int roundNumber) {
        if (roundNumber < 1 || roundNumber > tournament.getRounds().size()) {
            return Collections.emptyList();
        }

        Round round = tournament.getRounds().get(roundNumber - 1);

        for (Match match : round.getMatches()) {
            if (match.getResult() == null) continue;

            MatchResult result = match.getResult();
            for (String playerId : match.getPlayerIds()) {
                TournamentPlayer player = tournament.getPlayer(playerId);
                if (player == null) continue;

                int gameScore = result.getPlayerScore(playerId);
                player.addCumulativeGameScore(gameScore);

                if (result.getForfeitedPlayerId() != null && result.getForfeitedPlayerId().equals(playerId)) {
                    player.incrementMatchLosses();
                    player.addTournamentScore(LOSS_POINTS);
                } else if (result.getWinnerId() != null && result.getWinnerId().equals(playerId)) {
                    player.incrementMatchWins();
                    player.addTournamentScore(WIN_POINTS);
                } else if (result.isDraw()) {
                    player.incrementMatchDraws();
                    player.addTournamentScore(DRAW_POINTS);
                } else {
                    player.incrementMatchLosses();
                    player.addTournamentScore(LOSS_POINTS);
                }
            }
        }

        updateBuchholzScores(tournament);

        return tournament.getActivePlayers().stream()
                .map(TournamentPlayer::getId)
                .collect(Collectors.toList());
    }

    private void updateBuchholzScores(Tournament tournament) {
        Map<String, Set<String>> opponentsMap = buildPreviousOpponentsMap(tournament);
        for (TournamentPlayer player : tournament.getActivePlayers()) {
            int buchholz = opponentsMap.getOrDefault(player.getId(), Collections.emptySet()).stream()
                    .mapToInt(oppId -> {
                        TournamentPlayer opp = tournament.getPlayer(oppId);
                        return opp != null ? opp.getTournamentScore() : 0;
                    })
                    .sum();
            player.setBuchholzScore(buchholz);
        }
    }

    @Override
    public boolean isTournamentComplete(Tournament tournament) {
        return tournament.getCurrentRoundNumber() >= tournament.getConfig().getSwissRounds();
    }
}
