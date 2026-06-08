package com.ddz.tournament.model;

public class TournamentPlayer {
    private String id;
    private String name;
    private int tournamentScore;
    private int matchWins;
    private int matchLosses;
    private int matchDraws;
    private int cumulativeGameScore;
    private int buchholzScore;
    private boolean eliminated;
    private int seedNumber;
    private boolean connected;

    public TournamentPlayer() {}

    public TournamentPlayer(String id, String name) {
        this.id = id;
        this.name = name;
        this.connected = true;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public int getTournamentScore() { return tournamentScore; }
    public void setTournamentScore(int tournamentScore) { this.tournamentScore = tournamentScore; }
    public void addTournamentScore(int points) { this.tournamentScore += points; }
    public int getMatchWins() { return matchWins; }
    public void setMatchWins(int matchWins) { this.matchWins = matchWins; }
    public void incrementMatchWins() { this.matchWins++; }
    public int getMatchLosses() { return matchLosses; }
    public void setMatchLosses(int matchLosses) { this.matchLosses = matchLosses; }
    public void incrementMatchLosses() { this.matchLosses++; }
    public int getMatchDraws() { return matchDraws; }
    public void setMatchDraws(int matchDraws) { this.matchDraws = matchDraws; }
    public void incrementMatchDraws() { this.matchDraws++; }
    public int getCumulativeGameScore() { return cumulativeGameScore; }
    public void setCumulativeGameScore(int cumulativeGameScore) { this.cumulativeGameScore = cumulativeGameScore; }
    public void addCumulativeGameScore(int score) { this.cumulativeGameScore += score; }
    public int getBuchholzScore() { return buchholzScore; }
    public void setBuchholzScore(int buchholzScore) { this.buchholzScore = buchholzScore; }
    public boolean isEliminated() { return eliminated; }
    public void setEliminated(boolean eliminated) { this.eliminated = eliminated; }
    public int getSeedNumber() { return seedNumber; }
    public void setSeedNumber(int seedNumber) { this.seedNumber = seedNumber; }
    public boolean isConnected() { return connected; }
    public void setConnected(boolean connected) { this.connected = connected; }

    public double getWinRate() {
        int total = matchWins + matchLosses + matchDraws;
        return total == 0 ? 0.0 : (double) matchWins / total;
    }
}
