package com.ddz.client;

import com.ddz.common.Card;
import com.ddz.common.Message;
import com.ddz.common.MessageType;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;
import java.net.UnknownHostException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class GameClient {
    private final String host;
    private final int port;
    private Socket socket;
    private PrintWriter out;
    private BufferedReader in;

    private String playerId;
    private String playerName;
    private List<Card> hand;
    private int myCurrentScore = 0;
    private final UIRenderer uiRenderer = new UIRenderer();
    private String currentTournamentId;

    public GameClient(String host, int port) {
        this.host = host;
        this.port = port;
    }

    public void start() {
        try {
            socket = new Socket(host, port);
            out = new PrintWriter(socket.getOutputStream(), true);
            in = new BufferedReader(new InputStreamReader(socket.getInputStream()));

            Thread listenerThread = new Thread(this::listenToServer);
            listenerThread.setDaemon(true);
            listenerThread.start();

            handleUserInput();

        } catch (UnknownHostException e) {
            System.err.println("找不到主机: " + host);
        } catch (IOException e) {
            System.err.println("无法连接到服务器: " + e.getMessage());
        } finally {
            try {
                if (socket != null && !socket.isClosed()) {
                    socket.close();
                }
            } catch (IOException e) {
            }
        }
    }

    private void listenToServer() {
        try {
            String serverMessage;
            while ((serverMessage = in.readLine()) != null) {
                Message msg = Message.fromJson(serverMessage);
                uiRenderer.handleMessage(msg, this);
            }
        } catch (IOException e) {
            System.out.println("\n与服务器的连接已断开。按回车键退出。");
        } catch (Exception e) {
            System.err.println("处理服务器消息时发生严重错误，连接可能已中断: " + e.getMessage());
            e.printStackTrace();
        } finally {
            System.exit(0);
        }
    }

    private void handleUserInput() {
        BufferedReader consoleReader = new BufferedReader(new InputStreamReader(System.in));
        try {
            System.out.print("成功连接到服务器! 请输入您的昵称: ");
            this.playerName = consoleReader.readLine();
            if (this.playerName == null || this.playerName.trim().isEmpty()) {
                this.playerName = "玩家" + System.currentTimeMillis() % 1000;
            }
            sendMessage(new Message(MessageType.REGISTER, this.playerName));
            System.out.println("已发送注册请求，等待其他玩家加入...");

            String userInput;
            while ((userInput = consoleReader.readLine()) != null) {
                processInput(userInput.trim());
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void processInput(String input) {
        if (input.isEmpty()) return;

        String[] parts = input.split("\\s+", 2);
        String command = parts[0].toLowerCase();

        switch (command) {
            case "bid":
                try {
                    int score = Integer.parseInt(parts[1]);
                    sendMessage(new Message(MessageType.BID, score));
                } catch (Exception e) {
                    System.out.println("无效的叫分命令. 用法: bid <分数> (例如: bid 1)");
                }
                break;
            case "play":
                if (parts.length < 2) {
                    System.out.println("无效的出牌. 用法: play 34567");
                    return;
                }
                try {
                    List<Card> cards = parseCards(parts[1]);
                    sendMessage(new Message(MessageType.PLAY, cards));
                } catch (Exception e) {
                    System.out.println("无效的牌: " + e.getMessage() + ". 请使用 3456789TJQKASB. 例: play 34567");
                }
                break;
            case "pass":
                sendMessage(new Message(MessageType.PASS, null));
                break;
            case "chat":
                if (parts.length > 1) {
                    sendMessage(new Message(MessageType.CHAT, parts[1]));
                }
                break;
            case "ready":
                sendMessage(new Message(MessageType.READY, null));
                break;
            case "tcreate":
                handleTournamentCreate(parts);
                break;
            case "tjoin":
                handleTournamentJoin(parts);
                break;
            case "tleave":
                handleTournamentLeave(parts);
                break;
            case "tstart":
                handleTournamentStart(parts);
                break;
            case "tlist":
                sendMessage(new Message(MessageType.TOURNAMENT_LIST, null));
                break;
            case "tinfo":
                handleTournamentInfo(parts);
                break;
            case "tstandings":
                handleTournamentStandings(parts);
                break;
            case "tappeal":
                handleTournamentAppeal(parts);
                break;
            case "treview":
                handleTournamentAppealReview(parts);
                break;
            case "tarchives":
                sendMessage(new Message(MessageType.TOURNAMENT_ARCHIVE_LIST, null));
                break;
            case "tarchive":
                handleTournamentArchiveLoad(parts);
                break;
            case "thelp":
                printTournamentHelp();
                break;
            default:
                try {
                    List<Card> cards = parseCards(input);
                    sendMessage(new Message(MessageType.PLAY, cards));
                } catch (Exception e) {
                    System.out.println("无效命令. 输入 'thelp' 查看赛事命令，或使用: play, pass, bid, chat, ready.");
                }
                break;
        }
    }

    private void handleTournamentCreate(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tcreate <赛事名称> <赛制类型(SINGLE_ELIMINATION|SWISS_ROUND)> <最大人数>");
            System.out.println("示例: tcreate 春季赛 SINGLE_ELIMINATION 27");
            return;
        }
        try {
            String[] args = parts[1].split("\\s+");
            if (args.length < 3) {
                System.out.println("用法: tcreate <赛事名称> <赛制类型> <最大人数>");
                return;
            }
            Map<String, Object> payload = new HashMap<>();
            payload.put("name", args[0]);
            payload.put("type", args[1]);
            payload.put("maxPlayers", Integer.parseInt(args[2]));
            sendMessage(new Message(MessageType.TOURNAMENT_CREATE, payload));
        } catch (Exception e) {
            System.out.println("无效的创建赛事命令. 用法: tcreate <名称> <类型> <最大人数>");
        }
    }

    private void handleTournamentJoin(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tjoin <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_JOIN, payload));
    }

    private void handleTournamentLeave(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tleave <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_LEAVE, payload));
    }

    private void handleTournamentStart(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tstart <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_START, payload));
    }

    private void handleTournamentInfo(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tinfo <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_INFO, payload));
    }

    private void handleTournamentStandings(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tstandings <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_STANDINGS, payload));
    }

    private void handleTournamentAppeal(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tappeal <赛事ID> <对局ID> <申诉理由>");
            return;
        }
        try {
            String[] args = parts[1].split("\\s+", 3);
            if (args.length < 3) {
                System.out.println("用法: tappeal <赛事ID> <对局ID> <申诉理由>");
                return;
            }
            Map<String, Object> payload = new HashMap<>();
            payload.put("tournamentId", args[0]);
            payload.put("matchId", args[1]);
            payload.put("reason", args[2]);
            sendMessage(new Message(MessageType.TOURNAMENT_APPEAL, payload));
        } catch (Exception e) {
            System.out.println("无效的申诉命令.");
        }
    }

    private void handleTournamentAppealReview(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: treview <赛事ID> <申诉ID> <approve|reject> <评审意见>");
            return;
        }
        try {
            String[] args = parts[1].split("\\s+", 4);
            if (args.length < 4) {
                System.out.println("用法: treview <赛事ID> <申诉ID> <approve|reject> <评审意见>");
                return;
            }
            Map<String, Object> payload = new HashMap<>();
            payload.put("tournamentId", args[0]);
            payload.put("appealId", args[1]);
            payload.put("approved", "approve".equalsIgnoreCase(args[2]));
            payload.put("comment", args[3]);
            sendMessage(new Message(MessageType.TOURNAMENT_APPEAL_REVIEW, payload));
        } catch (Exception e) {
            System.out.println("无效的申诉审核命令.");
        }
    }

    private void handleTournamentArchiveLoad(String[] parts) {
        if (parts.length < 2) {
            System.out.println("用法: tarchive <赛事ID>");
            return;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tournamentId", parts[1]);
        sendMessage(new Message(MessageType.TOURNAMENT_ARCHIVE_LOAD, payload));
    }

    private void printTournamentHelp() {
        System.out.println("\n========== 斗地主赛事系统命令 ==========");
        System.out.println("  tcreate <名称> <类型> <人数>  - 创建赛事");
        System.out.println("    类型: SINGLE_ELIMINATION(单败淘汰) / SWISS_ROUND(瑞士轮)");
        System.out.println("  tjoin <赛事ID>                 - 加入赛事");
        System.out.println("  tleave <赛事ID>                - 离开赛事");
        System.out.println("  tstart <赛事ID>                - 开始赛事");
        System.out.println("  tlist                          - 列出所有赛事");
        System.out.println("  tinfo <赛事ID>                 - 查看赛事详情");
        System.out.println("  tstandings <赛事ID>            - 查看积分排名");
        System.out.println("  tappeal <赛事ID> <对局ID> <理由> - 申诉");
        System.out.println("  treview <赛事ID> <申诉ID> <approve|reject> <意见> - 审核申诉");
        System.out.println("  tarchives                      - 查看历史赛事");
        System.out.println("  tarchive <赛事ID>              - 加载赛事归档");
        System.out.println("  thelp                          - 显示此帮助");
        System.out.println("=========================================\n");
    }

    private List<Card> parseCards(String cardStr) {
        return cardStr.toUpperCase().chars()
                .mapToObj(c -> Card.fromChar((char) c))
                .collect(Collectors.toList());
    }

    public void sendMessage(Message message) {
        if (out != null) {
            out.println(message.toString());
        }
    }

    public String getPlayerId() { return playerId; }
    public void setPlayerId(String playerId) { this.playerId = playerId; }
    public String getPlayerName() { return playerName; }
    public List<Card> getHand() { return hand; }
    public void setHand(List<Card> hand) {
        this.hand = hand;
        if (this.hand != null) {
            this.hand.sort(Card.cardComparator());
        }
    }
    public int getMyCurrentScore() { return myCurrentScore; }
    public void setMyCurrentScore(int score) { this.myCurrentScore = score; }
    public String getCurrentTournamentId() { return currentTournamentId; }
    public void setCurrentTournamentId(String currentTournamentId) { this.currentTournamentId = currentTournamentId; }
}
