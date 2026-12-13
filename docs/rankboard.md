# RankBoard 中文文档

**中文** | [English](rankboard_en.md)

## 功能概览

- 请按加载器和游戏版本选择独立的 JAR。26.4 需要 Java 25，Fabric 端使用 Loader 0.20.1 或更高版本及匹配的 Fabric API，NeoForge 端使用 26.4.0.25-beta 或更高版本。
- **20 项统计榜单**：记录在线时间、放置、挖掘、死亡、鞘翅飞行、食物、跳跃、击杀、受伤、伤害输出、PvP、繁殖、交易、钓鱼、丢弃、拾取、合成、红石元件放置、摸鱼时长和破基岩数量。
- **事件驱动实时索引**：通过 `StatHandlerMixin` 与 `LiveStatIndex` 在统计变化时以 O(1) 增量维护实时聚合指标并按脏位刷新，消除每 tick 全量扫描开销。
- **可信周期**：区分完整与部分周期，排除缺失边界或累计值回退的数据；升级后新增榜单从首次可信基线开始。
- **时间周期**：提供 `daily`、`weekly`、`monthly`、`yearly` 和 `all`，方便分别查看短期活动成绩和服务器长期记录。
- **离线数据与缓存对比**：直接读取原版 `world/stats/*.json`，保留离线玩家成绩；支持 `/leaderboard cache compare` 重读缓存、查看玩家差异并确认应用。
- **缓存与后台更新**：首次加载时控制读取速度，避免启动卡顿；之后只检查变化的文件，异步保存缓存并在停服前保存在线玩家最终数据。
- **存档数据目录**：排行榜世界状态保存在 `world/data/rankboard/`；旧的 `world/data/rankboard_leaderboard.dat` 会在启动时安全迁移。
- **游戏内展示**：个人榜、全服榜、轮播榜、`/leaderboard intro` 规则介绍和进服恢复让玩家无需打开网页即可查看排名；抬头加 Shift 可快速打开查询菜单。
- **玩家信息与名字着色**：缓存头像、显示最后在线时间，并支持 `true` / `false` / `scoreboard-only` 三种名字颜色同步模式；已有其他队伍的玩家不会被 RankBoard 抢占头顶名牌效果。
- **网页排行榜**：支持独立端口或同端口中继，提供日期范围、在线筛选、服务器图标、主题配色及多服务器切换，适合分享给不在游戏中的玩家。
- **请求限流**：API 按 IP 逐渐增加冷却时间，防止网页刷新或异常客户端占满服务器资源；图标和静态文件使用独立限制。
- **白名单与计分板清理**：可沿用服务器白名单或使用 RankBoard 独立白名单；可检测并清除其他模组留下的计分板目标，避免争用侧边栏。

## 榜单列表

| 榜单标识 | 默认名称 | 说明 |
| - | - | - |
| `playtime` | 在线榜 | 在线时间（以 h m 格式显示） |
| `placed` | 放置榜 | 放置方块总数 |
| `mined` | 挖掘榜 | 挖掘方块总数 |
| `deaths` | 死亡榜 | 死亡次数 |
| `elytra` | 飞行榜 | 鞘翅飞行距离（64 位累计，以 km 格式显示） |
| `food` | 大胃王榜 | 使用过的食物物品总数 |
| `jumps` | 跳跃榜 | 跳跃次数 |
| `kills` | 击杀榜 | 击杀生物 + 击杀玩家总数 |
| `damage` | 受伤榜 | 受到的伤害（原版值 / 10） |
| `dealt` | 输出榜 | 造成的伤害（原版值 / 10） |
| `pvp` | PvP榜 | 击杀其他玩家数量 |
| `breeding` | 繁殖榜 | 成功繁殖动物次数 |
| `trades` | 交易榜 | 与村民交易次数 |
| `fishing` | 钓鱼榜 | 钓到鱼的次数 |
| `dropped` | 丢垃圾榜 | 丢弃物品数量 |
| `picked` | 拾荒榜 | 拾取物品数量 |
| `crafted` | 合成榜 | 合成物品数量 |
| `redstone` | 红石大蛇榜 | 放置红石元件数量 |
| `afk` | 摸鱼榜 | 玩家静止挂机累计时长 |
| `bedrock` | 破基岩榜 | 破坏基岩方块数量 |

