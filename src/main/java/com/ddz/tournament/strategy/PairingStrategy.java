package com.ddz.tournament.strategy;

import com.ddz.tournament.model.Match;
import com.ddz.tournament.model.Tournament;
import java.util.List;

public interface PairingStrategy {
    List<Match> generatePairings(Tournament tournament, int roundNumber);
    List<String> calculateAdvancements(Tournament tournament, int roundNumber);
    boolean isTournamentComplete(Tournament tournament);
}
