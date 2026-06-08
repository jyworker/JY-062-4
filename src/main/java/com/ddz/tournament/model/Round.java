package com.ddz.tournament.model;

import java.util.ArrayList;
import java.util.List;

public class Round {
    private int roundNumber;
    private List<Match> matches = new ArrayList<>();
    private boolean completed;

    public Round() {}

    public Round(int roundNumber) {
        this.roundNumber = roundNumber;
    }

    public int getRoundNumber() { return roundNumber; }
    public void setRoundNumber(int roundNumber) { this.roundNumber = roundNumber; }
    public List<Match> getMatches() { return matches; }
    public void setMatches(List<Match> matches) { this.matches = matches; }
    public void addMatch(Match match) { this.matches.add(match); }
    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }

    public boolean allMatchesFinished() {
        return matches.stream().allMatch(Match::isFinished);
    }

    public long getCompletedMatchCount() {
        return matches.stream().filter(Match::isFinished).count();
    }
}
