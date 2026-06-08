package com.ddz.tournament.model;

public class TournamentConfig {
    private TournamentType type;
    private int maxPlayers;
    private int playersPerMatch = 3;
    private int roundsPerMatch = 8;
    private int swissRounds = 5;
    private int appealWindowMinutes = 30;
    private int disconnectionTimeoutSeconds = 120;
    private int disconnectionMaxRetries = 2;

    public TournamentConfig() {}

    public TournamentConfig(TournamentType type, int maxPlayers) {
        this.type = type;
        this.maxPlayers = maxPlayers;
    }

    public TournamentType getType() { return type; }
    public void setType(TournamentType type) { this.type = type; }
    public int getMaxPlayers() { return maxPlayers; }
    public void setMaxPlayers(int maxPlayers) { this.maxPlayers = maxPlayers; }
    public int getPlayersPerMatch() { return playersPerMatch; }
    public void setPlayersPerMatch(int playersPerMatch) { this.playersPerMatch = playersPerMatch; }
    public int getRoundsPerMatch() { return roundsPerMatch; }
    public void setRoundsPerMatch(int roundsPerMatch) { this.roundsPerMatch = roundsPerMatch; }
    public int getSwissRounds() { return swissRounds; }
    public void setSwissRounds(int swissRounds) { this.swissRounds = swissRounds; }
    public int getAppealWindowMinutes() { return appealWindowMinutes; }
    public void setAppealWindowMinutes(int appealWindowMinutes) { this.appealWindowMinutes = appealWindowMinutes; }
    public int getDisconnectionTimeoutSeconds() { return disconnectionTimeoutSeconds; }
    public void setDisconnectionTimeoutSeconds(int disconnectionTimeoutSeconds) { this.disconnectionTimeoutSeconds = disconnectionTimeoutSeconds; }
    public int getDisconnectionMaxRetries() { return disconnectionMaxRetries; }
    public void setDisconnectionMaxRetries(int disconnectionMaxRetries) { this.disconnectionMaxRetries = disconnectionMaxRetries; }
}
