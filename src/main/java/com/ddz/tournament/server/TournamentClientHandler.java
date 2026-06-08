package com.ddz.tournament.server;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.ddz.common.Message;
import com.ddz.common.MessageType;
import com.ddz.tournament.model.TournamentType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class TournamentClientHandler implements Runnable {
    private final Socket socket;
    private final TournamentServer server;
    private PrintWriter out;
    private BufferedReader in;
    private String playerId;
    private String playerName;
    private String currentTournamentId;

    public TournamentClientHandler(Socket socket, TournamentServer server) {
        this.socket = socket;
        this.server = server;
    }

    @Override
    public void run() {
        try {
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            String registrationLine = in.readLine();
            if (registrationLine == null) return;

            Message regMsg = Message.fromJson(registrationLine);
            if (regMsg.getType() == MessageType.REGISTER) {
                this.playerName = regMsg.a(String.class);
                this.playerId = "P-" + System.currentTimeMillis() % 10000 + "-" + (int)(Math.random() * 1000);
                server.registerClient(playerId, this);

                Map<String, Object> payload = new HashMap<>();
                payload.put("playerId", playerId);
                payload.put("playerName", playerName);
                sendMessage(new Message(MessageType.REGISTER_SUCCESS, payload));
            } else {
                socket.close();
                return;
            }

            String line;
            while ((line = in.readLine()) != null) {
                Message msg = Message.fromJson(line);
                handleMessage(msg);
            }
        } catch (IOException e) {
            System.out.println("客户端 " + playerName + "(" + playerId + ") 连接异常: " + e.getMessage());
        } finally {
            if (playerId != null) {
                server.unregisterClient(playerId);
                if (currentTournamentId != null) {
                    server.handleDisconnection(currentTournamentId, playerId);
                }
            }
            try {
                if (socket != null && !socket.isClosed()) socket.close();
            } catch (IOException e) {
                e.printStackTrace();
            }
        }
    }

    private void handleMessage(Message msg) {
        if (playerId == null) return;

        try {
            switch (msg.getType()) {
                case TOURNAMENT_CREATE:
                    handleCreateTournament(msg);
                    break;
                case TOURNAMENT_JOIN:
                    handleJoinTournament(msg);
                    break;
                case TOURNAMENT_LEAVE:
                    handleLeaveTournament(msg);
                    break;
                case TOURNAMENT_START:
                    handleStartTournament(msg);
                    break;
                case TOURNAMENT_LIST:
                    handleListTournaments();
                    break;
                case TOURNAMENT_INFO:
                    handleTournamentInfo(msg);
                    break;
                case TOURNAMENT_STANDINGS:
                    handleStandings(msg);
                    break;
                case TOURNAMENT_APPEAL:
                    handleAppeal(msg);
                    break;
                case TOURNAMENT_APPEAL_REVIEW:
                    handleAppealReview(msg);
                    break;
                case TOURNAMENT_ARCHIVE_LIST:
                    handleArchiveList();
                    break;
                case TOURNAMENT_ARCHIVE_LOAD:
                    handleArchiveLoad(msg);
                    break;
                case READY:
                    handleReady();
                    break;
                default:
                    break;
            }
        } catch (Exception e) {
            Map<String, Object> errPayload = new HashMap<>();
            errPayload.put("error", e.getMessage());
            errPayload.put("originalType", msg.getType().name());
            sendMessage(new Message(MessageType.PROMPT, "处理消息失败: " + e.getMessage()));
        }
    }

    private void handleCreateTournament(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String name = content.getString("name");
        String typeStr = content.getString("type");
        int maxPlayers = content.getIntValue("maxPlayers");

        TournamentType type = TournamentType.valueOf(typeStr);
        String tournamentId = server.createTournament(name, type, maxPlayers);

        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", tournamentId);
        payload.put("name", name);
        payload.put("type", typeStr);
        sendMessage(new Message(MessageType.TOURNAMENT_CREATED, payload));
    }

    private void handleJoinTournament(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        boolean joined = server.joinTournament(tournamentId, playerId, playerName);
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", tournamentId);
        payload.put("success", joined);
        payload.put("playerId", playerId);
        if (joined) {
            currentTournamentId = tournamentId;
        }
        sendMessage(new Message(MessageType.TOURNAMENT_JOINED, payload));
    }

    private void handleLeaveTournament(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        boolean left = server.leaveTournament(tournamentId, playerId);
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", tournamentId);
        payload.put("success", left);
        if (left) {
            currentTournamentId = null;
        }
        sendMessage(new Message(MessageType.TOURNAMENT_LEFT, payload));
    }

    private void handleStartTournament(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        boolean started = server.startTournament(tournamentId);
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", tournamentId);
        payload.put("success", started);
        sendMessage(new Message(MessageType.TOURNAMENT_STARTED, payload));
    }

    private void handleListTournaments() {
        List<Map<String, Object>> tournaments = server.listTournaments();
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournaments", tournaments);
        sendMessage(new Message(MessageType.TOURNAMENT_LIST_RESPONSE, payload));
    }

    private void handleTournamentInfo(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        Map<String, Object> info = server.getTournamentInfo(tournamentId);
        if (info != null) {
            info.put("tournamentId", tournamentId);
        }
        sendMessage(new Message(MessageType.TOURNAMENT_INFO_RESPONSE, info != null ? info : new HashMap<>()));
    }

    private void handleStandings(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        List<Map<String, Object>> standings = server.getStandings(tournamentId);
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", tournamentId);
        payload.put("standings", standings);
        sendMessage(new Message(MessageType.TOURNAMENT_STANDINGS_RESPONSE, payload));
    }

    private void handleAppeal(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");
        String matchId = content.getString("matchId");
        String reason = content.getString("reason");

        boolean submitted = server.submitAppeal(tournamentId, matchId, playerId, reason);
        Map<String, Object> payload = new HashMap<>();
        payload.put("success", submitted);
        payload.put("matchId", matchId);
        payload.put("appellantId", playerId);
        sendMessage(new Message(MessageType.TOURNAMENT_APPEAL_RESPONSE, payload));
    }

    private void handleAppealReview(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");
        String appealId = content.getString("appealId");
        boolean approved = content.getBooleanValue("approved");
        String comment = content.getString("comment");

        boolean reviewed = server.reviewAppeal(tournamentId, appealId, playerId, approved, comment);
        Map<String, Object> payload = new HashMap<>();
        payload.put("success", reviewed);
        payload.put("appealId", appealId);
        sendMessage(new Message(MessageType.TOURNAMENT_APPEAL_REVIEW_RESPONSE, payload));
    }

    private void handleArchiveList() {
        List<Map<String, Object>> archives = server.listArchives();
        Map<String, Object> payload = new HashMap<>();
        payload.put("archives", archives);
        sendMessage(new Message(MessageType.TOURNAMENT_ARCHIVE_LIST_RESPONSE, payload));
    }

    private void handleArchiveLoad(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String tournamentId = content.getString("tournamentId");

        Map<String, Object> data = server.loadArchive(tournamentId);
        if (data != null) {
            data.put("tournamentId", tournamentId);
        }
        sendMessage(new Message(MessageType.TOURNAMENT_ARCHIVE_LOAD_RESPONSE, data != null ? data : new HashMap<>()));
    }

    private void handleReady() {
        if (currentTournamentId == null) return;

        com.ddz.tournament.engine.TournamentEngine engine = server.getEngine(currentTournamentId);
        if (engine == null) return;

        com.ddz.tournament.model.Match match = engine.getMatchForPlayer(playerId);
        if (match != null && match.getStatus() == com.ddz.tournament.model.MatchStatus.PENDING) {
            server.startMatch(currentTournamentId, match.getId());
        }
    }

    public void sendMessage(Message message) {
        if (out != null && !socket.isClosed()) {
            out.println(message.toString());
        }
    }

    public String getPlayerId() { return playerId; }
    public String getPlayerName() { return playerName; }
    public String getCurrentTournamentId() { return currentTournamentId; }
}
