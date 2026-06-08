package com.ddz.tournament.model;

import cn.hutool.core.util.IdUtil;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class Tournament {
    private String id;
    private String name;
    private TournamentConfig config;
    private TournamentStatus status = TournamentStatus.REGISTERING;
    private Map<String, TournamentPlayer> players = new ConcurrentHashMap<>();
    private List<Round> rounds = new ArrayList<>();
    private int currentRoundNumber = 0;
    private String championId;
    private long createTime;
    private long startTime;
    private long endTime;
    private List<String> archivedData = new ArrayList<>();

    public Tournament() {
        this.id = "T-" + IdUtil.simpleUUID().substring(0, 8);
        this.createTime = System.currentTimeMillis();
    }

    public Tournament(String name, TournamentConfig config) {
        this();
        this.name = name;
        this.config = config;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public TournamentConfig getConfig() { return config; }
    public void setConfig(TournamentConfig config) { this.config = config; }
    public TournamentStatus getStatus() { return status; }
    public void setStatus(TournamentStatus status) { this.status = status; }
    public Map<String, TournamentPlayer> getPlayers() { return players; }
    public void setPlayers(Map<String, TournamentPlayer> players) { this.players = players; }
    public List<Round> getRounds() { return rounds; }
    public void setRounds(List<Round> rounds) { this.rounds = rounds; }
    public int getCurrentRoundNumber() { return currentRoundNumber; }
    public void setCurrentRoundNumber(int currentRoundNumber) { this.currentRoundNumber = currentRoundNumber; }
    public String getChampionId() { return championId; }
    public void setChampionId(String championId) { this.championId = championId; }
    public long getCreateTime() { return createTime; }
    public void setCreateTime(long createTime) { this.createTime = createTime; }
    public long getStartTime() { return startTime; }
    public void setStartTime(long startTime) { this.startTime = startTime; }
    public long getEndTime() { return endTime; }
    public void setEndTime(long endTime) { this.endTime = endTime; }
    public List<String> getArchivedData() { return archivedData; }
    public void setArchivedData(List<String> archivedData) { this.archivedData = archivedData; }

    public void addPlayer(TournamentPlayer player) {
        players.put(player.getId(), player);
    }

    public void removePlayer(String playerId) {
        players.remove(playerId);
    }

    public TournamentPlayer getPlayer(String playerId) {
        return players.get(playerId);
    }

    public List<TournamentPlayer> getActivePlayers() {
        return players.values().stream()
                .filter(p -> !p.isEliminated())
                .collect(Collectors.toList());
    }

    public List<TournamentPlayer> getSortedPlayers() {
        return players.values().stream()
                .sorted(Comparator.comparingInt(TournamentPlayer::getTournamentScore).reversed()
                        .thenComparingInt(TournamentPlayer::getBuchholzScore).reversed()
                        .thenComparingInt(TournamentPlayer::getCumulativeGameScore).reversed())
                .collect(Collectors.toList());
    }

    public Round getCurrentRound() {
        if (currentRoundNumber > 0 && currentRoundNumber <= rounds.size()) {
            return rounds.get(currentRoundNumber - 1);
        }
        return null;
    }

    public void addRound(Round round) {
        rounds.add(round);
    }

    public int getRegisteredPlayerCount() {
        return players.size();
    }

    public boolean canRegister() {
        return status == TournamentStatus.REGISTERING
                && players.size() < config.getMaxPlayers();
    }

    public boolean hasActiveMatches() {
        return rounds.stream()
                .flatMap(r -> r.getMatches().stream())
                .anyMatch(m -> m.getStatus() == MatchStatus.IN_PROGRESS);
    }

    public Map<String, Object> toSummaryMap() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", id);
        map.put("name", name);
        map.put("type", config.getType().name());
        map.put("status", status.name());
        map.put("playerCount", players.size());
        map.put("maxPlayers", config.getMaxPlayers());
        map.put("currentRound", currentRoundNumber);
        if (championId != null) {
            map.put("champion", players.containsKey(championId) ? players.get(championId).getName() : championId);
        }
        return map;
    }
}
