package com.ddz.tournament.engine;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.ddz.tournament.model.*;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

public class TournamentArchive {
    private final String archiveDir;
    private final Map<String, String> archiveCache = new ConcurrentHashMap<>();

    public TournamentArchive(String archiveDir) {
        this.archiveDir = archiveDir;
        try {
            Files.createDirectories(Paths.get(archiveDir));
        } catch (IOException e) {
            System.err.println("创建归档目录失败: " + e.getMessage());
        }
    }

    public boolean archiveTournament(Tournament tournament) {
        JSONObject archive = new JSONObject(true);
        archive.put("id", tournament.getId());
        archive.put("name", tournament.getName());
        archive.put("type", tournament.getConfig().getType().name());
        archive.put("status", tournament.getStatus().name());
        archive.put("createTime", tournament.getCreateTime());
        archive.put("startTime", tournament.getStartTime());
        archive.put("endTime", tournament.getEndTime());
        archive.put("championId", tournament.getChampionId());

        JSONObject configObj = new JSONObject(true);
        configObj.put("type", tournament.getConfig().getType().name());
        configObj.put("maxPlayers", tournament.getConfig().getMaxPlayers());
        configObj.put("playersPerMatch", tournament.getConfig().getPlayersPerMatch());
        configObj.put("roundsPerMatch", tournament.getConfig().getRoundsPerMatch());
        configObj.put("swissRounds", tournament.getConfig().getSwissRounds());
        archive.put("config", configObj);

        JSONArray playersArr = new JSONArray();
        for (TournamentPlayer p : tournament.getSortedPlayers()) {
            JSONObject pObj = new JSONObject(true);
            pObj.put("id", p.getId());
            pObj.put("name", p.getName());
            pObj.put("tournamentScore", p.getTournamentScore());
            pObj.put("matchWins", p.getMatchWins());
            pObj.put("matchLosses", p.getMatchLosses());
            pObj.put("matchDraws", p.getMatchDraws());
            pObj.put("cumulativeGameScore", p.getCumulativeGameScore());
            pObj.put("buchholzScore", p.getBuchholzScore());
            pObj.put("seedNumber", p.getSeedNumber());
            playersArr.add(pObj);
        }
        archive.put("players", playersArr);

        JSONArray roundsArr = new JSONArray();
        for (Round round : tournament.getRounds()) {
            JSONObject rObj = new JSONObject(true);
            rObj.put("roundNumber", round.getRoundNumber());
            rObj.put("completed", round.isCompleted());

            JSONArray matchesArr = new JSONArray();
            for (Match match : round.getMatches()) {
                JSONObject mObj = new JSONObject(true);
                mObj.put("id", match.getId());
                mObj.put("roundNumber", match.getRoundNumber());
                mObj.put("tableNumber", match.getTableNumber());
                JSONArray playerIdsArr = new JSONArray();
                playerIdsArr.addAll(match.getPlayerIds());
                mObj.put("playerIds", playerIdsArr);
                mObj.put("status", match.getStatus().name());
                mObj.put("currentGameRound", match.getCurrentGameRound());
                mObj.put("totalGameRounds", match.getTotalGameRounds());
                mObj.put("startTime", match.getStartTime());
                mObj.put("endTime", match.getEndTime());
                mObj.put("disconnectionCount", match.getDisconnectionCount());
                JSONArray gameResultsArr = new JSONArray();
                gameResultsArr.addAll(match.getGameResults());
                mObj.put("gameResults", gameResultsArr);

                if (match.getResult() != null) {
                    MatchResult result = match.getResult();
                    JSONObject resObj = new JSONObject(true);
                    JSONObject scoresObj = new JSONObject(true);
                    scoresObj.putAll(result.getPlayerScores());
                    resObj.put("playerScores", scoresObj);
                    resObj.put("winnerId", result.getWinnerId());
                    resObj.put("isDraw", result.isDraw());
                    resObj.put("forfeitedPlayerId", result.getForfeitedPlayerId());
                    resObj.put("forfeitReason", result.getForfeitReason());
                    resObj.put("disputed", result.isDisputed());
                    mObj.put("result", resObj);
                }

                matchesArr.add(mObj);
            }
            rObj.put("matches", matchesArr);
            roundsArr.add(rObj);
        }
        archive.put("rounds", roundsArr);

        String jsonStr = archive.toJSONString();
        String fileName = tournament.getId() + "_" + System.currentTimeMillis() + ".json";
        Path filePath = Paths.get(archiveDir, fileName);

        try {
            Files.write(filePath, jsonStr.getBytes("UTF-8"));
            archiveCache.put(tournament.getId(), jsonStr);
            return true;
        } catch (IOException e) {
            System.err.println("归档赛事失败: " + e.getMessage());
            return false;
        }
    }

    public JSONObject loadArchive(String tournamentId) {
        if (archiveCache.containsKey(tournamentId)) {
            return JSON.parseObject(archiveCache.get(tournamentId));
        }

        try {
            File dir = new File(archiveDir);
            File[] files = dir.listFiles((d, name) -> name.startsWith(tournamentId + "_") && name.endsWith(".json"));
            if (files == null || files.length == 0) return null;

            Arrays.sort(files, (a, b) -> Long.compare(b.lastModified(), a.lastModified()));
            String content = new String(Files.readAllBytes(files[0].toPath()), "UTF-8");
            archiveCache.put(tournamentId, content);
            return JSON.parseObject(content);
        } catch (IOException e) {
            System.err.println("加载归档失败: " + e.getMessage());
            return null;
        }
    }

    public List<Map<String, Object>> listArchives() {
        List<Map<String, Object>> archives = new ArrayList<>();
        File dir = new File(archiveDir);

        if (!dir.exists() || !dir.isDirectory()) return archives;

        File[] files = dir.listFiles((d, name) -> name.endsWith(".json"));
        if (files == null) return archives;

        for (File file : files) {
            try {
                String content = new String(Files.readAllBytes(file.toPath()), "UTF-8");
                JSONObject obj = JSON.parseObject(content);
                Map<String, Object> summary = new LinkedHashMap<>();
                summary.put("id", obj.getString("id"));
                summary.put("name", obj.getString("name"));
                summary.put("type", obj.getString("type"));
                summary.put("championId", obj.getString("championId"));
                summary.put("startTime", obj.getLong("startTime"));
                summary.put("endTime", obj.getLong("endTime"));
                summary.put("playerCount", obj.getJSONArray("players") != null ? obj.getJSONArray("players").size() : 0);
                archives.add(summary);
            } catch (IOException e) {
                System.err.println("读取归档文件失败: " + file.getName());
            }
        }

        archives.sort((a, b) -> Long.compare(
                (Long) b.getOrDefault("endTime", 0L),
                (Long) a.getOrDefault("endTime", 0L)));

        return archives;
    }

    public boolean deleteArchive(String tournamentId) {
        archiveCache.remove(tournamentId);
        File dir = new File(archiveDir);
        File[] files = dir.listFiles((d, name) -> name.startsWith(tournamentId + "_") && name.endsWith(".json"));
        if (files == null || files.length == 0) return false;

        boolean deleted = true;
        for (File file : files) {
            if (!file.delete()) deleted = false;
        }
        return deleted;
    }
}
