package com.ddz.tournament.model;

import java.util.HashMap;
import java.util.Map;

public class MatchResult {
    private Map<String, Integer> playerScores = new HashMap<>();
    private String winnerId;
    private boolean isDraw;
    private String forfeitedPlayerId;
    private String forfeitReason;
    private boolean disputed;
    private String disputeReason;

    public MatchResult() {}

    public Map<String, Integer> getPlayerScores() { return playerScores; }
    public void setPlayerScores(Map<String, Integer> playerScores) { this.playerScores = playerScores; }
    public void addPlayerScore(String playerId, int score) { this.playerScores.put(playerId, score); }
    public int getPlayerScore(String playerId) { return playerScores.getOrDefault(playerId, 0); }
    public String getWinnerId() { return winnerId; }
    public void setWinnerId(String winnerId) { this.winnerId = winnerId; }
    public boolean isDraw() { return isDraw; }
    public void setDraw(boolean draw) { isDraw = draw; }
    public String getForfeitedPlayerId() { return forfeitedPlayerId; }
    public void setForfeitedPlayerId(String forfeitedPlayerId) { this.forfeitedPlayerId = forfeitedPlayerId; }
    public String getForfeitReason() { return forfeitReason; }
    public void setForfeitReason(String forfeitReason) { this.forfeitReason = forfeitReason; }
    public boolean isDisputed() { return disputed; }
    public void setDisputed(boolean disputed) { this.disputed = disputed; }
    public String getDisputeReason() { return disputeReason; }
    public void setDisputeReason(String disputeReason) { this.disputeReason = disputeReason; }
}