`redstone` 统计红石粉、红石火把、中继器、比较器、观察者、活塞、粘性活塞、发射器、投掷器、漏斗、拉杆、绊线钩、标靶、日光传感器、音符盒、红石块、幽匿感测体、校准幽匿感测体、避雷针、陷阱箱、充能铁轨、探测铁轨、激活铁轨、铁轨、讲台、唱片机、钟、红石灯、TNT、大型垂滴叶、合成器、命令方块、连锁命令方块、循环命令方块，以及所有木质按钮、压力板、门、活板门、栅栏门和所有氧化/涂蜡状态的铜灯。

## 时间周期

| 标识 | 说明 |
| - | - |
| `daily` | 每日统计 |
| `weekly` | 每周统计 |
| `monthly` | 每月统计 |
| `yearly` | 每年统计 |
| `all` | 全部累计 |

## 游戏内操作指南

### 进服体验

默认 `join-message-mode=simple`：玩家和 OP 进服时都只看到 **[查看排行榜单相关内容]**，点击执行 `/leaderboard` 后展开查询、榜单、网站和帮助。语言、白名单和其他模组计分板管理提示仍按原权限与设置状态保留，OP 打开菜单后再展示。

OP 可执行 `/leaderboard config set join-message-mode detailed` 恢复原详细进服流程（欢迎语、菜单及已开启的网页提示），执行 `/leaderboard config set join-message-mode simple` 恢复简洁模式；下次进服生效。`join-menu-enabled=false` 仍可关闭进服入口。帮助中的玩家分组说明简洁入口，管理员配置分组说明模式切换。

### 使用排行榜菜单

输入 `/leaderboard` 会弹出可点击的菜单面板：

- **[查询分数]** — 查看自己的全部统计分数
- **[开启榜单] / [关闭榜单]** — 切换自己的客户端侧边栏
- **[开启抬头蹲起] / [关闭抬头蹲起]** — 切换抬头+Shift 打开菜单的功能
- **[轮播]** — 自动轮播当前周期的所有榜单
- **[打开网站]** — 在浏览器中打开网页排行榜
- **[help]** — 查看帮助

菜单下方是所有可用榜单按钮，点击即可将该榜单显示在自己的原版侧边栏上。

### 查看个人分数

```text
/leaderboard mine             查看全部累计分数（总览）
/leaderboard mine all         同上
/leaderboard mine day         查看最近一日分数
/leaderboard mine week        查看最近一周分数
/leaderboard mine month       查看最近一月分数
```

执行后侧边栏会切换为个人总览模式，同时在聊天栏显示每个榜单的分数，底部有可点击的周期切换按钮。

### 侧边栏操作

```text
/leaderboard display show all playtime     显示总计在线榜
/leaderboard display show weekly kills     显示每周击杀榜
/leaderboard display on                    恢复上次关闭前的侧边栏
/leaderboard display off                   关闭自己的侧边栏
```

侧边栏关闭后，再次使用 `display on` 可恢复之前的状态（个人单榜、总览或轮播）。

### 轮播模式

轮播会按设定间隔自动切换显示的榜单（默认 30 秒）。

```text
/leaderboard carousel true      开启轮播
/leaderboard carousel false     关闭轮播
/leaderboard carousel status    查看轮播状态
```

OP 可控制轮播标题是否跟随当前榜单颜色：

```text
/leaderboard carousel color true     标题跟随榜单颜色
/leaderboard carousel color false    标题固定使用青色
/leaderboard carousel color status   查看颜色设置
```

### 抬头+蹲起菜单

