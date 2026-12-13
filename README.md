# RankBoard

[![License](https://img.shields.io/github/license/halfkite/rankboard)](https://choosealicense.com/licenses/mit/)
[![Modrinth](https://img.shields.io/modrinth/dt/rankboard?color=00AF5C&label=Modrinth%20downloads&logo=modrinth)](https://modrinth.com/project/rankboard)
[![CurseForge](https://img.shields.io/curseforge/dt/1663124?logo=curseforge&label=CurseForge%20downloads&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/rankboard)
[![MC Versions](https://cf.way2muchnoise.eu/versions/For%20MC_1663124_all.svg)](https://www.curseforge.com/minecraft/mc-mods/rankboard)
[![GitHub](https://img.shields.io/github/downloads/halfkite/rankboard/total?color=161616&label=GitHub%20downloads&logo=github)](https://github.com/halfkite/rankboard/releases)

**English** | [中文](#中文)

## Support & Dependencies

### Minecraft 1.21–26.4 on Fabric & NeoForge

| Name | Type | Link | Notes |
| --- | --- | --- | --- |
| Fabric Loader | Required for Fabric | [Official](https://fabricmc.net/use/installer/) | `0.15.11+` for 1.21.x; `0.19.x` for 26.1–26.3, `0.20.1+` for 26.4 |
| Fabric API | Required for Fabric | [Official](https://fabricmc.net/) | Match the target Minecraft version |
| NeoForge | Required for NeoForge | [Official](https://neoforged.net/) | Install for the matching game version |
| Java | Required | — | Java 21+ for 1.21–1.21.11; Java 25+ for 26.1–26.4 |

## Documentation

- [English documentation](docs/rankboard_en.md) · [English Wiki](docs/wiki_en.md)
- [中文完整文档](docs/rankboard.md) · [中文 Wiki](docs/wiki_zh.md)
- [Changelog / 更新日志](CHANGELOG.md)

## Download

- [Modrinth](https://modrinth.com/project/rankboard)
- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/rankboard)
- [GitHub Releases](https://github.com/halfkite/rankboard/releases/latest)

The layout of this page is inspired by [Carpet-Igny-Addition](https://github.com/liuyuexiaoyu1/Carpet-Igny-Addition).

---

## English

RankBoard is a server-side leaderboard mod for Fabric and NeoForge. Players do not need any client-side mod to view and filter server leaderboards via the vanilla scoreboard sidebar, clickable chat menu, or built-in web dashboard.

[RankBoard 2.3.0](https://github.com/halfkite/rankboard/releases/tag/2.3.0)　|　[Changelog](CHANGELOG.md)　|　[English documentation](docs/rankboard_en.md)　|　[English Wiki](docs/wiki_en.md)　|　[中文文档](docs/rankboard.md)

### Features

- **Command completion** — Press Tab to choose a period and metric. Operators can run `/leaderboard whitelist setup` to choose a filter and see the matching commands.
- **20 Metrics × 5 Periods**: Tracks playtime (`playtime`), blocks placed (`placed`), blocks mined (`mined`), deaths (`deaths`), 64-bit elytra flight (`elytra`), food consumed (`food`), jumps (`jumps`), kills (`kills`), damage taken (`damage`), damage dealt (`dealt`), PvP (`pvp`), breeding (`breeding`), villager trades (`trades`), fishing (`fishing`), items dropped (`dropped`), items picked up (`picked`), items crafted (`crafted`), redstone components (`redstone`), AFK time (`afk`), and bedrock broken (`bedrock`), all supporting `daily` / `weekly` / `monthly` / `yearly` / `all` periods.
- **Event-Driven Live Indexing & Low Overhead**: `2.1.0` introduces `StatHandlerMixin` and `LiveStatIndex` to maintain aggregate metrics such as Redstone Builder with O(1) incremental updates on stat writes and dirty-bitmask refreshes, eliminating per-tick full scans alongside hot-path caching and greatly reduced cross-version reflection.
- **In-Game Experience & Name Colors**: Personal single-metric/overview sidebars, server-wide shared sidebars, auto-carousel, and join restoration; look-up + sneak shortcut menu, clickable menu, `/leaderboard intro`, and `true` / `false` / `scoreboard-only` name-color modes.
- **Built-In Web Leaderboard**: Supports standalone ports or same-port relays, offering date-range queries, online filtering, custom themes, avatar caching, multi-server switching, and IP rate-limit protection.
- **Offline Stats & Cache Auditing**: Asynchronously scans vanilla `world/stats/*.json` with rate limiting, automatically persists online player data before server shutdown, and supports `/leaderboard cache compare` to re-diff historical caches and confirm per-player or full updates.

### Quick Start

```text
/leaderboard                            Open the clickable leaderboard menu
/leaderboard intro                      View rules and descriptions for all leaderboards
/leaderboard mine                       Check all your personal stat scores
/leaderboard display show all playtime  Show the all-time playtime sidebar
/leaderboard help                       View grouped command help
```

See the [full English documentation](docs/rankboard_en.md) and [English Wiki](docs/wiki_en.md) for more commands, configuration options, and in-game operations.

---

## 中文

### 支持与依赖

#### 支持 1.21–26.4 Fabric 与 NeoForge

| 名称 | 类型 | 链接 | 备注 |
| --- | --- | --- | --- |
| Fabric Loader | Fabric 必须 | [官方](https://fabricmc.net/use/installer/) | 1.21.x 使用 `0.15.11+`；26.1–26.3 使用 `0.19.x`，26.4 使用 `0.20.1+` |
| Fabric API | Fabric 必须 | [官方](https://fabricmc.net/) | 与目标 Minecraft 版本匹配 |
| NeoForge | NeoForge 必须 | [官方](https://neoforged.net/) | 安装对应游戏版本 |
| Java | 必须 | — | 1.21–1.21.11 需要 Java 21+；26.1–26.4 需要 Java 25+ |

RankBoard 是一个面向 Fabric 与 NeoForge 的服务端排行榜模组。玩家无需安装客户端模组，即可通过原版计分板侧边栏、聊天栏菜单以及内置网页看板查看与筛选服务器排行榜。

[RankBoard 2.3.0](https://github.com/halfkite/rankboard/releases/tag/2.3.0)　|　[更新日志](CHANGELOG.md)　|　[完整中文文档](docs/rankboard.md)　|　[中文 Wiki](docs/wiki_zh.md)　|　[English documentation](docs/rankboard_en.md)

### 功能简介

- **指令补全** — 按 Tab 选择周期和榜单。管理员输入 `/leaderboard whitelist setup` 选择筛选方式，聊天栏会显示对应的用法和指令。
- **20 项统计 × 5 种周期**：涵盖在线时长（`playtime`）、放置（`placed`）、挖掘（`mined`）、死亡（`deaths`）、64 位鞘翅飞行（`elytra`）、干饭（`food`）、跳跃（`jumps`）、击杀（`kills`）、受伤（`damage`）、输出（`dealt`）、PvP（`pvp`）、繁殖（`breeding`）、交易（`trades`）、钓鱼（`fishing`）、丢弃（`dropped`）、拾取（`picked`）、合成（`crafted`）、红石大蛇（`redstone`）、摸鱼时长（`afk`）和破基岩（`bedrock`），均支持 `daily` / `weekly` / `monthly` / `yearly` / `all` 周期
- **事件驱动实时索引与低开销**：`2.1.0` 引入 `StatHandlerMixin` 与 `LiveStatIndex`，在统计写入时以 O(1) 增量维护红石大蛇榜等聚合指标并按脏位刷新，消除每 tick 全量遍历；兼顾热路径缓存并大幅削减跨版本反射
- **游戏内体验与名称着色**：支持个人单榜/总览、全服共享榜、自动轮播与进服恢复；支持抬头+潜行快捷菜单、可点击菜单、`/leaderboard intro` 榜单介绍以及 `true` / `false` / `scoreboard-only` 三种名字颜色模式
- **内置网页排行榜**：支持独立端口或同端口中继，提供日期范围查询、在线筛选、主题配色、头像缓存、多服务器切换与 IP 限流保护
- **离线统计与缓存校验**：异步限速扫描原版 `world/stats/*.json`，停服前自动持久化在线玩家数据，并支持 `/leaderboard cache compare` 重新比对历史缓存并按单人或全量确认应用差异

### 快速上手

```text
/leaderboard                            打开可点击的排行榜菜单
/leaderboard intro                      查看所有榜单计算规则与说明
/leaderboard mine                       查询自己的全部统计分数
/leaderboard display show all playtime  显示个人总计在线榜侧边栏
/leaderboard help                       查看分组指令帮助
```

更多命令、配置项和游戏内操作说明请参阅[完整中文文档](docs/rankboard.md)与[中文 Wiki](docs/wiki_zh.md)
