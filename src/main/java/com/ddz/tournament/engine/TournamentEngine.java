package com.ddz.tournament.engine;

import com.ddz.tournament.model.*;
import com.ddz.tournament.strategy.PairingStrategy;
import com.ddz.tournament.strategy.SingleEliminationStrategy;
import com.ddz.tournament.strategy.SwissRoundStrategy;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

public class TournamentEngine {
    private final Tournament tournament;
    private final PairingStrategy pairingStrategy;
    private final DisconnectionHandler disconnectionHandler;
    private final AppealManager appealManager;
    private final List<Consumer<Map<String, Object>>> scoreListeners = new CopyOnWriteArrayList<>();
    private final Map<String, Match> activeMatches = new ConcurrentHashMap<>();
    private final Map<String, String> playerMatchMap = new ConcurrentHashMap<>();

    public TournamentEngine(Tournament tournament) {
        this.tournament = tournament;
        this.pairingStrategy = createStrategy(tournament.getConfig().getType());
        this.disconnectionHandler = new DisconnectionHandler(tournament.getConfig());
        this.appealManager = new AppealManager(tournament.getConfig().getAppealWindowMinutes());
    }

    private PairingStrategy createStrategy(TournamentType type) {
        switch (type) {
            case SINGLE_ELIMINATION:
                return new SingleEliminationStrategy();
            case SWISS_ROUND:
                return new SwissRoundStrategy();
            default:
                throw new IllegalArgumentException("Unknown tournament type: " + type);
        }
    }

    public boolean registerPlayer(String playerId, String playerName) {
        if (!tournament.canRegister()) return false;
        if (tournament.getPlayers().containsKey(playerId)) return false;

        TournamentPlayer player = new TournamentPlayer(playerId, playerName);
        player.setSeedNumber(tournament.getRegisteredPlayerCount() + 1);
        tournament.addPlayer(player);

        broadcastScoreUpdate("PLAYER_REGISTERED", playerId);
        return true;
    }

    public boolean unregisterPlayer(String playerId) {
        if (tournament.getStatus() != TournamentStatus.REGISTERING) return false;
        tournament.removePlayer(playerId);
        broadcastScoreUpdate("PLAYER_UNREGISTERED", playerId);
        return true;
    }

    public synchronized boolean startTournament() {
        if (tournament.getStatus() != TournamentStatus.REGISTERING) return false;
        int activeCount = tournament.getActivePlayers().size();
        if (activeCount < tournament.getConfig().getPlayersPerMatch()) return false;

        tournament.setStatus(TournamentStatus.IN_PROGRESS);
        tournament.setStartTime(System.currentTimeMillis());
        tournament.setCurrentRoundNumber(1);

        Round firstRound = new Round(1);
        List<Match> pairings = pairingStrategy.generatePairings(tournament, 1);
        pairings.forEach(firstRound::addMatch);
        tournament.addRound(firstRound);

        for (Match match : firstRound.getMatches()) {
            match.setStatus(MatchStatus.PENDING);
            activeMatches.put(match.getId(), match);
            for (String pid : match.getPlayerIds()) {
                playerMatchMap.put(pid, match.getId());
            }
        }

        broadcastScoreUpdate("TOURNAMENT_STARTED", null);
        return true;
    }

    public synchronized boolean startMatch(String matchId) {
        Match match = activeMatches.get(matchId);
        if (match == null || match.getStatus() != MatchStatus.PENDING) return false;

        match.setStatus(MatchStatus.IN_PROGRESS);
        match.setStartTime(System.currentTimeMillis());
        match.setCurrentGameRound(1);

        broadcastScoreUpdate("MATCH_STARTED", matchId);
        return true;
    }

    public synchronized void recordGameResult(String matchId, Map<String, Integer> gameScores) {
        Match match = activeMatches.get(matchId);
        if (match == null || match.getStatus() != MatchStatus.IN_PROGRESS) return;

        match.addGameResult(com.alibaba.fastjson.JSON.toJSONString(gameScores));
        match.setCurrentGameRound(match.getCurrentGameRound() + 1);

        for (Map.Entry<String, Integer> entry : gameScores.entrySet()) {
            TournamentPlayer player = tournament.getPlayer(entry.getKey());
            if (player != null) {
                player.addCumulativeGameScore(entry.getValue());
            }
        }

        if (match.getCurrentGameRound() > match.getTotalGameRounds()) {
            finalizeMatch(matchId);
        } else {
            broadcastScoreUpdate("GAME_RESULT", matchId);
        }
    }

    private void finalizeMatch(String matchId) {
        Match match = activeMatches.get(matchId);
        if (match == null) return;

        Map<String, Integer> totalScores = calculateMatchTotalScores(match);
        MatchResult result = new MatchResult();
        result.setPlayerScores(totalScores);

        String winnerId = determineWinner(totalScores);
        if (winnerId == null) {
            result.setDraw(true);
        } else {
            result.setWinnerId(winnerId);
        }

        match.setResult(result);
        match.setStatus(MatchStatus.COMPLETED);
        match.setEndTime(System.currentTimeMillis());

        for (String pid : match.getPlayerIds()) {
            playerMatchMap.remove(pid);
        }

        pairingStrategy.calculateAdvancements(tournament, tournament.getCurrentRoundNumber());

        Round currentRound = tournament.getCurrentRound();
        if (currentRound != null && currentRound.allMatchesFinished()) {
            currentRound.setCompleted(true);
            checkAndAdvanceRound();
        }

        broadcastScoreUpdate("MATCH_COMPLETED", matchId);
    }