默认开启。玩家抬头（视角朝上超过 60 度）并按住 Shift 时会自动弹出排行榜菜单。可以随时关闭：

```text
/leaderboard lookmenu false     关闭自己的抬头蹲起菜单
/leaderboard lookmenu true      重新开启
/leaderboard lookmenu status    查看状态
```

进服时自动弹出的排行榜菜单可以单独关闭，不影响手动输入 `/leaderboard`：

```text
/leaderboard joinmenu false     关闭自己的进服排行榜菜单
/leaderboard joinmenu true      重新开启
/leaderboard joinmenu status    查看个人与全服开关状态
```

### 聊天栏查询排行榜

```text
/leaderboard all playtime               查看总计在线榜（默认前 10 名）
/leaderboard weekly kills 20            查看每周击杀榜前 20 名
/leaderboard monthly mined              查看每月挖掘榜
```

结果包含总和、排名、玩家名和分数，榜单名称和数值会以对应颜色显示。

### 名字颜色同步

开启名字颜色后（默认开启），玩家名字会根据当前查看的榜单变色，影响位置包括排行榜、聊天、TAB 列表和头顶名牌。

```text
/leaderboard namecolor true             全部位置开启
/leaderboard namecolor scoreboard-only  仅排行榜变色
/leaderboard namecolor false            全部关闭
/leaderboard namecolor status           查看当前模式
```

如果同时使用修改聊天名字、TAB 或头顶名牌的其他模组，建议设置为 `scoreboard-only`。
对应主配置项是 `scoreboard-name-color-enabled=scoreboard-only`；修改指令会立即生效并保存。
Fabric 与 NeoForge 的 `1.21.x`、`26.x` 使用相同的三种模式。

渲染模式可选 `legacy`（原版 16 色）或 `rgb`（精确 RGB）：

```text
/leaderboard config set player-name-color-render-mode rgb
```

### 帮助系统

`/leaderboard help` 会显示分组入口，点击可进入详细帮助：

```text
/leaderboard help                       主帮助菜单
/leaderboard help player                玩家常用指令
/leaderboard help scoreboard            计分板相关指令
/leaderboard help web                   网页与配置
/leaderboard help admin                 OP 管理指令（仅 OP）
/leaderboard help config                完整配置说明（仅 OP）
/leaderboard language default <语言>    OP 设置全服默认聊天语言
```

帮助中的每条指令都可以点击直接填入聊天栏。

## 命令

### 玩家指令

| 命令 | 说明 |
| - | - |
| `/leaderboard` | 打开排行榜菜单 |
| `/leaderboard intro` | 查看各榜单统计口径与介绍 |
| `/leaderboard help [分组]` | 获取指令帮助 |
| `/leaderboard <周期> <榜单> [数量]` | 在聊天栏查看排行榜 |
| `/leaderboard mine <all\|day\|week\|month>` | 查询自己的统计分数 |
| `/leaderboard display show <周期> <榜单>` | 显示个人客户端侧边栏 |
| `/leaderboard display on` | 恢复关闭前的客户端侧边栏 |
| `/leaderboard display off` | 关闭个人客户端侧边栏 |
| `/leaderboard carousel <true\|false\|status>` | 控制榜单轮播 |
| `/leaderboard lookmenu <true\|false\|status>` | 控制抬头+蹲起菜单 |
| `/leaderboard joinmenu <true\|false\|status>` | 控制自己的进服排行榜菜单；不影响手动打开 |

### 管理员指令

