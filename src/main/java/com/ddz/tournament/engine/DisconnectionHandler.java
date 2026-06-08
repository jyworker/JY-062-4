package com.ddz.tournament.engine;

import com.ddz.tournament.model.Match;
import com.ddz.tournament.model.TournamentConfig;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class DisconnectionHandler {
    private final int timeoutSeconds;
    private final int maxRetries;
    private final Map<String, DisconnectionRecord> disconnectionRecords = new ConcurrentHashMap<>();

    public enum DisconnectionAction {
        WAIT_FOR_RECONNECT,
        FORFEIT_CURRENT_GAME,
        FORFEIT_MATCH
    }

    private static class DisconnectionRecord {
        String playerId;
        String matchId;
        long disconnectTime;
        int retryCount;
        boolean waitingReconnect;

        DisconnectionRecord(String playerId, String matchId) {
            this.playerId = playerId;
            this.matchId = matchId;
            this.disconnectTime = System.currentTimeMillis();
            this.retryCount = 0;
            this.waitingReconnect = true;
        }
    }

    public DisconnectionHandler(TournamentConfig config) {
        this.timeoutSeconds = config.getDisconnectionTimeoutSeconds();
        this.maxRetries = config.getDisconnectionMaxRetries();
    }

    public DisconnectionAction handleDisconnection(String playerId, Match match) {
        DisconnectionRecord record = disconnectionRecords.get(playerId);
        if (record == null) {
            record = new DisconnectionRecord(playerId, match.getId());
            disconnectionRecords.put(playerId, record);
            return DisconnectionAction.WAIT_FOR_RECONNECT;
        }

        long elapsed = (System.currentTimeMillis() - record.disconnectTime) / 1000;
        record.retryCount++;

        if (record.retryCount >= maxRetries) {
            disconnectionRecords.remove(playerId);
            return DisconnectionAction.FORFEIT_MATCH;
        }

        if (elapsed > timeoutSeconds) {
            disconnectionRecords.remove(playerId);
            return DisconnectionAction.FORFEIT_MATCH;
        }

        record.disconnectTime = System.currentTimeMillis();
        return DisconnectionAction.WAIT_FOR_RECONNECT;
    }

    public boolean handleReconnect(String playerId, Match match) {
        DisconnectionRecord record = disconnectionRecords.get(playerId);
        if (record == null) return true;

        if (record.matchId.equals(match.getId())) {
            disconnectionRecords.remove(playerId);
            return true;
        }

        return false;
    }

    public long getRemainingReconnectTime(String playerId) {
        DisconnectionRecord record = disconnectionRecords.get(playerId);
        if (record == null) return 0;

        long elapsed = (System.currentTimeMillis() - record.disconnectTime) / 1000;
        long remaining = timeoutSeconds - elapsed;
        return Math.max(0, remaining);
    }

    public int getRetryCount(String playerId) {
        DisconnectionRecord record = disconnectionRecords.get(playerId);
        return record != null ? record.retryCount : 0;
    }

    public boolean isWaitingReconnect(String playerId) {
        DisconnectionRecord record = disconnectionRecords.get(playerId);
        return record != null && record.waitingReconnect;
    }

    public void clearRecord(String playerId) {
        disconnectionRecords.remove(playerId);
    }
}
