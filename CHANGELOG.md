# Changelog

## 2.3.0

### 中文

**新增 Minecraft 26.4 支持，重构排行榜指令，修复两处服务端崩溃。**

- **白名单引导**　管理员使用 `/leaderboard whitelist setup` 选择服务器白名单、模组白名单或无白名单后，聊天栏会显示对应指令和操作提示。点击添加或移除可预填指令，补上玩家名或 UUID 后再确认。原版名单可能影响进服权限，模组名单只影响 RankBoard。
- **状态与历史统计**　使用 `/leaderboard whitelist help` 重新打开引导，使用 `/leaderboard whitelist status` 查看实际筛选方式。两份名单同时开启时取交集。手动编辑模组名单后用 `/leaderboard whitelist mod reload`，补读离线统计用 `/leaderboard cache reload`。
- **指令补全**　周期、榜单和开关支持 Tab 补全，榜单提示会显示自定义名称。保留 `/leaderboard modwhitelist` 和原有开关别名。在 26.4 对比测试中，普通玩家可见的 RankBoard 命令节点从 342 个降至 32 个。
- **崩溃修复**　修复 1.21.1 真人进服时获取指令源导致的崩溃（[#7](https://github.com/halfkite/rankboard/issues/7)），以及 26.2 切换榜单时设置队伍颜色导致的崩溃（[#6](https://github.com/halfkite/rankboard/issues/6)）。

**升级提示**　请按加载器和游戏版本选择一个 JAR，替换旧包。1.21–1.21.1 与 1.21.2–1.21.4 已分包，26.2 也有独立包。26.4 需要 Java 25，Fabric 使用 Loader 0.20.1+ 和对应版本的 Fabric API，NeoForge 使用 26.4.0.25-beta 或更高的 26.4 版本。

### English

**Minecraft 26.4 support, a smaller command tree and two server crash fixes.**

- **Whitelist guide**　Run `/leaderboard whitelist setup` to select the vanilla whitelist, the RankBoard list or neither. Chat shows the relevant commands. Click add or remove to prefill a command, then enter a player and confirm. Editing the vanilla list can affect server access.
- **Filter status and history**　Use `/leaderboard whitelist help` to reopen the guide and `/leaderboard whitelist status` to see the active filters. Players must match both lists when both are enabled. Use `/leaderboard whitelist mod reload` after editing the list file and `/leaderboard cache reload` to scan offline statistics.
- **Tab completion**　Complete periods, metrics and switches with Tab. Suggestions respect custom metric names. Existing switch aliases and `/leaderboard modwhitelist` still work. In a 26.4 comparison, the RankBoard command tree for regular players shrank from 342 nodes to 32.
- **Server fixes**　Fixed crashes when players joined 1.21.1 servers ([#7](https://github.com/halfkite/rankboard/issues/7)) and when switching leaderboards changed team colors on 26.2 ([#6](https://github.com/halfkite/rankboard/issues/6)).

**Upgrading**　Replace the old JAR with one matching your loader and game version. Choose separate builds for 1.21–1.21.1, 1.21.2–1.21.4 and 26.2. For 26.4, use Java 25 with Fabric Loader 0.20.1+ and matching Fabric API, or NeoForge 26.4.0.25-beta or later in the 26.4 series.

## 2.2.0

### 中文
- **零反射多版本预处理架构**：参考 `Carpet-FGA-Addition` 重构模组工程，由统一官方 Mojang 映射源码树（`src/main/java`）配合编译期 `//#if` 预处理指令（`MC`、`FABRIC`、`NEOFORGE`）直接面向目标版本生成无反射调用，移除重复 Yarn 源码、`unified/` 与 `neoforge/` 过渡子工程，以及全部 18 个残留的反射 / `MethodHandle` / `Class.forName` 兼容与桥接文件；全量 32 个生产 Java 文件实现 **0 反射**，并由 `scripts/check-zero-reflection.py` 在 CI 强制门禁校验。
- **6 组 API 断点 × 双加载器（12 个精简 JAR）**：分别为 Fabric 与 NeoForge 生成对应版本区间的轻量独立包（`rankboard-2.2.0+<loader>+mc<range>.jar`，每包仅 78 个 class，无嵌套 `META-INF/jars/`），覆盖 `1.21–1.21.4`、`1.21.5–1.21.8`、`1.21.9–1.21.10`、`1.21.11`（Java 21+）与 `26.1–26.2`、`26.3`（Java 25+）。
- **自动化 12 包 CI 与多平台发布流程**：更新 `.github/workflows/build.yml` 与 `.github/workflows/release.yml`，自动校验零反射、并行前检查并通过 `buildAllVersions` 产出全部 12 个 JAR，上传至 GitHub Release 后按精确加载器与 Minecraft 版本范围逐一发布到 Modrinth 与 CurseForge。
- **构建与实机冒烟验证**：通过全部 12 个 JAR 的布局与字节码检查，并完成 Fabric（`1.21.1`、`1.21.4`、`1.21.5`、`1.21.8`、`1.21.9`、`1.21.10`、`1.21.11`、`26.1.2`、`26.2`、`26.3`）与 NeoForge（`1.21.4`、`1.21.5`、`1.21.10`、`1.21.11`、`26.1.2`、`26.3`）边界版本的开服、网页看板及进服/离线目录功能回归测试。

### English
- **Zero-Reflection Multi-Version `preprocess` Architecture**: Refactored the project after `Carpet-FGA-Addition` onto a single official Mojang-mapped source tree (`src/main/java`) using compile-time `//#if` preprocessing (`MC`, `FABRIC`, `NEOFORGE`). Eliminated duplicate Yarn sources, `unified/`, `neoforge/`, and all 18 remaining reflection / `MethodHandle` / `Class.forName` compat and bridge files—achieving **zero reflection** across all 32 production Java files, enforced in CI by `scripts/check-zero-reflection.py`.
- **6 API-Breakpoint Groups × 2 Loaders (12 Clean JARs)**: Builds lightweight, dedicated artifacts (`rankboard-2.2.0+<loader>+mc<range>.jar`, 78 classes each, zero nested `META-INF/jars/`) for both Fabric and NeoForge covering `1.21–1.21.4`, `1.21.5–1.21.8`, `1.21.9–1.21.10`, `1.21.11` (Java 21+), and `26.1–26.2`, `26.3` (Java 25+).
- **Automated 12-Target CI & Multi-Platform Publishing**: Updated `.github/workflows/build.yml` and `.github/workflows/release.yml` to enforce zero reflection, run `buildAllVersions`, attach all 12 JARs to the GitHub Release, and publish each package with its exact loader and Minecraft game versions to Modrinth and CurseForge.
- **Verification**: Audited all 12 artifacts (classfile versions Java 21 / Java 25, Fabric 1.21.x refmaps, clean metadata) and verified server startup, web dashboard, and feature/offline-directory regressions on boundary versions for Fabric (`1.21.1`, `1.21.4`, `1.21.5`, `1.21.8`, `1.21.9`, `1.21.10`, `1.21.11`, `26.1.2`, `26.2`, `26.3`) and NeoForge (`1.21.4`, `1.21.5`, `1.21.10`, `1.21.11`, `26.1.2`, `26.3`).

## 2.1.0

### 中文
- **事件驱动的实时统计索引（解决每 Tick 轮询卡顿）**：新增 `StatHandlerMixin` 与 `LiveStatIndex`，在 Minecraft 写入玩家统计时以 O(1) 增量维护红石大蛇榜（`REDSTONE_PLACED`）、干饭榜、放置榜、挖掘榜、扔东西榜、捡东西榜、合成榜的实时汇总并通过脏位掩码通知刷新，消除原先每 tick 全量遍历玩家与注册表的性能瓶颈；非 Mixin 环境自动回退到预解析数组的 20-tick 轮询。在 MC 26.3 20 假人混合榜单压测中，活跃 tick 平均耗时从 `16.92 ms` 降至 `3.10 ms`（-81.7%），P95 从 `23.43 ms` 降至 `5.68 ms`，峰值从 `54.74 ms` 降至 `15.80 ms`。
- **高频 Tick 热路径优化**：为 `LeaderboardState.get` 增加单槽位服务端缓存并在停服时清理；`LeaderboardReadScope` 改为按需延迟分配缓存表；`RuntimeMetricTracker` 合并玩家状态表、非滑翔时跳过世界查询、无待刷增量时跳过刷盘，并优化破基岩扫描（复用可变坐标与原始整数距离平方）；`handleLookUpSneakMenu` 先判潜行与仰角再取状态；`PlayerCompat.isFake` 使用 `ClassValue` 缓存。
- **大幅削减与消除反射**：在 `ComponentLookupCompat`、`RegistryKeyCompat`、`StatCompat`、26.x `CommandPermissionCompat` / `PlayerDirectoryCompat` / `ProfileCompat` 以及 `UniversalBridge` 热路径中完全移除反射；在 1.21–1.21.11 跨补丁兼容层（`NbtCompat`、`TextCompat`、`PersistentStateCompat*`、`ProfileCompat`、`PlayerCompat`、`PlayerCommandSourceCompat`、`PlayerDirectoryBridge`、`PlayerNameColors`、`CommandPermission*`）中优先直调并改用一次性 `MethodHandle` / `ClassValue` 与延迟加载内部类，删除废弃的 `FlightMetricTracker`。
- **跨版本兼容性修复与全矩阵验证**：隔离 1.21.4 旧版 `PersistentState` 与 `TextCompat` 静态类初始化，修复 1.21.5–1.21.11 启动 `NoClassDefFoundError`；移除 MC 26.3 中已删除的 `ChatFormatting.isColor()` 调用，改用 `TeamColor` 枚举映射；完成 Fabric 与 NeoForge 共 34 个版本组合（1.21–1.21.11、26.1–26.3）全量启动测试及代表版本真服功能回归。

### English
- **Event-Driven Live Stat Tracking (Fixes Per-Tick Polling Lag)**: Added `StatHandlerMixin` and `LiveStatIndex` to maintain O(1) incremental per-player totals and a dirty-metric bitmask whenever Minecraft updates stats—covering Redstone Builder (`REDSTONE_PLACED`), Food, Placed, Mined, Dropped, Picked Up, and Crafted—eliminating per-tick full player/registry polling (with an automatic 20-tick pre-resolved array fallback when Mixin is unavailable). In a 20-fake-player mixed-metric benchmark on MC 26.3, active tick mean time dropped from `16.92 ms` to `3.10 ms` (-81.7%), P95 from `23.43 ms` to `5.68 ms`, and max from `54.74 ms` to `15.80 ms`.
- **Per-Tick Hot-Path Optimizations**: Added a single-slot server cache to `LeaderboardState.get` (cleared on server stop); made `LeaderboardReadScope` allocate lookup maps lazily; merged `RuntimeMetricTracker` player state maps, skipped world lookups when not gliding, skipped empty flushes, and optimized bedrock scanning with mutable block positions and squared integer distances; guarded `handleLookUpSneakMenu` with sneak/pitch checks first; cached `PlayerCompat.isFake` via `ClassValue`.
- **Reflection Elimination & Minimization**: Completely removed reflection from `ComponentLookupCompat`, `RegistryKeyCompat`, `StatCompat`, 26.x `CommandPermissionCompat` / `PlayerDirectoryCompat` / `ProfileCompat`, and the `UniversalBridge` fast path. Replaced repeated reflective lookups across 1.21–1.21.11 compatibility layers (`NbtCompat`, `TextCompat`, `PersistentStateCompat*`, `ProfileCompat`, `PlayerCompat`, `PlayerCommandSourceCompat`, `PlayerDirectoryBridge`, `PlayerNameColors`, `CommandPermission*`) with direct fast paths, one-time `MethodHandle`/`ClassValue` caches, and lazy legacy holders. Removed unused `FlightMetricTracker`.
- **Cross-Version Fixes & Full Matrix Verification**: Isolated legacy `PersistentState` and `TextCompat` types into lazy inner holders to fix `NoClassDefFoundError` on 1.21.5–1.21.11; replaced removed `ChatFormatting.isColor()` in MC 26.3 with `TeamColor` enum mapping. Verified startup across all 34 Fabric and NeoForge combinations (`1.21–1.21.11`, `26.1–26.3`) plus real-server functional regressions on representative versions.

## 2.0.0

- Fabric 与 NeoForge 合并为一个直接构建的 JAR，支持 Minecraft 1.21、1.21.1–1.21.11，以及 26.1、26.1.1、26.1.2、26.2、26.3；文件名移除加载器组合后缀。
- 新增启动时加载器与游戏版本识别，隔离各平台实现与 Mixin，旧版 Java 21 加载器可安全扫描统一包。
- 增加榜单缓存重读和差异比较，支持查看玩家差异、确认后应用单玩家或全部新结果，并检查数据是否已过期。
- 优化统计读取与榜单刷新，复用同一刷新周期的统计结果，减少重复计算和反射；缓存异步写入，停服前保存在线玩家最终数据。
- 修复 NeoForge 生命周期初始化与停服保存，并补充假人反复加入/退出、榜单发包和多版本启动回归。
- 更新单 JAR 自动构建流程，推送和拉取请求只构建统一产物。

## 1.10.11

- 补齐 Fabric 26.x 与 NeoForge 各版本的功能：繁殖榜、摸鱼榜、破基岩榜及配置、个人进服菜单开关、同端口网页服务器中继、OP 切服名称提醒，以及分组帮助和语言说明。
- 明确名字颜色模式：`true` 同步排行榜、聊天、TAB 和头顶名牌；`false` 全部关闭；`scoreboard-only` 仅在排行榜内着色，方便与名字颜色模组共存。
- 对齐 Fabric 1.21.x、Fabric 26.x、NeoForge 1.21.x 和 NeoForge 26.x 的配置、指令、榜单顺序、语言及运行时统计功能。
- 自动构建新增跨版本功能清单检查，并增加多版本服务端启动及网页连通性回归。

## 1.10.10

- Added a simple join experience by default: regular players see one clickable leaderboard entry; operators retain their administration controls, and help documents the mode switch.
- Fixed scoreboard refresh flicker by updating only changed rows instead of recreating the whole display.
- Extended flight-distance tracking beyond the integer limit, standardized kilometer display, and added an operator command for editing leaderboard values during testing.
- Consolidated Fabric and NeoForge builds into one direct JAR per supported family (`1.21.x` and `26.x`) and added non-publishing CI builds for pushes and pull requests.

## 1.10.6

- Fixed cross-patch Minecraft API linkage for the single 1.21.x Fabric and NeoForge JARs, including player profile/avatar data, persistent state, NBT, component lookup, command permissions, registry identifiers, and statistics.
- Simplified the join leaderboard prompt for regular players to one clickable “Expand leaderboard info” button. Operators keep the detailed join menu and its whitelist, scoreboard cleanup, language, and administration controls.
- Updated the all-version compatibility audit and added isolated server/player-join smoke checks for supported version families.