| 命令 | 说明 |
| - | - |
| `/leaderboard display show <周期> <榜单> <玩家>` | 为指定玩家显示侧边栏 |
| `/leaderboard display off <玩家>` | 关闭指定玩家的侧边栏 |
| `/leaderboard displayfilter <榜单> <true\|false\|status>` | 管理单个榜单是否允许玩家显示 |
| `/leaderboard scoreboard show <周期> <榜单>` | 设置全服共享原版侧边栏 |
| `/leaderboard scoreboard clear` | 关闭全服共享侧边栏 |
| `/leaderboard scoreboard cleanup` | 清理其他模组正在显示的计分板 |
| `/leaderboard scoreboard blocking <true\|false\|status>` | 自动屏蔽其他模组计分板 |
| `/leaderboard whitelist setup` | 选择筛选方式并显示对应指令 |
| `/leaderboard whitelist help` | 再次查看当前方式的用法 |
| `/leaderboard whitelist status` | 显示当前模式，包括双名单取交集 |
| `/leaderboard whitelist mod` | 使用下方 modwhitelist 的增删、列出和重载子命令 |
| `/leaderboard whitelist true` 或 `false` | 仅切换服务器白名单筛选 |
| `/leaderboard botfilter <true\|false\|status>` | 过滤 bot_ 前缀玩家 |
| `/leaderboard customfilter <true\|false\|status>` | 过滤无法识别身份的历史玩家 |
| `/leaderboard onlinefilter <true\|false\|status>` | 只显示当前在线玩家 |
| `/leaderboard modwhitelist add\|remove <name\|UUID>` | 管理 RankBoard 独立白名单 |
| `/leaderboard modwhitelist list\|reload` | 查看或重新读取独立白名单 |
| `/leaderboard recipients <fake-only\|false\|whitelist\|blacklist\|status>` | 控制哪些在线玩家接收个人榜单数据 |
| `/leaderboard cache <status\|reload>` | 查看或重新加载历史统计缓存 |
| `/leaderboard cache compare [玩家]` | 重新读取原版统计并与缓存对比差异，确认后应用单玩家或全量变更 |
| `/leaderboard cache threads <0-256>` | 设置历史扫描线程；0 自动，最多使用 50% 逻辑处理器，并立即并行重新扫描 |
| `/leaderboard cache threads status` | 查看配置值与实际使用的扫描线程数 |
| `/leaderboard lookup <UUID\|whitelist>` | 查询 Mojang UUID 对应的玩家名 |
| `/leaderboard ratelimit clear` | 清空全部网页 IP 限流与累计冷却 |
| `/leaderboard data get <玩家> <榜单>` | 查询玩家当前榜单值（OP；玩家需在线） |
| `/leaderboard data set <玩家> <榜单> <数值>` | 设置 RankBoard 测试覆盖值，不修改原版统计（OP） |
| `/leaderboard data add <玩家> <榜单> <数值>` | 在当前榜单值上增加测试值（OP） |
| `/leaderboard data reset <玩家> <榜单\|all>` | 恢复实际榜单值或清除该玩家全部测试覆盖（OP） |
| `/leaderboard config <list\|reload\|get\|set>` | 查看、修改或重载配置 |
| `/leaderboard lookmenu global <true\|false\|status>` | OP 开关或查询全服抬头+蹲起菜单 |
| `/leaderboard carousel color <true\|false\|status>` | 轮播标题是否跟随榜单颜色 |
| `/leaderboard namecolor <true\|false\|scoreboard-only\|status>` | 设置或查询全服名字颜色模式 |
| `/leaderboard color list` | 列出所有榜单颜色 |
| `/leaderboard color <榜单>` | 打开英中双语的 16 色点击预选菜单 |
| `/leaderboard color <榜单> <颜色名\|#RRGGBB>` | 使用 Tab 补全英文颜色名，或设置自定义 RGB |
| `/leaderboard color reset <榜单\|all>` | 恢复单个或全部默认颜色 |
| `/leaderboard label <榜单> <名称>` | 自定义榜单显示名称 |
| `/leaderboard label list` | 查看所有榜单显示名称 |
| `/leaderboard label reset <榜单\|all>` | 恢复单个或全部默认名称 |
| `/leaderboard webtheme <icon\|blue\|rgb #RRGGBB\|true\|false\|status>` | 设置网页主题模式 |
| `/leaderboard webswitch <name\|weight\|add\|remove\|list\|status>` | 管理网页服务器切换列表 |

