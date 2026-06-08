# 斗地主赛事系统 - 对话记录

## 用户需求

构建斗地主赛事系统，支持单败淘汰和瑞士轮两种赛制，实现自动分组抽签、晋级计算、实时比分推送、历史赛事归档，需处理选手中途掉线的合理判负与争议申诉复核流程。

---

## 分析与规划

### 现有项目分析

项目是一个基于 Java 8 + FastJSON + Hutool 的局域网斗地主游戏，核心结构如下：

- `com.ddz.common` - 公共模型（Card, Player, Message, MessageType）
- `com.ddz.server` - 游戏服务端（GameServer, GameRoom, ClientHandler, CardLogic）
- `com.ddz.client` - 客户端（GameClient, UIRenderer）
- `com.ddz.test` - 启动器

游戏为3人一桌斗地主，支持叫分、出牌、计分等基础功能。

### 实施计划

1. 创建赛事模型枚举类 (TournamentType, TournamentStatus, MatchStatus, AppealStatus)
2. 创建赛事核心模型类 (TournamentConfig, TournamentPlayer, MatchResult, Match, Round, Appeal, Tournament)
3. 创建分组抽签策略 (PairingStrategy接口, SingleEliminationStrategy, SwissRoundStrategy)
4. 创建赛事引擎核心 (TournamentEngine - 赛事编排/晋级计算/实时推送)
5. 创建掉线处理与争议申诉模块 (DisconnectionHandler, AppealManager)
6. 创建赛事归档模块 (TournamentArchive)
7. 创建赛事服务器 (TournamentServer, TournamentClientHandler) + 更新MessageType
8. 更新客户端支持赛事指令和UI展示
9. 编译验证并修复问题

---

## 赛事系统架构总览

在现有斗地主游戏基础上，新增了完整的赛事层，包含 **4个包、14个新增/修改文件**：

### 新增包结构

```
com.ddz.tournament/
├── model/          # 数据模型
├── strategy/       # 分组抽签策略
├── engine/         # 核心引擎
└── server/         # 赛事服务器
```

### 各模块详解

#### 1. 模型层 (model/)

| 文件 | 说明 |
|------|------|
| TournamentType.java | 赛制枚举：`SINGLE_ELIMINATION`(单败淘汰)、`SWISS_ROUND`(瑞士轮) |
| TournamentStatus.java | 赛事状态：报名中→进行中→已结束→已归档 |
| MatchStatus.java | 对局状态：待开始→进行中→已完成/判负/争议 |
| AppealStatus.java | 申诉状态：待审核→通过/驳回/过期 |
| TournamentConfig.java | 赛事配置：每桌人数、每场局数、瑞士轮数、申诉窗口、掉线超时等 |
| TournamentPlayer.java | 选手数据：赛事积分、胜负平、累计游戏分、Buchholz分、种子号 |
| Match.java | 对局：3人一桌、多局制、掉线计数 |
| MatchResult.java | 对局结果：选手得分、胜者、判负信息、争议标记 |
| Round.java | 轮次：包含多个对局 |
| Appeal.java | 申诉：自动计算截止时间、过期检测 |
| Tournament.java | 赛事主体：管理选手、轮次、排名 |

#### 2. 策略层 (strategy/)

| 文件 | 说明 |
|------|------|
| PairingStrategy.java | 策略接口：`generatePairings`(抽签) + `calculateAdvancements`(晋级) + `isTournamentComplete`(结束判定) |
| SingleEliminationStrategy.java | 单败淘汰：随机抽签→每桌胜者晋级→败者淘汰，轮空自动晋级 |
| SwissRoundStrategy.java | 瑞士轮：按积分排名配对→避免重复对阵→Buchholz分作为排序辅助→固定轮次后结束 |

#### 3. 引擎层 (engine/)

| 文件 | 说明 |
|------|------|
| TournamentEngine.java | **核心引擎**：赛事生命周期管理、自动分组、晋级计算、实时比分推送（Observer模式） |
| DisconnectionHandler.java | **掉线处理**：三阶段策略→等待重连→判当前局负→判整场负，可配置超时时间和最大重试次数 |
| AppealManager.java | **争议申诉**：限时申诉窗口、自动过期、审核后可触发重赛 |
| TournamentArchive.java | **赛事归档**：JSON持久化存储、按赛事ID索引、支持列表查询和详情加载 |