    private Map<String, Integer> calculateMatchTotalScores(Match match) {
        Map<String, Integer> totals = new HashMap<>();
        for (String pid : match.getPlayerIds()) {
            totals.put(pid, 0);
        }
        for (String resultJson : match.getGameResults()) {
            Map<String, Integer> gameScores = com.alibaba.fastjson.JSON.parseObject(resultJson,
                    new com.alibaba.fastjson.TypeReference<Map<String, Integer>>() {});
            for (Map.Entry<String, Integer> entry : gameScores.entrySet()) {
                totals.merge(entry.getKey(), entry.getValue(), Integer::sum);
            }
        }
        return totals;
    }

    private String determineWinner(Map<String, Integer> scores) {
        if (scores.isEmpty()) return null;
        int maxScore = Collections.max(scores.values());
        List<String> topPlayers = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : scores.entrySet()) {
            if (entry.getValue() == maxScore) {
                topPlayers.add(entry.getKey());
            }
        }
        if (topPlayers.size() == 1) return topPlayers.get(0);

        Random rand = new Random();
        return topPlayers.get(rand.nextInt(topPlayers.size()));
    }

    private synchronized void checkAndAdvanceRound() {
        if (pairingStrategy.isTournamentComplete(tournament)) {
            completeTournament();
            return;
        }

        int nextRoundNumber = tournament.getCurrentRoundNumber() + 1;
        tournament.setCurrentRoundNumber(nextRoundNumber);

        Round nextRound = new Round(nextRoundNumber);
        List<Match> pairings = pairingStrategy.generatePairings(tournament, nextRoundNumber);
        pairings.forEach(nextRound::addMatch);
        tournament.addRound(nextRound);

        for (Match match : nextRound.getMatches()) {
            match.setStatus(MatchStatus.PENDING);
            activeMatches.put(match.getId(), match);
            for (String pid : match.getPlayerIds()) {
                playerMatchMap.put(pid, match.getId());
            }
        }

        broadcastScoreUpdate("NEW_ROUND", String.valueOf(nextRoundNumber));
    }

    private void completeTournament() {
        tournament.setStatus(TournamentStatus.COMPLETED);
        tournament.setEndTime(System.currentTimeMillis());

        List<TournamentPlayer> sorted = tournament.getSortedPlayers();
        if (!sorted.isEmpty()) {
            tournament.setChampionId(sorted.get(0).getId());
        }

        activeMatches.clear();
        playerMatchMap.clear();
        broadcastScoreUpdate("TOURNAMENT_COMPLETED", tournament.getChampionId());
    }

    public void handleDisconnection(String playerId) {
        String matchId = playerMatchMap.get(playerId);
        if (matchId == null) return;

        Match match = activeMatches.get(matchId);
        if (match == null || match.getStatus() != MatchStatus.IN_PROGRESS) return;

        DisconnectionHandler.DisconnectionAction action = disconnectionHandler.handleDisconnection(playerId, match);

        switch (action) {
            case WAIT_FOR_RECONNECT:
                broadcastScoreUpdate("PLAYER_DISCONNECTED_WAITING", playerId);
                break;
            case FORFEIT_CURRENT_GAME:
                broadcastScoreUpdate("PLAYER_DISCONNECTED_FORFEIT_GAME", playerId);
                break;
            case FORFEIT_MATCH:
                forfeitMatch(matchId, playerId, "超过重连时限");
                break;
        }
    }

    public boolean handleReconnect(String playerId) {
        String matchId = playerMatchMap.get(playerId);
        if (matchId == null) return false;

        Match match = activeMatches.get(matchId);
        if (match == null) return false;

        boolean reconnected = disconnectionHandler.handleReconnect(playerId, match);
        if (reconnected) {
            TournamentPlayer player = tournament.getPlayer(playerId);
            if (player != null) {
                player.setConnected(true);
            }
            broadcastScoreUpdate("PLAYER_RECONNECTED", playerId);
        }
        return reconnected;
    }

    private void forfeitMatch(String matchId, String forfeitedPlayerId, String reason) {
        Match match = activeMatches.get(matchId);
        if (match == null) return;

        MatchResult result = new MatchResult();
        result.setForfeitedPlayerId(forfeitedPlayerId);
        result.setForfeitReason(reason);

        Map<String, Integer> scores = calculateMatchTotalScores(match);
        for (String pid : match.getPlayerIds()) {
            if (pid.equals(forfeitedPlayerId)) {
                scores.put(pid, scores.getOrDefault(pid, 0) - 10);
            } else {
                scores.put(pid, scores.getOrDefault(pid, 0) + 10);
            }
        }
        result.setPlayerScores(scores);

        String winnerId = match.getPlayerIds().stream()
                .filter(pid -> !pid.equals(forfeitedPlayerId))
                .findFirst().orElse(null);
        result.setWinnerId(winnerId);

        match.setResult(result);
        match.setStatus(MatchStatus.FORFEITED);
        match.setEndTime(System.currentTimeMillis());
        match.incrementDisconnectionCount();

        for (String pid : match.getPlayerIds()) {
            playerMatchMap.remove(pid);
        }

        TournamentPlayer forfeitPlayer = tournament.getPlayer(forfeitedPlayerId);
        if (forfeitPlayer != null) {
            forfeitPlayer.setConnected(false);
        }

        pairingStrategy.calculateAdvancements(tournament, tournament.getCurrentRoundNumber());

        Round currentRound = tournament.getCurrentRound();
        if (currentRound != null && currentRound.allMatchesFinished()) {
            currentRound.setCompleted(true);
            checkAndAdvanceRound();
        }

        broadcastScoreUpdate("MATCH_FORFEITED", matchId);
    }

    public boolean submitAppeal(String matchId, String appellantId, String reason) {
        Match match = null;
        for (Round round : tournament.getRounds()) {
            for (Match m : round.getMatches()) {
                if (m.getId().equals(matchId)) {
                    match = m;
                    break;
                }
            }
            if (match != null) break;
        }

        if (match == null) return false;
        if (!match.getPlayerIds().contains(appellantId)) return false;
        if (match.getResult() == null || !match.getResult().isDisputed()) {
            if (match.getResult() != null) {
                match.getResult().setDisputed(true);
                match.setStatus(MatchStatus.DISPUTED);
            }
        }

        return appealManager.submitAppeal(matchId, appellantId, reason);
    }

    public boolean reviewAppeal(String appealId, String reviewerId, boolean approved, String comment) {
        Appeal appeal = appealManager.getAppeal(appealId);
        if (appeal == null) return false;

        boolean reviewed = appealManager.reviewAppeal(appealId, reviewerId, approved, comment);
        if (reviewed && approved) {
            Match match = findMatchById(appeal.getMatchId());
            if (match != null) {
                match.setStatus(MatchStatus.PENDING);
                match.setResult(null);
                match.setEndTime(0);
                activeMatches.put(match.getId(), match);
                for (String pid : match.getPlayerIds()) {
                    playerMatchMap.put(pid, match.getId());
                }
                broadcastScoreUpdate("APPEAL_APPROVED_REMATCH", appeal.getMatchId());
            }
        } else if (reviewed) {
            Match match = findMatchById(appeal.getMatchId());
            if (match != null && match.getStatus() == MatchStatus.DISPUTED) {
                if (match.getResult() != null) {
                    match.setStatus(MatchStatus.COMPLETED);
                    broadcastScoreUpdate("APPEAL_REJECTED", appeal.getMatchId());
                }
            }
        }

        return reviewed;
    }

    private Match findMatchById(String matchId) {
        for (Round round : tournament.getRounds()) {
            for (Match match : round.getMatches()) {
                if (match.getId().equals(matchId)) return match;
            }
        }
        return null;
    }

    public void addScoreListener(Consumer<Map<String, Object>> listener) {
        scoreListeners.add(listener);
    }

    private void broadcastScoreUpdate(String event, String targetId) {
        Map<String, Object> update = new LinkedHashMap<>();
        update.put("event", event);
        update.put("tournamentId", tournament.getId());
        update.put("targetId", targetId);
        update.put("timestamp", System.currentTimeMillis());
        update.put("standings", getCurrentStandings());

        for (Consumer<Map<String, Object>> listener : scoreListeners) {
            try {
                listener.accept(update);
            } catch (Exception e) {
                System.err.println("推送比分更新失败: " + e.getMessage());
            }
        }
    }

    public List<Map<String, Object>> getCurrentStandings() {
        List<TournamentPlayer> sorted = tournament.getSortedPlayers();
        List<Map<String, Object>> standings = new ArrayList<>();
        int rank = 1;
        for (TournamentPlayer p : sorted) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("rank", rank++);
            entry.put("id", p.getId());
            entry.put("name", p.getName());
            entry.put("score", p.getTournamentScore());
            entry.put("wins", p.getMatchWins());
            entry.put("losses", p.getMatchLosses());
            entry.put("draws", p.getMatchDraws());
            entry.put("gameScore", p.getCumulativeGameScore());
            entry.put("buchholz", p.getBuchholzScore());
            entry.put("eliminated", p.isEliminated());
            standings.add(entry);
        }
        return standings;
    }

    public Match getMatchForPlayer(String playerId) {
        String matchId = playerMatchMap.get(playerId);
        return matchId != null ? activeMatches.get(matchId) : null;
    }

    public Map<String, Match> getActiveMatches() { return activeMatches; }

    public Tournament getTournament() { return tournament; }

    public AppealManager getAppealManager() { return appealManager; }

    public DisconnectionHandler getDisconnectionHandler() { return disconnectionHandler; }
}