测试示例：`/leaderboard data set Steve elytra 9000000000000` 可验证超过原版整数范围的飞行榜格式；测试结束用 `/leaderboard data reset Steve elytra` 恢复真实统计。飞行榜的新增距离现在由 RankBoard 用 64 位累计并保存到世界数据中，旧的原版距离会作为迁移起点。

`true/false` 是推荐的新语法。旧的 `on/off` 和 `enable/disable` 仍作为兼容别名保留。

## 配置

主配置：`config/rankboard/rankboard.properties`

网页配置：`config/rankboard/rankboard-web.properties`

### 主配置

```properties
# --- 历史统计 ---
history-files-per-second=50                 # 每个扫描线程每秒读取的文件数；总上限为此值乘以实际线程数
history-scan-threads=0                      # 扫描线程；0 自动，最多使用 50% 可用处理器

# --- 进服提示 ---
welcome-enabled=true                        # 玩家进服时发送欢迎语
welcome-name=auto                           # 欢迎语服务器名；auto 自动读取
default-language=zh_cn                      # 全服默认聊天语言；新玩家和全服设置后使用
join-menu-enabled=true                      # 玩家进服时换出聊天栏面板
join-message-mode=simple                    # 默认仅显示 [查看排行榜单相关内容]；detailed 恢复详细提示（包含 OP）
join-web-hint-enabled=false                 # 玩家进服时提示网页排行榜地址
website-button-enabled=true                 # 菜单和帮助中是否显示 [打开网站]
web-public-address=                         # 网站按钮地址；留空默认 http://127.0.0.1:8765

# --- 客户端计分板 ---
restore-scoreboard-on-join=true             # 恢复玩家上次选择的客户端计分板
look-up-sneak-menu-enabled=true             # 抬头并按住 Shift 打开排行榜菜单
carousel-enabled=true                       # 允许玩家开启榜单自动轮播
carousel-interval-seconds=30                # 轮播切换间隔，单位秒（范围 3-3600）
carousel-color-follow-metric=true           # 轮播标题跟随当前榜单颜色；false 固定青色
client-scoreboard-show-zero=false           # 显示数值为 0 的玩家
scoreboard-switch-message-enabled=true      # 切换榜单后发送提示消息
scoreboard-name-color-enabled=true          # true=排行榜/聊天/TAB/头顶；false=关闭；scoreboard-only=仅排行榜
player-name-color-render-mode=legacy        # legacy=原版16色；rgb=精确RGB
scoreboard-title-color-enabled=true         # 计分板标题跟随榜单颜色
scoreboard-live-update-enabled=true         # 玩家行为改变统计时实时刷新
scoreboard-live-update-window-seconds=30    # 高频行为检测窗口（范围 1-300）
scoreboard-live-update-threshold=100        # 超过此次数后降低刷新频率（范围 1-100000）
scoreboard-live-update-throttle-seconds=3   # 高频时最短刷新间隔（范围 1-3600）

# --- 玩家筛选 ---
foreign-scoreboard-blocking-mode=ask        # 其他模组计分板屏蔽模式：ask/enabled/disabled
mod-whitelist-enabled=false                 # 只读取 RankBoard 独立白名单中的玩家
scoreboard-recipient-filter=fake-only       # 个人榜单数据接收过滤：fake-only/false/whitelist/blacklist
help-visibility=all                         # 帮助可见范围：all/op/hidden
avatar-cache-enabled=true                   # 缓存进服玩家的皮肤头像
avatar-cache-days=7                         # 头像缓存有效天数（范围 1-365）

# --- 榜单名称 ---
metric-label-food=大胃王榜
metric-label-jumps=跳跃榜
metric-label-mined=挖掘榜
metric-label-placed=放置榜
metric-label-kills=击杀榜
metric-label-pvp=PvP榜
metric-label-deaths=死亡榜
metric-label-trades=交易榜
metric-label-playtime=在线榜
metric-label-elytra=飞行榜
metric-label-fishing=钓鱼榜
metric-label-damage=受伤榜
metric-label-dealt=输出榜
metric-label-dropped=丢垃圾榜
metric-label-picked=拾荒榜
metric-label-crafted=合成榜
metric-label-redstone=红石大蛇榜

# --- 榜单颜色 ---
metric-color-food=#FFAA00
metric-color-jumps=#FF55FF
metric-color-mined=#5555FF
metric-color-placed=#00AAAA
metric-color-kills=#FF5555
metric-color-pvp=#AA0000
metric-color-deaths=#AA0000
metric-color-trades=#55FF55
metric-color-playtime=#55FFFF
metric-color-elytra=#FF55FF
metric-color-fishing=#0000AA
metric-color-damage=#FF5555
metric-color-dealt=#FFAA00
metric-color-dropped=#555555
metric-color-picked=#55FF55
metric-color-crafted=#FFAA00
metric-color-redstone=#FF5555
```

