package com.ddz.test;

import com.ddz.tournament.server.TournamentServer;

public class TournamentServerLauncher {
    public static void main(String[] args) {
        TournamentServer server = new TournamentServer();
        server.start();
    }
}
