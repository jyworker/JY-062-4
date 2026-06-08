package com.ddz.tournament.model;

import cn.hutool.core.util.IdUtil;
import java.util.ArrayList;
import java.util.List;

public class Match {
    private String id;
    private int roundNumber;
    private int tableNumber;
    private List<String> playerIds = new ArrayList<>();
    private MatchStatus status = MatchStatus.PENDING;
    private MatchResult result;
    private int currentGameRound;
    private int totalGameRounds;
    private List<String> gameResults = new ArrayList<>();
    private long startTime;
    private long endTime;
    private int disconnectionCount;

    public Match() {
        this.id = IdUtil.simpleUUID().substring(0, 10);
    }

    public Match(int roundNumber, int tableNumber, List<String> playerIds, int totalGameRounds) {
        this.id = IdUtil.simpleUUID().substring(0, 10);
        this.roundNumber = roundNumber;
        this.tableNumber = tableNumber;
        this.playerIds = new ArrayList<>(playerIds);
        this.totalGameRounds = totalGameRounds;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }
    public int getTableNumber() { return tableNumber; }
    public void setTableNumber(int tableNumber) { this.tableNumber = tableNumber; }
    public List<String> getPlayerIds() { return playerIds; }
    public void setPlayerIds(List<String> playerIds) { this.playerIds = playerIds; }
    public void addPlayer(String playerId) { this.playerIds.add(playerId); }
    public MatchStatus getStatus() { return status; }
    public void setStatus(MatchStatus status) { this.status = status; }
    public MatchResult getResult() { return result; }
    public void setResult(MatchResult result) { this.result = result; }
    public int getCurrentGameRound() { return currentGameRound; }
    public void setCurrentGameRound(int currentGameRound) { this.currentGameRound = currentGameRound; }
    public int getTotalGameRounds() { return totalGameRounds; }
    public void setTotalGameRounds(int totalGameRounds) { this.totalGameRounds = totalGameRounds; }
    public List<String> getGameResults() { return gameResults; }
    public void setGameResults(List<String> gameResults) { this.gameResults = gameResults; }
    public void addGameResult(String resultJson) { this.gameResults.add(resultJson); }
    public long getStartTime() { return startTime; }
    public void setStartTime(long startTime) { this.startTime = startTime; }
    public long getEndTime() { return endTime; }
    public void setEndTime(long endTime) { this.endTime = endTime; }
    public int getDisconnectionCount() { return disconnectionCount; }
    public void setDisconnectionCount(int disconnectionCount) { this.disconnectionCount = disconnectionCount; }
    public void incrementDisconnectionCount() { this.disconnectionCount++; }

    public boolean isFinished() {
        return status == MatchStatus.COMPLETED || status == MatchStatus.FORFEITED;
    }

    public long getDuration() {
        if (startTime == 0) return 0;
        long end = endTime > 0 ? endTime : System.currentTimeMillis();
        return end - startTime;
    }
}
