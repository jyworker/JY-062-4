package com.ddz.tournament.server;

import com.ddz.common.Message;
import com.ddz.common.MessageType;
import com.ddz.tournament.engine.TournamentArchive;
import com.ddz.tournament.engine.TournamentEngine;
import com.ddz.tournament.model.*;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class TournamentServer {
    private static final int PORT = 12346;
    private static final int MAX_THREADS = 50;

    private final Map<String, TournamentEngine> activeTournaments = new ConcurrentHashMap<>();
    private final TournamentArchive archive;
    private final ExecutorService threadPool;
    private final Map<String, TournamentClientHandler> connectedClients = new ConcurrentHashMap<>();

    public TournamentServer() {
        this.archive = new TournamentArchive("tournament_archives");
        this.threadPool = Executors.newFixedThreadPool(MAX_THREADS);
    }

    public void start() {
        try (ServerSocket serverSocket = new ServerSocket(PORT)) {
            System.out.println("斗地主赛事服务器已启动，在端口 " + PORT + " 上等待连接...");

            while (true) {
                Socket clientSocket = serverSocket.accept();
                System.out.println("新连接: " + clientSocket.getRemoteSocketAddress());
                TournamentClientHandler handler = new TournamentClientHandler(clientSocket, this);
                threadPool.execute(handler);
            }
        } catch (IOException e) {
            System.err.println("赛事服务器启动失败: " + e.getMessage());
        } finally {
            threadPool.shutdown();
        }
    }

    public synchronized String createTournament(String name, TournamentType type, int maxPlayers) {
        TournamentConfig config = new TournamentConfig(type, maxPlayers);
        if (type == TournamentType.SINGLE_ELIMINATION) {
            config.setRoundsPerMatch(8);
        } else {
            config.setSwissRounds(5);
            config.setRoundsPerMatch(6);
        }

        Tournament tournament = new Tournament(name, config);
        TournamentEngine engine = new TournamentEngine(tournament);

        engine.addScoreListener(update -> broadcastToAll(new Message(MessageType.TOURNAMENT_SCORE_UPDATE, update)));

        activeTournaments.put(tournament.getId(), engine);
        broadcastToAll(new Message(MessageType.TOURNAMENT_CREATED, tournament.toSummaryMap()));

        return tournament.getId();
    }

    public boolean joinTournament(String tournamentId, String playerId, String playerName) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;

        boolean joined = engine.registerPlayer(playerId, playerName);
        if (joined) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("tournamentId", tournamentId);
            payload.put("playerId", playerId);
            payload.put("playerName", playerName);
            broadcastToAll(new Message(MessageType.TOURNAMENT_JOINED, payload));
        }
        return joined;
    }

    public boolean leaveTournament(String tournamentId, String playerId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;

        boolean left = engine.unregisterPlayer(playerId);
        if (left) {
            Map<String, Object> payload = new HashMap<>();
            payload.put("tournamentId", tournamentId);
            payload.put("playerId", playerId);
            broadcastToAll(new Message(MessageType.TOURNAMENT_LEFT, payload));
        }
        return left;
    }

    public boolean startTournament(String tournamentId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;

        boolean started = engine.startTournament();
        if (started) {
            notifyMatchAssignments(engine);
        }
        return started;
    }

    private void notifyMatchAssignments(TournamentEngine engine) {
        Tournament tournament = engine.getTournament();
        Map<String, Match> activeMatches = engine.getActiveMatches();

        for (Match match : activeMatches.values()) {
            Map<String, Object> assignment = new HashMap<>();
            assignment.put("tournamentId", tournament.getId());
            assignment.put("matchId", match.getId());
            assignment.put("roundNumber", match.getRoundNumber());
            assignment.put("tableNumber", match.getTableNumber());
            assignment.put("totalGameRounds", match.getTotalGameRounds());
            assignment.put("playerIds", match.getPlayerIds());

            Map<String, String> playerNames = new HashMap<>();
            for (String pid : match.getPlayerIds()) {
                TournamentPlayer p = tournament.getPlayer(pid);
                if (p != null) playerNames.put(pid, p.getName());
            }
            assignment.put("playerNames", playerNames);

            for (String pid : match.getPlayerIds()) {
                TournamentClientHandler client = connectedClients.get(pid);
                if (client != null) {
                    assignment.put("yourId", pid);
                    client.sendMessage(new Message(MessageType.TOURNAMENT_MATCH_ASSIGNMENT, assignment));
                }
            }
        }
    }

    public void startMatch(String tournamentId, String matchId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return;
        engine.startMatch(matchId);
    }

    public void recordGameResult(String tournamentId, String matchId, Map<String, Integer> scores) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return;
        engine.recordGameResult(matchId, scores);
    }

    public void handleDisconnection(String tournamentId, String playerId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return;
        engine.handleDisconnection(playerId);
    }

    public boolean handleReconnect(String tournamentId, String playerId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;
        return engine.handleReconnect(playerId);
    }

    public boolean submitAppeal(String tournamentId, String matchId, String appellantId, String reason) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;
        return engine.submitAppeal(matchId, appellantId, reason);
    }

    public boolean reviewAppeal(String tournamentId, String appealId, String reviewerId, boolean approved, String comment) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return false;
        return engine.reviewAppeal(appealId, reviewerId, approved, comment);
    }

    public List<Map<String, Object>> listTournaments() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (TournamentEngine engine : activeTournaments.values()) {
            list.add(engine.getTournament().toSummaryMap());
        }
        return list;
    }

    public Map<String, Object> getTournamentInfo(String tournamentId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return null;
        return engine.getTournament().toSummaryMap();
    }

    public List<Map<String, Object>> getStandings(String tournamentId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return null;
        return engine.getCurrentStandings();
    }

    public List<Map<String, Object>> listArchives() {
        return archive.listArchives();
    }

    public Map<String, Object> loadArchive(String tournamentId) {
        com.alibaba.fastjson.JSONObject obj = archive.loadArchive(tournamentId);
        return obj != null ? new HashMap<>(obj) : null;
    }

    public void archiveTournament(String tournamentId) {
        TournamentEngine engine = activeTournaments.get(tournamentId);
        if (engine == null) return;
        Tournament tournament = engine.getTournament();
        if (tournament.getStatus() == TournamentStatus.COMPLETED) {
            archive.archiveTournament(tournament);
            tournament.setStatus(TournamentStatus.ARCHIVED);
        }
    }

    public void registerClient(String playerId, TournamentClientHandler handler) {
        connectedClients.put(playerId, handler);
    }

    public void unregisterClient(String playerId) {
        connectedClients.remove(playerId);
    }

    public TournamentClientHandler getClient(String playerId) {
        return connectedClients.get(playerId);
    }

    private void broadcastToAll(Message message) {
        for (TournamentClientHandler client : connectedClients.values()) {
            client.sendMessage(message);
        }
    }

    public TournamentEngine getEngine(String tournamentId) {
        return activeTournaments.get(tournamentId);
    }
}