#### 4. 服务器层 (server/)

| 文件 | 说明 |
|------|------|
| TournamentServer.java | 赛事服务器：管理多个赛事实例、协调客户端连接、广播赛事事件 |
| TournamentClientHandler.java | 客户端处理器：解析赛事命令、转发至引擎、返回响应 |

### 修改的现有文件

| 文件 | 修改内容 |
|------|----------|
| MessageType.java | 新增20+赛事消息类型（创建/加入/离开/开始/列表/排名/申诉/归档等） |
| GameClient.java | 新增13个赛事命令：`tcreate/tjoin/tleave/tstart/tlist/tinfo/tstandings/tappeal/treview/tarchives/tarchive/thelp` |
| UIRenderer.java | 新增15个赛事消息渲染方法，包括积分排名表格、对阵分配、掉线通知等中文展示 |

---

## 核心设计亮点

- **策略模式**：单败淘汰和瑞士轮通过 `PairingStrategy` 接口解耦，易于扩展新赛制
- **观察者模式**：实时比分推送通过 `scoreListeners` 实现，松耦合通知机制
- **三阶段掉线处理**：等待重连 → 判当前局负 → 判整场负，渐进式处理，兼顾公平与效率
- **限时申诉窗口**：自动过期机制 + Timer定时扫描，避免申诉无限挂起
- **Buchholz积分**：瑞士轮使用对手实力分作为排序辅助，提升排名公平性

---

## 编译验证

```
$ mvn compile
[INFO] Compiling 36 source files to target/classes
[INFO] BUILD SUCCESS
```

36个源文件全部通过编译，0错误。

---

## 使用流程

```
1. 启动赛事服务器: TournamentServerLauncher
2. 客户端连接后输入 thelp 查看所有赛事命令
3. tcreate 春季赛 SINGLE_ELIMINATION 27   → 创建单败淘汰赛
4. tcreate 秋季赛 SWISS_ROUND 24          → 创建瑞士轮赛
5. tjoin <赛事ID>                          → 报名参赛
6. tstart <赛事ID>                         → 开始赛事（自动分组抽签）
7. ready                                   → 准备对局
8. tstandings <赛事ID>                     → 查看实时排名
9. tappeal <赛事ID> <对局ID> <理由>        → 争议申诉
10. tarchives                              → 查看历史赛事
```

---

## 完整文件清单

### 新增文件

1. `src/main/java/com/ddz/tournament/model/TournamentType.java`
2. `src/main/java/com/ddz/tournament/model/TournamentStatus.java`
3. `src/main/java/com/ddz/tournament/model/MatchStatus.java`
4. `src/main/java/com/ddz/tournament/model/AppealStatus.java`
5. `src/main/java/com/ddz/tournament/model/TournamentConfig.java`
6. `src/main/java/com/ddz/tournament/model/TournamentPlayer.java`
7. `src/main/java/com/ddz/tournament/model/MatchResult.java`
8. `src/main/java/com/ddz/tournament/model/Match.java`
9. `src/main/java/com/ddz/tournament/model/Round.java`
10. `src/main/java/com/ddz/tournament/model/Appeal.java`
11. `src/main/java/com/ddz/tournament/model/Tournament.java`
12. `src/main/java/com/ddz/tournament/strategy/PairingStrategy.java`
13. `src/main/java/com/ddz/tournament/strategy/SingleEliminationStrategy.java`
14. `src/main/java/com/ddz/tournament/strategy/SwissRoundStrategy.java`
15. `src/main/java/com/ddz/tournament/engine/TournamentEngine.java`
16. `src/main/java/com/ddz/tournament/engine/DisconnectionHandler.java`
17. `src/main/java/com/ddz/tournament/engine/AppealManager.java`
18. `src/main/java/com/ddz/tournament/engine/TournamentArchive.java`
19. `src/main/java/com/ddz/tournament/server/TournamentServer.java`
20. `src/main/java/com/ddz/tournament/server/TournamentClientHandler.java`
21. `src/main/java/com/ddz/test/TournamentServerLauncher.java`

### 修改文件

1. `src/main/java/com/ddz/common/MessageType.java` - 新增赛事消息类型
2. `src/main/java/com/ddz/client/GameClient.java` - 新增赛事命令支持
3. `src/main/java/com/ddz/client/UIRenderer.java` - 新增赛事消息渲染