### 网页配置

```properties
# --- 网页监听 ---
host=0.0.0.0                              # 监听地址；0.0.0.0 接受所有连接
port=8765                                 # 监听端口（范围 1-65535）

# --- 网页显示 ---
server-name=auto                           # 网页显示的服务器名；auto 自动读取
website-icon=server-icon.png              # 服务器图标路径
web-default-language=zh_cn                 # 网页默认语言；可选 zh_cn、en_us 或 auto（auto 跟随浏览器）

# --- 网页切换 ---
web-switcher-name=auto                     # 切换按钮名称；auto 使用服务器名（MOTD）+默认游戏模式
web-switcher-weight=100                    # 显示权重；越小越靠前，1 最先显示
web-switcher-peers=                        # 其他 RankBoard 网页地址，逗号分隔
web-switcher-op-hint-enabled=true          # OP 进服时提醒设置唯一切换名称
web-port-fallback-enabled=true             # 端口占用时自动选择下一个空闲端口并注册到本机切换列表

# --- 请求限流 ---
web-data-requests-per-second=1            # 单个 IP 的数据请求基础频率（范围 1-100）
web-icon-request-interval-seconds=3       # 图片请求间隔，单位秒

# --- 网页数据 ---
web-ranking-refresh-interval-seconds=30   # 排行榜数据刷新间隔（范围 1-3600）

# --- 网页主题 ---
web-theme-follow-icon=true                # 从服务器图标自动取色
web-theme-base=auto                       # 基础色；auto 或 #RRGGBB
web-theme-background=auto                 # 背景色
web-theme-surface=auto                    # 面板色
web-theme-primary=auto                    # 主色（按钮、选中项、主要数值）
web-theme-secondary=auto                  # 辅助色（排名、状态强调）
web-theme-text=auto                       # 文字色
web-theme-muted=auto                      # 次要文字色
web-theme-border=auto                     # 边框色
web-theme-success=auto                    # 在线状态色
web-theme-danger=auto                     # 错误警告色
```

`website-icon` 优先读取 `config/rankboard/` 目录内的文件；默认图标不存在时回退到服务端根目录的 `server-icon.png`。绝对路径、越界路径和目录外符号链接都会被拒绝。

可用 `/leaderboard webtheme icon` 启用图标取色、`/leaderboard webtheme blue` 恢复默认蓝色系，或 `/leaderboard webtheme rgb #3F505E` 生成自定义 RGB 色系。

## 白名单

周期、榜单和开关支持 Tab 补全。旧的 on/off、enable/disable 写法仍然有效。执行 `/leaderboard whitelist setup` 后选择模式。服务器模式使用原版名单，修改原版名单可能影响进服。模组模式只筛选 RankBoard，先用 `/leaderboard whitelist mod add Alex` 添加成员。手动编辑名单文件后用 `/leaderboard whitelist mod reload`，补读离线统计用 `/leaderboard cache reload`。无白名单模式仍保留其他筛选条件。

