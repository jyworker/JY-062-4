# 构建斗地主赛事系统

> **Workspace:** /home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4

---

**User**

构建斗地主赛事系统，支持单败淘汰和瑞士轮两种赛制，实现自动分组抽签、晋级计算、实时比分推送、历史赛事归档，需处理选手中途掉线的合理判负与争议申诉复核流程。

**Assistant**

有一个现有的斗地主游戏项目。让我先深入了解现有代码结构，然后在此基础上构建赛事系统。

现在我已经充分了解了现有的斗地主代码库。这是一个基于 Java 8 + FastJSON + Hutool 的局域网斗地主项目，3人一桌，支持叫分、出牌、计分等基础功能。我需要在上面构建完整的赛事系统。

开始创建赛事模型枚举类：

现在创建赛事核心模型类：

现在创建分组抽签策略——这是赛事系统的核心算法模块：

现在创建赛事引擎核心——这是最关键的编排模块：

现在创建掉线处理和争议申诉模块：

创建赛事归档模块：

现在创建赛事服务器和更新MessageType：

现在创建赛事服务器：

现在更新客户端，添加赛事指令支持和UI展示。需要同时更新 GameClient 和 UIRenderer：

现在更新 UIRenderer 以支持赛事消息的渲染：

现在创建赛事服务器的启动类：

现在编译验证整个项目：

有3个编译错误，需要修复 TournamentArchive.java 中的 FastJSON 类型兼容性问题：

编译成功！36个源文件全部通过编译。

斗地主赛事系统已全部构建完成，编译验证通过。下面是整体架构和各模块说明：

---

## 赛事系统架构总览

在现有斗地主游戏基础上，新增了完整的赛事层，包含 **4个包、14个新增/修改文件**：

### 📦 新增包结构

```
com.ddz.tournament/
├── model/          # 数据模型
├── strategy/       # 分组抽签策略
├── engine/         # 核心引擎
└── server/         # 赛事服务器
```

### 🔧 各模块详解

#### 1. 模型层 ([model/](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model))

| 文件 | 说明 |
|------|------|
| [TournamentType.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/TournamentType.java) | 赛制枚举：`SINGLE_ELIMINATION`(单败淘汰)、`SWISS_ROUND`(瑞士轮) |
| [TournamentStatus.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/TournamentStatus.java) | 赛事状态：报名中→进行中→已结束→已归档 |
| [MatchStatus.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/MatchStatus.java) | 对局状态：待开始→进行中→已完成/判负/争议 |
| [AppealStatus.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/AppealStatus.java) | 申诉状态：待审核→通过/驳回/过期 |
| [TournamentConfig.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/TournamentConfig.java) | 赛事配置：每桌人数、每场局数、瑞士轮数、申诉窗口、掉线超时等 |
| [TournamentPlayer.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/TournamentPlayer.java) | 选手数据：赛事积分、胜负平、累计游戏分、Buchholz分、种子号 |
| [Match.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/Match.java) | 对局：3人一桌、多局制、掉线计数 |
| [MatchResult.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/MatchResult.java) | 对局结果：选手得分、胜者、判负信息、争议标记 |
| [Round.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/Round.java) | 轮次：包含多个对局 |
| [Appeal.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/Appeal.java) | 申诉：自动计算截止时间、过期检测 |
| [Tournament.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/model/Tournament.java) | 赛事主体：管理选手、轮次、排名 |

#### 2. 策略层 ([strategy/](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/strategy))

| 文件 | 说明 |
|------|------|
| [PairingStrategy.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/strategy/PairingStrategy.java) | 策略接口：`generatePairings`(抽签) + `calculateAdvancements`(晋级) + `isTournamentComplete`(结束判定) |
| [SingleEliminationStrategy.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/strategy/SingleEliminationStrategy.java) | 单败淘汰：随机抽签→每桌胜者晋级→败者淘汰，轮空自动晋级 |
| [SwissRoundStrategy.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/strategy/SwissRoundStrategy.java) | 瑞士轮：按积分排名配对→避免重复对阵→Buchholz分作为排序辅助→固定轮次后结束 |

#### 3. 引擎层 ([engine/](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/engine))

| 文件 | 说明 |
|------|------|
| [TournamentEngine.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/engine/TournamentEngine.java) | **核心引擎**：赛事生命周期管理、自动分组、晋级计算、实时比分推送（Observer模式） |
| [DisconnectionHandler.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/engine/DisconnectionHandler.java) | **掉线处理**：三阶段策略→等待重连→判当前局负→判整场负，可配置超时时间和最大重试次数 |
| [AppealManager.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/engine/AppealManager.java) | **争议申诉**：限时申诉窗口、自动过期、审核后可触发重赛 |
| [TournamentArchive.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/engine/TournamentArchive.java) | **赛事归档**：JSON持久化存储、按赛事ID索引、支持列表查询和详情加载 |

#### 4. 服务器层 ([server/](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/server))

| 文件 | 说明 |
|------|------|
| [TournamentServer.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/server/TournamentServer.java) | 赛事服务器：管理多个赛事实例、协调客户端连接、广播赛事事件 |
| [TournamentClientHandler.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/tournament/server/TournamentClientHandler.java) | 客户端处理器：解析赛事命令、转发至引擎、返回响应 |

### 🔄 修改的现有文件

| 文件 | 修改内容 |
|------|----------|
| [MessageType.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/common/MessageType.java) | 新增20+赛事消息类型（创建/加入/离开/开始/列表/排名/申诉/归档等） |
| [GameClient.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/client/GameClient.java) | 新增13个赛事命令：`tcreate/tjoin/tleave/tstart/tlist/tinfo/tstandings/tappeal/treview/tarchives/tarchive/thelp` |
| [UIRenderer.java](file:///home/jiangyong/ws/bytedance/solo0601/JY-062/JY-062-4/src/main/java/com/ddz/client/UIRenderer.java) | 新增15个赛事消息渲染方法，包括积分排名表格、对阵分配、掉线通知等中文展示 |

### 🎮 使用流程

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

### ⚡ 核心设计亮点

- **策略模式**：单败淘汰和瑞士轮通过 `PairingStrategy` 接口解耦，易于扩展新赛制
- **观察者模式**：实时比分推送通过 `scoreListeners` 实现，松耦合通知机制
- **三阶段掉线处理**：等待重连 → 判当前局负 → 判整场负，渐进式处理，兼顾公平与效率
- **限时申诉窗口**：自动过期机制 + Timer定时扫描，避免申诉无限挂起
- **Buchholz积分**：瑞士轮使用对手实力分作为排序辅助，提升排名公平性

---

