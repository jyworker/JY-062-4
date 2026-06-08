package com.ddz.client;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.alibaba.fastjson.TypeReference;
import com.ddz.common.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class UIRenderer {
    private String lastPlayerId = "";
    private List<Card> lastPlayedCards;
    private String currentPlayerId = "";
    private Map<String, Integer> handsCount;
    private String landlordId;
    private Map<String, String> playerNames = new HashMap<>();

    public synchronized void handleMessage(Message msg, GameClient client) {
        switch (msg.getType()) {
            case PROMPT:
                String promptText = msg.a(String.class);
                for (Map.Entry<String, String> entry : playerNames.entrySet()) {
                    if (entry.getKey() != null && entry.getValue() != null) {
                        promptText = promptText.replace(entry.getKey(), getPlayerDisplayName(entry.getKey()));
                    }
                }
                System.out.println("\n[提示] " + promptText);
                break;

            case PLAY_INVALID:
                System.out.println("!! 无效操作: " + msg.a(String.class));
                break;

            case TOURNAMENT_CREATED:
                handleTournamentCreated(msg);
                break;
            case TOURNAMENT_JOINED:
                handleTournamentJoined(msg, client);
                break;
            case TOURNAMENT_LEFT:
                handleTournamentLeft(msg, client);
                break;
            case TOURNAMENT_STARTED:
                handleTournamentStarted(msg);
                break;
            case TOURNAMENT_INFO_RESPONSE:
                handleTournamentInfo(msg);
                break;
            case TOURNAMENT_STANDINGS_RESPONSE:
                handleTournamentStandings(msg);
                break;
            case TOURNAMENT_LIST_RESPONSE:
                handleTournamentList(msg);
                break;
            case TOURNAMENT_SCORE_UPDATE:
                handleScoreUpdate(msg);
                break;
            case TOURNAMENT_MATCH_ASSIGNMENT:
                handleMatchAssignment(msg);
                break;
            case TOURNAMENT_ROUND_RESULT:
                handleRoundResult(msg);
                break;
            case TOURNAMENT_COMPLETED:
                handleTournamentCompleted(msg);
                break;
            case TOURNAMENT_APPEAL_RESPONSE:
                handleAppealResponse(msg);
                break;
            case TOURNAMENT_APPEAL_REVIEW_RESPONSE:
                handleAppealReviewResponse(msg);
                break;
            case TOURNAMENT_ARCHIVE_LIST_RESPONSE:
                handleArchiveList(msg);
                break;
            case TOURNAMENT_ARCHIVE_LOAD_RESPONSE:
                handleArchiveLoad(msg);
                break;
            case TOURNAMENT_PLAYER_DISCONNECTED:
                handlePlayerDisconnected(msg);
                break;
            case TOURNAMENT_PLAYER_RECONNECTED:
                handlePlayerReconnected(msg);
                break;
            case TOURNAMENT_MATCH_FORFEITED:
                handleMatchForfeited(msg);
                break;

            default:
                String contentStr = msg.getContent();
                if (contentStr == null || contentStr.equals("null") || contentStr.isEmpty()) {
                    if (msg.getType() == MessageType.GAME_OVER) {
                        System.out.println("\n================ GAME OVER ================");
                        System.out.print("游戏结束，按回车键退出程序。");
                    }
                    return;
                }
                JSONObject content = JSONObject.parseObject(contentStr);

                switch (msg.getType()) {
                    case REGISTER_SUCCESS:
                        if (content.containsKey("playerId") && client.getPlayerId() == null) {
                            client.setPlayerId(content.getString("playerId"));
                        }
                        updatePlayerNames(content.getObject("playerNames", new TypeReference<Map<String, String>>() {}));
                        System.out.println("注册/更新成功！你的身份是: " + getPlayerDisplayName(client.getPlayerId()) + "。");
                        System.out.println("输入 'thelp' 查看赛事系统命令。");
                        break;

                    case GAME_START:
                        updatePlayerNames(content.getObject("playerNames", new TypeReference<Map<String, String>>() {}));
                        System.out.println("\n所有玩家已准备就绪，游戏开始！");
                        System.out.println("本局玩家: " + playerNames.values().stream().collect(Collectors.joining(", ")));
                        break;

                    case DEAL_CARDS:
                        List<Card> hand = content.getJSONArray("hand").toJavaList(Card.class);
                        client.setHand(hand);
                        System.out.println("\n手牌已更新！");
                        render(client);
                        break;

                    case BID_INFO:
                        String bidderId = content.getString("bidderId");
                        int currentBid = content.getIntValue("currentBid");
                        if (bidderId.equals(client.getPlayerId())) {
                            System.out.println("\n>>> 轮到你叫地主了！当前最高叫分: " + currentBid + "。输入 'bid <分数>' 或 'bid 0' 不叫。");
                            render(client);
                        } else {
                            System.out.println("\n>>> 等待玩家 " + getPlayerDisplayName(bidderId) + " 叫地主...");
                        }
                        break;

                    case LANDLORD_CONFIRMED:
                        landlordId = content.getString("landlordId");
                        List<Card> landlordCards = content.getJSONArray("landlordCards").toJavaList(Card.class);
                        System.out.println("\n地主是: " + getPlayerDisplayName(landlordId));
                        System.out.println("底牌是: " + formatCards(landlordCards));
                        break;

                    case GAME_UPDATE:
                        currentPlayerId = content.getString("currentPlayerId");
                        lastPlayerId = content.getString("lastPlayerId");
                        lastPlayedCards = content.getJSONArray("lastPlayedCards").toJavaList(Card.class);
                        handsCount = content.getObject("handsCount", new TypeReference<Map<String, Integer>>() {});

                        if (currentPlayerId.equals(client.getPlayerId())) {
                            System.out.println("\n>>> 轮到你出牌了。输入 'play <牌>' 或 'pass'。");
                            render(client);
                        } else {
                            System.out.println("\n>>> 等待玩家 " + getPlayerDisplayName(currentPlayerId) + " 出牌...");
                        }
                        break;

                    case GAME_OVER:
                        JSONObject summary = content;
                        String winnerId = summary.getString("winnerId");
                        boolean isLandlordTeamWin = summary.getBooleanValue("isLandlordTeamWin");
                        int finalScoreChange = summary.getIntValue("finalScoreChange");
                        Map<String, Integer> allScores = summary.getObject("allPlayerScores", new TypeReference<Map<String, Integer>>(){});

                        if (allScores != null && allScores.containsKey(client.getPlayerId())) {
                            client.setMyCurrentScore(allScores.get(client.getPlayerId()));
                        }

                        System.out.println("\n==================== 局末结算 ====================");
                        System.out.println("胜利方: " + (isLandlordTeamWin ? "地主" : "农民") + "队");
                        if (summary.getBooleanValue("isSpring")) {
                            System.out.println("触发特殊事件: 春天! 倍率 x2");
                        }
                        System.out.println("底分: " + summary.getIntValue("baseBid"));
                        System.out.println("总倍率: " + summary.getIntValue("multiplier"));

                        System.out.println("\n--- 得分详情 ---");
                        if (allScores != null) {
                            allScores.forEach((pid, score) -> {
                                boolean isLandlord = pid.equals(landlordId);
                                String scoreChangeStr;
                                if (isLandlord) {
                                    scoreChangeStr = (isLandlordTeamWin ? "+" : "-") + (finalScoreChange * 2);
                                } else {
                                    scoreChangeStr = (isLandlordTeamWin ? "-" : "+") + finalScoreChange;
                                }
                                System.out.println(getPlayerDisplayName(pid) + ": " + score + " (本局 " + scoreChangeStr + ")");
                            });
                        }

                        System.out.println("================================================");
                        System.out.println("\n本局游戏结束。输入 'ready' 开始下一局，或 'chat <内容>' 聊天。");
                        break;

                    case CHAT_MESSAGE:
                        System.out.println("\n[聊天] " + getPlayerDisplayName(content.getString("senderId")) + ": " + content.getString("text"));
                        break;
                }
                break;
        }
    }

    private void handleTournamentCreated(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n[赛事] 新赛事已创建!");
        System.out.println("  赛事ID: " + content.getString("tournamentId"));
        System.out.println("  赛事名: " + content.getString("name"));
        System.out.println("  赛  制: " + formatTournamentType(content.getString("type")));
    }

    private void handleTournamentJoined(Message msg, GameClient client) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        boolean success = content.getBooleanValue("success");
        if (success) {
            String tid = content.getString("tournamentId");
            client.setCurrentTournamentId(tid);
            System.out.println("\n[赛事] 成功加入赛事 " + tid + "!");
        } else {
            System.out.println("\n[赛事] 加入赛事失败。可能赛事已满或已在进行中。");
        }
    }

    private void handleTournamentLeft(Message msg, GameClient client) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        boolean success = content.getBooleanValue("success");
        if (success) {
            client.setCurrentTournamentId(null);
            System.out.println("\n[赛事] 已离开赛事。");
        } else {
            System.out.println("\n[赛事] 离开赛事失败。");
        }
    }

    private void handleTournamentStarted(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        boolean success = content.getBooleanValue("success");
        if (success) {
            System.out.println("\n[赛事] 赛事已开始! 对阵分组已生成。");
        } else {
            System.out.println("\n[赛事] 赛事启动失败。可能人数不足。");
        }
    }

    private void handleTournamentInfo(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n========== 赛事详情 ==========");
        System.out.println("  赛事ID: " + content.getString("tournamentId"));
        System.out.println("  赛事名: " + content.getString("name"));
        System.out.println("  赛  制: " + formatTournamentType(content.getString("type")));
        System.out.println("  状  态: " + formatTournamentStatus(content.getString("status")));
        System.out.println("  人  数: " + content.getIntValue("playerCount") + "/" + content.getIntValue("maxPlayers"));
        System.out.println("  当前轮: " + content.getIntValue("currentRound"));
        if (content.containsKey("champion")) {
            System.out.println("  冠  军: " + content.getString("champion"));
        }
        System.out.println("==============================");
    }

    private void handleTournamentStandings(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        JSONArray standings = content.getJSONArray("standings");
        if (standings == null || standings.isEmpty()) {
            System.out.println("\n[赛事] 暂无排名数据。");
            return;
        }

        System.out.println("\n=============== 赛事积分排名 ===============");
        System.out.printf("%-4s %-12s %-6s %-4s %-4s %-4s %-6s%n",
                "排名", "选手", "积分", "胜", "负", "平", "游戏分");
        System.out.println("-------------------------------------------");
        for (int i = 0; i < standings.size(); i++) {
            JSONObject entry = standings.getJSONObject(i);
            System.out.printf("%-4d %-12s %-6d %-4d %-4d %-4d %-6d%n",
                    entry.getIntValue("rank"),
                    truncate(entry.getString("name"), 10),
                    entry.getIntValue("score"),
                    entry.getIntValue("wins"),
                    entry.getIntValue("losses"),
                    entry.getIntValue("draws"),
                    entry.getIntValue("gameScore"));
        }
        System.out.println("===========================================");
    }

    private void handleTournamentList(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        JSONArray tournaments = content.getJSONArray("tournaments");
        if (tournaments == null || tournaments.isEmpty()) {
            System.out.println("\n[赛事] 当前没有进行中的赛事。");
            return;
        }

        System.out.println("\n========== 赛事列表 ==========");
        for (int i = 0; i < tournaments.size(); i++) {
            JSONObject t = tournaments.getJSONObject(i);
            System.out.println("  [" + t.getString("id") + "] " + t.getString("name")
                    + " | " + formatTournamentType(t.getString("type"))
                    + " | " + formatTournamentStatus(t.getString("status"))
                    + " | " + t.getIntValue("playerCount") + "/" + t.getIntValue("maxPlayers") + "人");
        }
        System.out.println("===============================");
    }

    private void handleScoreUpdate(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        String event = content.getString("event");
        System.out.println("\n[赛事实时] " + formatEventName(event));
    }

    private void handleMatchAssignment(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n========== 对阵分配 ==========");
        System.out.println("  赛事ID: " + content.getString("tournamentId"));
        System.out.println("  对局ID: " + content.getString("matchId"));
        System.out.println("  第 " + content.getIntValue("roundNumber") + " 轮 | 第 " + content.getIntValue("tableNumber") + " 桌");
        System.out.println("  总局数: " + content.getIntValue("totalGameRounds"));

        Map<String, String> pNames = content.getObject("playerNames", new TypeReference<Map<String, String>>() {});
        if (pNames != null) {
            System.out.println("  同桌选手: " + String.join(", ", pNames.values()));
        }
        System.out.println("  输入 'ready' 准备开始比赛！");
        System.out.println("==============================");
    }

    private void handleRoundResult(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n[赛事] 第 " + content.getString("targetId") + " 轮结果已出。");
    }

    private void handleTournamentCompleted(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n==================== 赛事结束 ====================");
        String champion = content.getString("targetId");
        System.out.println("  冠军选手ID: " + champion);
        System.out.println("  输入 'tstandings <赛事ID>' 查看最终排名。");
        System.out.println("================================================");
    }

    private void handleAppealResponse(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        boolean success = content.getBooleanValue("success");
        if (success) {
            System.out.println("\n[申诉] 申诉已提交! 对局ID: " + content.getString("matchId"));
        } else {
            System.out.println("\n[申诉] 申诉提交失败。可能已申诉过或对局不存在。");
        }
    }

    private void handleAppealReviewResponse(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        boolean success = content.getBooleanValue("success");
        if (success) {
            System.out.println("\n[申诉审核] 审核完成! 申诉ID: " + content.getString("appealId"));
        } else {
            System.out.println("\n[申诉审核] 审核失败。申诉可能已过期或不存在。");
        }
    }

    private void handleArchiveList(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        JSONArray archives = content.getJSONArray("archives");
        if (archives == null || archives.isEmpty()) {
            System.out.println("\n[归档] 暂无历史赛事。");
            return;
        }

        System.out.println("\n========== 历史赛事 ==========");
        for (int i = 0; i < archives.size(); i++) {
            JSONObject a = archives.getJSONObject(i);
            System.out.println("  [" + a.getString("id") + "] " + a.getString("name")
                    + " | " + formatTournamentType(a.getString("type"))
                    + " | " + a.getIntValue("playerCount") + "人"
                    + " | " + formatTimestamp(a.getLong("endTime")));
        }
        System.out.println("===============================");
    }

    private void handleArchiveLoad(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n========== 赛事归档详情 ==========");
        System.out.println("  赛事名: " + content.getString("name"));
        System.out.println("  赛  制: " + formatTournamentType(content.getString("type")));
        if (content.containsKey("championId") && content.getString("championId") != null) {
            System.out.println("  冠  军: " + content.getString("championId"));
        }

        JSONArray players = content.getJSONArray("players");
        if (players != null && !players.isEmpty()) {
            System.out.println("\n  --- 最终排名 ---");
            for (int i = 0; i < players.size(); i++) {
                JSONObject p = players.getJSONObject(i);
                System.out.printf("  %d. %s | 积分:%d | 胜:%d 负:%d 平:%d | 游戏分:%d%n",
                        i + 1, p.getString("name"), p.getIntValue("tournamentScore"),
                        p.getIntValue("matchWins"), p.getIntValue("matchLosses"),
                        p.getIntValue("matchDraws"), p.getIntValue("cumulativeGameScore"));
            }
        }
        System.out.println("===================================");
    }

    private void handlePlayerDisconnected(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n[赛事] 选手 " + content.getString("targetId") + " 已掉线，等待重连...");
    }

    private void handlePlayerReconnected(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n[赛事] 选手 " + content.getString("targetId") + " 已重新连接！");
    }

    private void handleMatchForfeited(Message msg) {
        JSONObject content = JSONObject.parseObject(msg.getContent());
        System.out.println("\n[赛事] 对局 " + content.getString("targetId") + " 因掉线判负。");
    }

    private void render(GameClient client) {
        System.out.println("\n-------------------- 游戏桌面 --------------------");
        String role = "";
        if (landlordId != null) {
            role = client.getPlayerId() != null && client.getPlayerId().equals(landlordId) ? " (地主)" : " (农民)";
        }
        System.out.println("你的身份: " + getPlayerDisplayName(client.getPlayerId()) + role + " | 当前总分: " + client.getMyCurrentScore());

        if (landlordId != null) {
            System.out.println("地主: " + getPlayerDisplayName(landlordId));
        }

        if (handsCount != null) {
            playerNames.keySet().stream()
                    .filter(pid -> client.getPlayerId() != null && !pid.equals(client.getPlayerId()))
                    .forEach(pid -> {
                        System.out.println("玩家 " + getPlayerDisplayName(pid) + " 剩余牌数: " + handsCount.getOrDefault(pid, 0));
                    });
        }

        if (lastPlayedCards != null && !lastPlayedCards.isEmpty()) {
            System.out.println("上家 (" + getPlayerDisplayName(lastPlayerId) + ") 出的牌: " + formatCards(lastPlayedCards));
        } else {
            System.out.println("当前牌面: 无");
        }

        System.out.println("\n你的手牌 (" + (client.getHand() != null ? client.getHand().size() : 0) + "张):");
        System.out.println(formatCards(client.getHand()));
        System.out.println("-------------------------------------------------");
    }

    private String formatCards(List<Card> cards) {
        if (cards == null || cards.isEmpty()) {
            return "[]";
        }
        return cards.stream().map(Card::getDisplay).map(String::valueOf).collect(Collectors.joining(" "));
    }

    private void updatePlayerNames(Map<String, String> names) {
        if (names != null) {
            this.playerNames.putAll(names);
        }
    }

    private String getPlayerDisplayName(String playerId) {
        if (playerId == null) return "未知玩家";
        String name = playerNames.getOrDefault(playerId, "玩家");
        String idSuffix = playerId.length() > 4 ? playerId.substring(playerId.length() - 4) : playerId;
        return name + "(" + idSuffix + ")";
    }

    private String formatTournamentType(String type) {
        if (type == null) return "未知";
        switch (type) {
            case "SINGLE_ELIMINATION": return "单败淘汰";
            case "SWISS_ROUND": return "瑞士轮";
            default: return type;
        }
    }

    private String formatTournamentStatus(String status) {
        if (status == null) return "未知";
        switch (status) {
            case "REGISTERING": return "报名中";
            case "IN_PROGRESS": return "进行中";
            case "COMPLETED": return "已结束";
            case "ARCHIVED": return "已归档";
            case "CANCELLED": return "已取消";
            default: return status;
        }
    }

    private String formatEventName(String event) {
        if (event == null) return "";
        switch (event) {
            case "PLAYER_REGISTERED": return "有新选手报名参赛";
            case "PLAYER_UNREGISTERED": return "有选手退出赛事";
            case "TOURNAMENT_STARTED": return "赛事正式开始!";
            case "MATCH_STARTED": return "对局开始!";
            case "GAME_RESULT": return "一局游戏结束";
            case "MATCH_COMPLETED": return "对局结束，结果已出";
            case "NEW_ROUND": return "新一轮回合开始!";
            case "TOURNAMENT_COMPLETED": return "赛事结束!";
            case "PLAYER_DISCONNECTED_WAITING": return "有选手掉线，等待重连...";
            case "PLAYER_DISCONNECTED_FORFEIT_GAME": return "选手掉线，当前局判负";
            case "MATCH_FORFEITED": return "对局因选手掉线判负";
            case "PLAYER_RECONNECTED": return "掉线选手已重连!";
            case "APPEAL_APPROVED_REMATCH": return "申诉通过，将重赛!";
            case "APPEAL_REJECTED": return "申诉被驳回";
            default: return event;
        }
    }

    private String formatTimestamp(long ts) {
        if (ts <= 0) return "未知";
        java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm");
        return sdf.format(new java.util.Date(ts));
    }

    private String truncate(String str, int maxLen) {
        if (str == null) return "";
        return str.length() > maxLen ? str.substring(0, maxLen) + ".." : str;
    }
}