```text
/leaderboard config set mod-whitelist-enabled true
```

白名单文件：`config/rankboard/rankboard-whitelist.json`

```json
[
  {"uuid": "00000000-0000-0000-0000-000000000000"},
  {"name": "PlayerName"}
]
```

启用后，统计文件扫描、缓存、游戏榜单和网页榜单只接受该文件中的玩家。原有服务器 `whitelistOnly` 配置仍然有效；两个白名单同时开启时取交集。

## 网页与限流

默认地址：`http://服务器地址:8765/`

接口示例：

```text
GET /api/rankings?metric=playtime&period=all
GET /api/rankings?metric=kills&period=week
GET /api/rankings?metric=playtime&from=2026-07-16&to=2026-07-20
```

数据接口 `/api/rankings` 和 `/api/site` 共享同一 IP 的 30 秒请求计数。默认每秒 1 次；30 秒内超过 30 次后，固定 30 分钟改为每 5 秒 1 次。图片默认每 3 秒 1 次；30 秒内超过 6 次后，固定 30 分钟改为每 15 秒 1 次。静态网页资源仍为每秒 1 次。

超过限制返回 HTTP `429` 和 `Retry-After`。OP 可以使用 `/leaderboard ratelimit clear` 清除所有累计冷却。

### 语言设置

`/leaderboard language zh_cn` 或 `/leaderboard language en_us` 只改变执行玩家的聊天提示语言。OP 设置自己的语言后会看到“设为全服默认”按钮；点击后执行 `/leaderboard language default <语言>`，将语言写入 `default-language`，并更新在线及已记录的玩家。未单独选择语言的新玩家会使用该默认值。

网页默认语言仍由 `web-default-language` 独立控制；网页访客自己的切换会保存在浏览器中，不会修改服务器配置。

## 多服务器网页切换

多个 RankBoard 网页可通过 `/leaderboard webswitch add <IP|域名|网址>` 加入切换列表。地址未写端口时使用当前网页端口；相同 IP 和端口会自动合并。检测到多个在线网页后，网页左上角会显示服务器切换按钮；侧边栏仍保留同一列表。

- `/leaderboard webswitch name <名称|auto>` 设置本服按钮名称；`auto` 默认使用服务器名称（MOTD）和 `server.properties` 的默认游戏模式
- `/leaderboard webswitch weight <1-10000>` 设置顺序，权重 `1` 最先显示
- `web-switcher-op-hint-enabled=true` 时，OP 进服会收到设置唯一切换名称的提示；可用 `/leaderboard config set web-switcher-op-hint-enabled false` 关闭

## 存档数据

- 榜单历史快照：`world/data/rankboard/`
- 玩家头像缓存：`world/data/rankboard/avatars/`（玩家进服时写入；无 profile 纹理时使用头像服务回退）
- 白名单文件：`config/rankboard/rankboard-whitelist.json`
- 主配置：`config/rankboard/rankboard.properties`
- 网页配置：`config/rankboard/rankboard-web.properties`

旧的 `world/data/rankboard_leaderboard.dat` 会在启动时自动迁移到新目录。

## 构建

Fabric 26.4 使用 JDK 25 和 Node.js 22。用 `gradlew.bat :26.4-fabric:build` 构建，用 `gradlew.bat :26.4-fabric:commandRegression` 验证指令。产物位于 `versions/26.4-fabric/build/libs/`。构建全部版本还需要 JDK 21，执行 `gradlew.bat buildAllVersions` 后从 `build/libs/release/` 获取各版本的独立包。

## GitHub Actions 发布

需要补发或重跑已有版本时，可在 **Actions → Publish RankBoard → Run workflow** 填写 Release 标签与发布目标。仓库需配置 `MODRINTH_TOKEN`、`CURSEFORGE_TOKEN`；项目 ID 可用 `MODRINTH_PROJECT_ID`、`CURSEFORGE_PROJECT_ID` 覆盖。
