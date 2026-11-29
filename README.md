# RankBoard

[![License](https://img.shields.io/github/license/halfkite/rankboard)](https://choosealicense.com/licenses/mit/)
[![Modrinth](https://img.shields.io/modrinth/dt/rankboard?color=00AF5C&label=Modrinth%20downloads&logo=modrinth)](https://modrinth.com/project/rankboard)
[![CurseForge](https://img.shields.io/curseforge/dt/1663124?logo=curseforge&label=CurseForge%20downloads&color=f16436)](https://www.curseforge.com/minecraft/mc-mods/rankboard)
[![MC Versions](https://cf.way2muchnoise.eu/versions/For%20MC_1663124_all.svg)](https://www.curseforge.com/minecraft/mc-mods/rankboard)
[![GitHub](https://img.shields.io/github/downloads/halfkite/rankboard/total?color=161616&label=GitHub%20downloads&logo=github)](https://github.com/halfkite/rankboard/releases)

**中文** | [English](#english)

## 依赖

| 名称 | 类型 | 链接 | 备注 |
| --- | --- | --- | --- |
| Fabric Loader | Fabric 必须 | [官方](https://fabricmc.net/use/installer/) | 1.21.x 使用 `0.15.11+`；26.x 使用 `0.19.x` |
| Fabric API | Fabric 必须 | [官方](https://fabricmc.net/) | 与目标 Minecraft 版本匹配 |
| NeoForge | NeoForge 必须 | [官方](https://neoforged.net/) | 安装对应游戏版本 |
| Java | 必须 | — | 1.21–1.21.11 需要 Java 21+；26.1–26.3 需要 Java 25+ |

## 版本支持

从 `2.0.0` 起，RankBoard 通过单一统一 JAR（`rankboard-2.1.0+mc1.21-26.3.jar`）同时支持 Fabric 与 NeoForge 的所有受支持版本，内部按加载器与 API 版本自动隔离实现，不嵌套子 JAR（无 `META-INF/jars/`），无需在客户端安装模组。

| 加载器 | 游戏版本 | Java 要求 | 最新 RankBoard | 交付产物 |
| --- | --- | --- | --- | --- |
| Fabric | 1.21–1.21.11 | Java 21+ | 2.1.0 | `rankboard-2.1.0+mc1.21-26.3.jar` |
| Fabric | 26.1、26.1.1、26.1.2、26.2、26.3 | Java 25+ | 2.1.0 | `rankboard-2.1.0+mc1.21-26.3.jar` |
| NeoForge | 1.21–1.21.11 | Java 21+ | 2.1.0 | `rankboard-2.1.0+mc1.21-26.3.jar` |
| NeoForge | 26.1、26.1.1、26.1.2、26.2、26.3 | Java 25+ | 2.1.0 | `rankboard-2.1.0+mc1.21-26.3.jar` |

## 文档

- [中文完整文档](docs/rankboard.md) · [中文 Wiki](docs/wiki_zh.md)
- [English documentation](docs/rankboard_en.md) · [English Wiki](docs/wiki_en.md)
- [更新日志 / Changelog](CHANGELOG.md)

## 下载

- [Modrinth](https://modrinth.com/project/rankboard)
- [CurseForge](https://www.curseforge.com/minecraft/mc-mods/rankboard)
- [GitHub Releases](https://github.com/halfkite/rankboard/releases/latest)

介绍页面的布局参考了 [Carpet-Igny-Addition](https://github.com/liuyuexiaoyu1/Carpet-Igny-Addition)。

---

## 中文

RankBoard 是一个面向 Fabric 与 NeoForge 的服务端排行榜模组。玩家无需安装客户端模组，即可通过原版计分板侧边栏、聊天栏菜单以及内置网页看板查看与筛选服务器排行榜。

当前版本：`2.1.0`（单包双加载器 `rankboard-2.1.0+mc1.21-26.3.jar`）　|　[更新日志](CHANGELOG.md)　|　[完整中文文档](docs/rankboard.md)　|　[中文 Wiki](docs/wiki_zh.md)　|　[English documentation](docs/rankboard_en.md)

### 功能简介

- **单包全兼容**：一个 `rankboard-2.1.0+mc1.21-26.3.jar` 覆盖 Fabric 与 NeoForge 的 34 个版本组合（1.21–1.21.11 与 26.1–26.3）
- **20 项统计 × 5 种周期**：涵盖在线时长（`playtime`）、放置（`placed`）、挖掘（`mined`）、死亡（`deaths`）、64 位鞘翅飞行（`elytra`）、干饭（`food`）、跳跃（`jumps`）、击杀（`kills`）、受伤（`damage`）、输出（`dealt`）、PvP（`pvp`）、繁殖（`breeding`）、交易（`trades`）、钓鱼（`fishing`）、丢弃（`dropped`）、拾取（`picked`）、合成（`crafted`）、红石大蛇（`redstone`）、摸鱼时长（`afk`）和破基岩（`bedrock`），均支持 `daily` / `weekly` / `monthly` / `yearly` / `all` 周期
- **事件驱动实时索引与低开销**：`2.1.0` 引入 `StatHandlerMixin` 与 `LiveStatIndex`，在统计写入时以 O(1) 增量维护红石大蛇榜等聚合指标并按脏位刷新，消除每 tick 全量遍历；兼顾热路径缓存并大幅削减跨版本反射
- **游戏内体验与名称着色**：支持个人单榜/总览、全服共享榜、自动轮播与进服恢复；支持抬头+潜行快捷菜单、可点击菜单、`/leaderboard intro` 榜单介绍以及 `true` / `false` / `scoreboard-only` 三种名字颜色模式
- **内置网页排行榜**：支持独立端口或同端口中继，提供日期范围查询、在线筛选、主题配色、头像缓存、多服务器切换与 IP 限流保护
- **离线统计与缓存校验**：异步限速扫描原版 `world/stats/*.json`，停服前自动持久化在线玩家数据，并支持 `/leaderboard cache compare` 重新比对历史缓存并按单人或全量确认应用差异

### 安装

1. 安装目标 Minecraft 版本对应的 Fabric（需搭配 Fabric API）或 NeoForge；1.21 系列需要 Java 21+，26.x 系列需要 Java 25+。
2. 将统一的 `rankboard-2.1.0+mc1.21-26.3.jar` 放入服务端 `mods/` 目录（如有旧版 RankBoard JAR，请先删除，保持 `mods/` 内仅有一份）。
3. 启动一次服务端自动生成 `config/rankboard/` 配置目录；编辑配置后重启，或执行 `/leaderboard config reload` 重载。

### 快速上手

```text
/leaderboard                            打开可点击的排行榜菜单
/leaderboard intro                      查看所有榜单计算规则与说明
/leaderboard mine                       查询自己的全部统计分数
/leaderboard display show all playtime  显示个人总计在线榜侧边栏
/leaderboard help                       查看分组指令帮助
```

更多命令、配置项和游戏内操作说明请参阅[完整中文文档](docs/rankboard.md)与[中文 Wiki](docs/wiki_zh.md)。

### 构建

构建统一单包需要安装 **JDK 21**、**JDK 25** 与 **Node.js 22**：

```text
pwsh -File scripts/build-unified.ps1
```

产物位于 `unified/build/libs/rankboard-<version>+mc1.21-26.3.jar`，单个 JAR 同时兼容 Fabric 与 NeoForge 的 Minecraft 1.21–1.21.11 及 26.1–26.3。如需运行单模块开发构建，可执行 `gradlew.bat build`（产物位于 `build/libs/`）。

### GitHub Actions 发布

推送到 `main` 或创建面向 `main` 的 Pull Request 时，`.github/workflows/build.yml` 会构建并校验统一单包 `rankboard-<version>+mc1.21-26.3.jar` 并保存为 Actions 构建产物，不会发布到 Modrinth 或 CurseForge。正式发布时，创建并发布 GitHub Release（例如标签 `2.1.0`）后，自动发布工作流会从该标签构建并发布：

- `.github/workflows/release.yml`：构建并发布统一单包 `rankboard-<version>+mc1.21-26.3.jar`（同时支持 Fabric 与 NeoForge 1.21–26.3）。

发布工作流会从 `CHANGELOG.md` 提取对应版本的双语更新说明，将统一 JAR 上传到 GitHub Release，并同步发布到 Modrinth 与 CurseForge。需要重跑或补发某个已有 Release 时，可在 **Actions → Publish RankBoard → Run workflow** 中填写 Release 标签与发布目标（`all`、`github`、`modrinth`、`curseforge`）。

发布前需要在仓库 **Settings → Secrets and variables → Actions** 添加以下 Secrets：

- `MODRINTH_TOKEN`：Modrinth 项目令牌
- `CURSEFORGE_TOKEN`：CurseForge 作者 API 令牌

可选的 Repository Variables：`MODRINTH_PROJECT_ID`、`CURSEFORGE_PROJECT_ID`。未设置时使用 RankBoard 的默认项目 ID。

GitHub Release 使用工作流自带的 `GITHUB_TOKEN`。令牌不会写入源码；Release 的预发布状态会自动映射为 Modrinth/CurseForge 的 Beta，否则按正式版发布。

---

## English

RankBoard is a server-side leaderboard mod supporting Fabric and NeoForge. Players do not need a client-side mod to browse rankings via vanilla sidebar scoreboards, clickable chat menus, or the built-in web dashboard.

Current release: `2.1.0` (single universal JAR `rankboard-2.1.0+mc1.21-26.3.jar`)　|　[Changelog](CHANGELOG.md)　|　[English documentation](docs/rankboard_en.md)　|　[English Wiki](docs/wiki_en.md)　|　[中文文档](docs/rankboard.md)

### Highlights

- **One Universal JAR**: A single `rankboard-2.1.0+mc1.21-26.3.jar` supports all 34 Fabric and NeoForge combinations (`1.21–1.21.11` and `26.1–26.3`) with startup platform isolation and zero nested JARs (`META-INF/jars/`).
- **20 Metrics × 5 Periods**: Tracks `playtime`, `placed`, `mined`, `deaths`, 64-bit `elytra` distance, `food`, `jumps`, `kills`, `damage`, `dealt`, `pvp`, `breeding`, `trades`, `fishing`, `dropped`, `picked`, `crafted`, `redstone`, `afk`, and `bedrock` across `daily`, `weekly`, `monthly`, `yearly`, and `all`.
- **Event-Driven O(1) Live Tracking**: Introduced in `2.1.0` via `StatHandlerMixin` and `LiveStatIndex` to maintain incremental per-player totals and dirty bitmasks when vanilla stats change, eliminating per-tick full-registry polling while caching hot paths and minimizing reflection.
- **In-Game Experience & Name Colors**: Personal, server-wide, and carousel sidebars with join restoration; look-up + Shift shortcut, clickable menu, `/leaderboard intro`, and `true` / `false` / `scoreboard-only` name-color modes.
- **Built-In Web Dashboard**: Standalone port or same-port relay with date ranges, online filtering, custom themes, cached player avatars, multi-server switcher, and progressive IP rate limiting.
- **Offline Data & Cache Comparison**: Rate-limited background scanning of vanilla `world/stats/*.json`, async cache persistence with pre-shutdown online saves, and `/leaderboard cache compare` for auditing and selectively applying re-read diffs.

### Installation

1. Install Fabric (plus matching Fabric API) or NeoForge for your target Minecraft version. Java 21+ is required for `1.21–1.21.11`; Java 25+ is required for `26.1–26.3`.
2. Drop the single `rankboard-2.1.0+mc1.21-26.3.jar` into your server's `mods/` directory (remove any older RankBoard JARs so only one remains).
3. Start the server once to generate `config/rankboard/`. Restart after editing config files, or run `/leaderboard config reload`.

### Quick Start

```text
/leaderboard                            Open the clickable ranking menu
/leaderboard intro                      Inspect metric rules and calculation details
/leaderboard mine                       Show your personal scores
/leaderboard display show all playtime  Show the playtime sidebar
/leaderboard help                       Show grouped command help
```

See the [full English documentation](docs/rankboard_en.md) and [English Wiki](docs/wiki_en.md) for all commands, configuration keys, and web setup details.

### Building

Building the single universal dual-loader JAR requires **JDK 21**, **JDK 25**, and **Node.js 22**:

```text
pwsh -File scripts/build-unified.ps1
```

The output at `unified/build/libs/rankboard-<version>+mc1.21-26.3.jar` is a single universal JAR that runs on both Fabric and NeoForge across Minecraft `1.21–1.21.11` and `26.1–26.3`. For single-target local development builds, run `gradlew.bat build` (outputs go to `build/libs/`).

### GitHub Actions publishing

Pushes to `main` and pull requests targeting `main` run `.github/workflows/build.yml`, which builds and validates the single unified `rankboard-<version>+mc1.21-26.3.jar` as a CI artifact without publishing externally. For an actual release, create and publish a GitHub Release (for example, tag `2.1.0`); the automated release workflow builds from that tag:

- `.github/workflows/release.yml` builds and publishes the unified JAR `rankboard-<version>+mc1.21-26.3.jar` (supporting both Fabric and NeoForge for `1.21–26.3`).

The workflow extracts the corresponding release notes from `CHANGELOG.md`, uploads the unified JAR to the existing GitHub Release, and publishes it to Modrinth and CurseForge. To re-run or repair an existing Release, use **Actions → Publish RankBoard → Run workflow** and specify the Release tag and destinations (`all`, `github`, `modrinth`, `curseforge`).

Before publishing, add these repository Actions secrets under **Settings → Secrets and variables → Actions**:

- `MODRINTH_TOKEN`: the Modrinth project token
- `CURSEFORGE_TOKEN`: the CurseForge author API token

Optional repository variables are `MODRINTH_PROJECT_ID` and `CURSEFORGE_PROJECT_ID`. The RankBoard project IDs are used when these variables are omitted.

GitHub Releases use the workflow-provided `GITHUB_TOKEN`. Tokens are never stored in source code. A Release's prerelease flag is mapped to the Beta channel; otherwise the upload is treated as a stable release.
