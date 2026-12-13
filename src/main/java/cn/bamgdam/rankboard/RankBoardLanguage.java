package cn.bamgdam.rankboard;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeSet;

/** User-editable server-side language packs. UTF-8 JSON files live under config/rankboard/lang. */
final class RankBoardLanguage {
    private static final Map<String, String> ZH_CN = Map.ofEntries(
            Map.entry("language.name", "中文"), Map.entry("language.prompt", "请选择语言"),
            Map.entry("language.help", "语言"), Map.entry("language.selected", "已选择 {0}。"),
            Map.entry("language.default_prompt", "是否将 {0} 设为全服默认聊天语言？"),
            Map.entry("language.default_button", "设为全服默认"),
            Map.entry("language.default_tooltip", "将此语言应用到全服玩家并写入配置"),
            Map.entry("language.default_set", "已将 {0} 设为全服默认聊天语言，更新了 {1} 位玩家。"),
            Map.entry("welcome", "欢迎来到 {0}"), Map.entry("web_hint", "可在 {0} 查看网页排行榜。"),
            Map.entry("web_switcher.op_hint", "网页服务器切换名称当前为“{0}”；如有多个服务器，请设置唯一显示名称："),
            Map.entry("web_switcher.set_name", "设置切换名称"),
            Map.entry("menu.scores", "总览"), Map.entry("menu.close_board", "关闭榜单"),
            Map.entry("menu.open_board", "开启榜单"), Map.entry("menu.close_look", "关闭抬头蹲起"),
            Map.entry("menu.open_look", "开启抬头蹲起"), Map.entry("menu.carousel", "轮播"),
            Map.entry("menu.website", "打开网站"), Map.entry("menu.help", "帮助help"), Map.entry("menu.intro", "介绍榜单"),
            Map.entry("menu.expand_details", "展开榜单信息"), Map.entry("menu.tooltip.expand_details", "点击展开详细榜单与操作"),
            Map.entry("menu.join_compact", "查看排行榜单相关内容"),
            Map.entry("join.simple_help", "进服默认仅显示查看入口；点击后展开榜单与操作"),
            Map.entry("join.mode_help", "进服提示模式：simple 简洁（默认），detailed 详细；包含 OP，修改后下次进服生效"),
            Map.entry("help.player", "玩家指令"), Map.entry("help.scoreboard", "排行榜"),
            Map.entry("help.web", "网页与配置"), Map.entry("help.admin", "OP 管理"),
            Map.entry("help.admin_players", "玩家与筛选"), Map.entry("help.admin_scoreboard", "排行榜与颜色"),
            Map.entry("help.admin_web", "网页与缓存"), Map.entry("help.admin_config", "配置管理"),
            Map.entry("help.config_general", "通用与进服"), Map.entry("help.config_scoreboard", "排行榜与缓存"),
            Map.entry("help.config_web", "网页与限流"),
            Map.entry("help.back", "返回 Help"), Map.entry("help.back_config", "返回配置模块"),
            Map.entry("help.tooltip.player", "玩家常用指令"), Map.entry("help.tooltip.scoreboard", "排行榜显示与设置"),
            Map.entry("help.scoreboard_metrics", "各榜单开启与设置"),
            Map.entry("metric.toggle.heading", "添加或者减少榜单"),
            Map.entry("metric.toggle.enabled_heading", "已开启榜单"), Map.entry("metric.toggle.disabled_heading", "已禁用榜单"),
            Map.entry("metric.toggle.disable_tooltip", "点击减号禁用此榜单"),
            Map.entry("metric.toggle.enable_tooltip", "点击加号开启此榜单"),
            Map.entry("metric.toggle.enable_config_tooltip", "点击加号开启破基岩榜配置"),
            Map.entry("help.tooltip.web", "网页地址和配置说明"), Map.entry("help.tooltip.admin", "仅 OP 可用的管理指令"),
            Map.entry("help.tooltip.back", "返回帮助分组"), Map.entry("help.tooltip.config", "返回配置说明分组"),
            Map.entry("help.tooltip.admin_players", "白名单与玩家筛选"), Map.entry("help.tooltip.admin_scoreboard", "计分板、榜单显示与名字颜色"),
            Map.entry("help.tooltip.admin_web", "网页、限流与缓存"), Map.entry("help.tooltip.admin_config", "配置命令与完整配置说明"),
            Map.entry("help.tooltip.config_general", "欢迎语、菜单、筛选、头像与帮助配置"),
            Map.entry("help.tooltip.config_scoreboard", "计分板、轮播、刷新与缓存配置"), Map.entry("help.tooltip.config_web", "网页监听、显示、刷新与限流配置"),
            Map.entry("help.open_config", "打开完整配置说明"), Map.entry("help.click_to_fill", "点击填入指令栏"),
            Map.entry("help.arg.period", "周期"), Map.entry("help.arg.metric", "榜单"),
            Map.entry("help.arg.limit", "数量"), Map.entry("help.arg.address", "地址"),
            Map.entry("help.arg.name", "名称"), Map.entry("help.arg.player", "玩家"),
            Map.entry("help.arg.option", "配置项"),
            Map.entry("help.arg.value", "值"), Map.entry("help.arg.color", "颜色名"),
            Map.entry("data.get", "榜单数据 {0} / {1}：{2}（{3}）"),
            Map.entry("data.set", "已设置 {0} 的 {1} 为 {2}（{3}）；不会修改原版统计。重置：{4}"),
            Map.entry("data.add", "已增加 {0} 的 {1} 为 {2}（{3}）；不会修改原版统计。重置：{4}"),
            Map.entry("data.reset", "已恢复 {0} / {1} 的实际统计值。"),
            Map.entry("data.reset.none", "没有测试覆盖：{0} / {1} 的实际统计值。"),
            Map.entry("data.reset.all", "已清除 {0} 的 {1} 项榜单测试值，并恢复实际统计。"),
            Map.entry("menu.hint", "点击榜单即可切换自己的原版侧边栏。"),
            Map.entry("menu.tooltip.scores", "查看自己的全部统计分数"), Map.entry("menu.tooltip.close_board", "关闭自己的客户端计分板"),
            Map.entry("menu.tooltip.open_board", "恢复关闭前的客户端计分板"), Map.entry("menu.tooltip.close_look", "关闭自己的抬头+蹲起打开菜单"),
            Map.entry("menu.tooltip.open_look", "开启自己的抬头+蹲起打开菜单"), Map.entry("menu.tooltip.carousel", "自动轮播当前周期的榜单"),
            Map.entry("menu.tooltip.help", "查看 RankBoard 帮助"), Map.entry("menu.tooltip.intro", "查看所有榜单用途和统计单位"), Map.entry("menu.tooltip.metric", "点击显示总计 {0} 侧边栏"),
            Map.entry("menu.all_disabled", "所有榜单显示均已被 OP 禁用。"),
            Map.entry("whitelist.heading", "筛选方式快速设置："), Map.entry("whitelist.first_heading", "首次排行榜筛选方式："),
            Map.entry("whitelist.server", "白名单"), Map.entry("whitelist.mod", "模组白名单"), Map.entry("whitelist.none", "无白名单"),
            Map.entry("whitelist.server_tooltip", "仅显示服务器白名单中的玩家"), Map.entry("whitelist.mod_tooltip", "仅显示 RankBoard 模组白名单中的玩家"),
            Map.entry("whitelist.none_tooltip", "显示所有符合其他筛选条件的玩家"), Map.entry("whitelist.selected", "已选择：{0}。"),
            Map.entry("whitelist.read_prompt", "是否立即读取榜单数据："), Map.entry("whitelist.read", "读取榜单数据"),
            Map.entry("whitelist.later", "暂不读取"), Map.entry("whitelist.read_tooltip", "扫描 world/stats/*.json 并重建榜单缓存"),
            Map.entry("whitelist.later_tooltip", "保留当前缓存，之后可用 /leaderboard cache reload 读取"),
            Map.entry("whitelist.server_selected", "服务器白名单"), Map.entry("whitelist.mod_selected", "模组白名单"),
            Map.entry("whitelist.none_selected", "无白名单"),
            Map.entry("command.invalid_period", "无效周期「{0}」。可选 daily、weekly、monthly、yearly、all。"),
            Map.entry("command.invalid_metric", "无效榜单「{0}」。按 Tab 查看可选榜单。"),
            Map.entry("command.invalid_enabled", "无效开关「{0}」。请使用 true 或 false。"),
            Map.entry("whitelist.both_selected", "服务器与模组白名单（须同时在两份名单中）"),
            Map.entry("whitelist.current", "当前榜单筛选方式为{0}。"),
            Map.entry("whitelist.server_usage", "只显示原版白名单成员。修改原版名单可能影响进服权限。"),
            Map.entry("whitelist.mod_usage", "只显示 RankBoard 名单成员，不改变进服权限。"),
            Map.entry("whitelist.ask_admin", "请联系有原版白名单权限的管理员维护名单。"),
            Map.entry("whitelist.empty", "名单为空，当前无人符合条件。请先添加玩家。"),
            Map.entry("whitelist.history", "补读离线玩家的历史统计请用 /leaderboard cache reload。"),
            Map.entry("whitelist.action.add", "添加玩家"),
            Map.entry("whitelist.action.remove", "移除玩家"),
            Map.entry("whitelist.action.list", "查看名单"),
            Map.entry("whitelist.action.reload", "重读名单文件"),
            Map.entry("whitelist.action.status", "查看状态"),
            Map.entry("whitelist.action.choose", "重新选择"),
            Map.entry("whitelist.deferred", "已保留当前缓存，稍后可用 /leaderboard cache reload 读取榜单。"),
            Map.entry("whitelist.save_failed", "保存白名单设置失败，原因是 {0}。"),
            Map.entry("whitelist.entries", "模组白名单（{0}） {1}"),
            Map.entry("whitelist.reloaded", "已重读模组名单，共 {0} 项。"),
            Map.entry("whitelist.added", "已添加到模组白名单 {0}。"),
            Map.entry("whitelist.exists", "模组白名单中已有 {0}。"),
            Map.entry("whitelist.removed", "已从模组白名单移除 {0}。"),
            Map.entry("whitelist.missing", "模组白名单中没有 {0}。"),
            Map.entry("cache_compare.cache_busy", "历史统计缓存尚未就绪或正在扫描，暂时不能比较。"),
            Map.entry("cache_compare.already_running", "当前服务器已有一项榜单数据比较正在运行。"),
            Map.entry("cache_compare.queue_failed", "无法将榜单数据比较任务加入读取队列。"),
            Map.entry("cache_compare.started_all", "已开始重新读取全部玩家的榜单统计；完成后会显示差异和确认操作。"),
            Map.entry("cache_compare.started_player", "已开始重新读取玩家 {0} 的榜单统计；完成后会显示差异和确认操作。"),
            Map.entry("cache_compare.player_not_found", "找不到玩家 {0} 的 UUID，请确认玩家名称是否记录在服务器缓存中。"),
            Map.entry("cache_compare.summary", "重读完成：成功读取 {0} 人，{1} 人有差异，{2} 人缺少统计文件，{3} 项读取异常。"),
            Map.entry("cache_compare.scope", "对比原版统计缓存；确认后只更新 RankBoard 缓存，不改原版统计文件、扩展榜或测试覆盖值。"),
            Map.entry("cache_compare.view_differences", "查看差异玩家"),
            Map.entry("cache_compare.view_differences_hint", "列出每位有变化或缺少源文件的玩家"),
            Map.entry("cache_compare.use_latest", "采用全部新结果"),
            Map.entry("cache_compare.use_latest_hint", "进入确认步骤后应用全部重读结果"),
            Map.entry("cache_compare.incomplete", "重读结果不完整；请查看缺失或读取异常的玩家，不能批量应用。"),
            Map.entry("cache_compare.list_title", "需查看玩家 {0} 人 · 第 {1}/{2} 页"),
            Map.entry("cache_compare.no_differences", "没有玩家数据差异。"),
            Map.entry("cache_compare.source_missing", "缺少源文件"),
            Map.entry("cache_compare.source_missing_hint", "当前缓存有数据，但重读没有找到可用的统计文件"),
            Map.entry("cache_compare.read_error", "读取异常"),
            Map.entry("cache_compare.read_error_hint", "该玩家统计文件读取失败；请检查服务端日志后重新比较"),
            Map.entry("cache_compare.open_player_hint", "查看该玩家各榜单的当前值与重读值"),
            Map.entry("cache_compare.previous_page", "上一页"),
            Map.entry("cache_compare.page_hint", "浏览差异玩家列表"),
            Map.entry("cache_compare.next_page", "下一页"),
            Map.entry("cache_compare.player_title", "玩家 {0} 的榜单数据对比："),
            Map.entry("cache_compare.no_fresh_data", "没有可用的新统计结果；不会同步此玩家。"),
            Map.entry("cache_compare.no_current_data", "当前缓存中没有此玩家记录，以下以 0 作为旧值。"),
            Map.entry("cache_compare.player_matches", "各榜单数值相同。"),
            Map.entry("cache_compare.sync_player", "同步此玩家的新结果"),
            Map.entry("cache_compare.sync_player_hint", "进入二次确认；确认后只更新该玩家的 RankBoard 缓存"),
            Map.entry("cache_compare.confirm_all_prompt", "即将应用 {0} 名玩家的重读结果；确认继续？"),
            Map.entry("cache_compare.confirm_player_prompt", "即将应用玩家 {0} 的重读结果；确认继续？"),
            Map.entry("cache_compare.confirm", "确认应用"),
            Map.entry("cache_compare.confirm_hint", "再次点击后立即应用重读结果"),
            Map.entry("cache_compare.confirm_required", "请先点击应用按钮，再在 30 秒内点击确认。"),
            Map.entry("cache_compare.cancel", "取消"),
            Map.entry("cache_compare.cancel_hint", "放弃本次比较结果，不修改缓存"),
            Map.entry("cache_compare.nothing_to_apply", "没有可应用的新结果。"),
            Map.entry("cache_compare.invalid_player", "玩家 UUID 无效。"),
            Map.entry("cache_compare.applied_all", "已将 {0} 名玩家的重读结果写入 RankBoard 缓存。"),
            Map.entry("cache_compare.applied_player", "已将玩家 {0} 的重读结果写入 RankBoard 缓存。"),
            Map.entry("cache_compare.cancelled", "已取消本次操作，缓存未修改。"),
            Map.entry("cache_compare.stale", "比较期间数据已变化或缓存正在扫描；为防止回滚，未应用结果。请重新比较。"),
            Map.entry("cache_compare.expired", "比较结果已过期或已被使用，请重新执行比较。"),
            Map.entry("cache_compare.scan_failed", "重读比较失败；请查看服务端日志，当前缓存未修改。"),
            Map.entry("scoreboard.total", "总和"), Map.entry("scoreboard.partial", "部分"), Map.entry("scoreboard.my_overview", "我的总览"),
            Map.entry("scoreboard.hours", "（h）"), Map.entry("scoreboard.km", "（km）"),
            Map.entry("scoreboard.displayed", "已显示个人原版计分板；输入 /leaderboard display off 可关闭。"),
            Map.entry("error.player_only", "该命令只能由玩家执行。"),
            Map.entry("scoreboard.display_failed", "个人计分板显示失败：{0}"),
            Map.entry("scoreboard.metric_disabled", "{0} 当前已被 OP 禁止显示。"),
            Map.entry("scoreboard.disabled_self", "已关闭个人计分板。"),
            Map.entry("scoreboard.disabled_other", "已关闭 {0} 的个人计分板。"),
            Map.entry("scoreboard.all_disabled", "所有榜单均已被 OP 禁用。"),
            Map.entry("scoreboard.restored", "已恢复个人计分板。"),
            Map.entry("scoreboard.open_failed", "个人计分板开启失败：{0}"),
            Map.entry("carousel.config_disabled", "榜单轮播功能已在配置中关闭。"),
            Map.entry("carousel.enabled", "已开启榜单轮播，每 {0} 秒自动切换。"),
            Map.entry("carousel.disabled", "已关闭榜单轮播，保留当前计分板。"),
            Map.entry("carousel.status", "榜单轮播：{0}；切换间隔 {1} 秒；周期 {2}；当前榜单 {3}"),
            Map.entry("scoreboard.global_updated", "已更新全服原版计分板：{0}"),
            Map.entry("scoreboard.global_failed", "全服计分板显示失败：{0}"),
            Map.entry("scoreboard.global_closed", "已关闭全服原版计分板。"),
            Map.entry("foreign.none", "未检测到正在显示的其他模组计分板。"),
            Map.entry("foreign.closed", "已关闭 {0} 个其他计分板显示槽：{1}"),
            Map.entry("foreign.enabled", "已开启其他模组计分板自动屏蔽；本次关闭 {0} 个显示槽。"),
            Map.entry("foreign.disabled", "已禁用其他模组计分板自动屏蔽；仍可手动使用 cleanup。"),
            Map.entry("foreign.save_failed", "计分板屏蔽设置保存失败：{0}"),
            Map.entry("foreign.status", "其他模组计分板自动屏蔽：{0}"),
            Map.entry("foreign.status.ask", "未选择（默认不屏蔽，并继续显示选择提示）"),
            Map.entry("foreign.status.enabled", "已开启"),
            Map.entry("foreign.status.disabled", "已禁用"),
            Map.entry("foreign.prompt", "其他模组计分板屏蔽尚未选择："),
            Map.entry("foreign.enable", "开启"), Map.entry("foreign.disable", "禁用"),
            Map.entry("foreign.fill_enable", "填入开启自动屏蔽指令"), Map.entry("foreign.fill_disable", "填入禁用自动屏蔽指令"),
            Map.entry("scoreboard.disabled_by_op", "当前榜单显示已被 OP 禁用，个人计分板已关闭。"),
            Map.entry("period.all", "总计"), Map.entry("period.day", "最近一日"), Map.entry("period.week", "最近一周"), Map.entry("period.month", "最近一月"), Map.entry("period.year", "最近一年"),
            Map.entry("metric.food", "大胃王榜"), Map.entry("metric.jumps", "跳跃榜"), Map.entry("metric.mined", "挖掘榜"), Map.entry("metric.placed", "放置榜"),
            Map.entry("metric.kills", "击杀榜"), Map.entry("metric.pvp", "PvP榜"), Map.entry("metric.deaths", "死亡榜"), Map.entry("metric.trades", "交易榜"),
            Map.entry("metric.playtime", "在线榜"), Map.entry("metric.afk", "摸鱼榜"), Map.entry("metric.elytra", "飞行榜"), Map.entry("metric.fishing", "钓鱼榜"), Map.entry("metric.damage", "受伤榜"),
            Map.entry("metric.dealt", "输出榜"), Map.entry("metric.dropped", "丢垃圾榜"), Map.entry("metric.picked", "拾荒榜"), Map.entry("metric.crafted", "合成榜"), Map.entry("metric.redstone", "红石大蛇榜"),
            Map.entry("metric.breeding", "繁殖榜"), Map.entry("metric.bedrock", "破基岩榜"),
            Map.entry("metric.description.food", "累计食用食物数量"), Map.entry("metric.description.jumps", "累计跳跃次数"),
            Map.entry("metric.description.mined", "累计挖掘已注册方块数量"), Map.entry("metric.description.placed", "累计放置方块数量"),
            Map.entry("metric.description.breeding", "累计繁殖动物数量"), Map.entry("metric.description.bedrock", "周围 5 格内消失的基岩数量（默认关闭）"),
            Map.entry("metric.description.kills", "累计击杀生物和玩家数量"), Map.entry("metric.description.pvp", "累计击杀玩家数量"),
            Map.entry("metric.description.deaths", "累计死亡次数"), Map.entry("metric.description.trades", "累计与村民交易次数"),
            Map.entry("metric.description.playtime", "累计在线时间，单位 h"), Map.entry("metric.description.afk", "停止移动超过 3 分钟后的摸鱼时间，单位 h"),
            Map.entry("metric.description.elytra", "鞘翅飞行距离，单位 km"), Map.entry("metric.description.fishing", "累计钓鱼次数"),
            Map.entry("metric.description.damage", "累计受到伤害值"), Map.entry("metric.description.dealt", "累计造成伤害值"),
            Map.entry("metric.description.dropped", "累计丢弃物品数量"), Map.entry("metric.description.picked", "累计捡起物品数量"),
            Map.entry("metric.description.crafted", "累计合成物品数量"), Map.entry("metric.description.redstone", "累计放置红石元件数量"));
    private static final Map<String, String> EN_US = Map.ofEntries(
            Map.entry("language.name", "English"), Map.entry("language.prompt", "Select language"),
            Map.entry("language.help", "Language"), Map.entry("language.selected", "Language set to {0}."),
            Map.entry("language.default_prompt", "Set {0} as the server-wide default chat language?"),
            Map.entry("language.default_button", "Set server default"),
            Map.entry("language.default_tooltip", "Apply this language to all players and save it to the config"),
            Map.entry("language.default_set", "Set {0} as the server-wide default chat language for {1} players."),
            Map.entry("welcome", "Welcome to {0}"), Map.entry("web_hint", "View web rankings at {0}."),
            Map.entry("web_switcher.op_hint", "The web server switcher name is currently “{0}”. If you run multiple servers, set a unique name:"),
            Map.entry("web_switcher.set_name", "Set switcher name"),
            Map.entry("menu.scores", "Overview"), Map.entry("menu.close_board", "Close board"),
            Map.entry("menu.open_board", "Open board"), Map.entry("menu.close_look", "Disable look menu"),
            Map.entry("menu.open_look", "Enable look menu"), Map.entry("menu.carousel", "Carousel"),
            Map.entry("menu.website", "Open website"), Map.entry("menu.help", "Help帮助"), Map.entry("menu.intro", "Metric guide"),
            Map.entry("menu.expand_details", "Expand leaderboard info"), Map.entry("menu.tooltip.expand_details", "Click to show detailed rankings and actions"),
            Map.entry("menu.join_compact", "View leaderboard information"),
            Map.entry("join.simple_help", "Joining shows a single button by default; click to expand leaderboard actions"),
            Map.entry("join.mode_help", "Join message mode: simple (default) or detailed; also applies to operators, effective on the next join"),
            Map.entry("help.player", "Player"), Map.entry("help.scoreboard", "Leaderboards"),
            Map.entry("help.web", "Web & config"), Map.entry("help.admin", "OP admin"),
            Map.entry("help.admin_players", "Players & filters"), Map.entry("help.admin_scoreboard", "Leaderboards & colors"),
            Map.entry("help.admin_web", "Web & cache"), Map.entry("help.admin_config", "Configuration"),
            Map.entry("help.config_general", "General & join"), Map.entry("help.config_scoreboard", "Leaderboards & cache"),
            Map.entry("help.config_web", "Web & rate limits"),
            Map.entry("help.back", "Back to Help"), Map.entry("help.back_config", "Back to config modules"),
            Map.entry("help.tooltip.player", "Common player commands"), Map.entry("help.tooltip.scoreboard", "Leaderboard display and settings"),
            Map.entry("help.scoreboard_metrics", "Per-leaderboard enable and settings"),
            Map.entry("metric.toggle.heading", "Add or remove leaderboards"),
            Map.entry("metric.toggle.enabled_heading", "Enabled leaderboards"), Map.entry("metric.toggle.disabled_heading", "Disabled leaderboards"),
            Map.entry("metric.toggle.disable_tooltip", "Click the minus sign to disable this leaderboard"),
            Map.entry("metric.toggle.enable_tooltip", "Click the plus sign to enable this leaderboard"),
            Map.entry("metric.toggle.enable_config_tooltip", "Click the plus sign to enable the bedrock leaderboard configuration"),
            Map.entry("help.tooltip.web", "Website and configuration help"), Map.entry("help.tooltip.admin", "Operator-only management commands"),
            Map.entry("help.tooltip.back", "Return to Help groups"), Map.entry("help.tooltip.config", "Return to configuration groups"),
            Map.entry("help.tooltip.admin_players", "Whitelist and player filters"), Map.entry("help.tooltip.admin_scoreboard", "Scoreboard, visibility, and name colors"),
            Map.entry("help.tooltip.admin_web", "Website, rate limits, and cache"), Map.entry("help.tooltip.admin_config", "Configuration commands and full details"),
            Map.entry("help.tooltip.config_general", "Welcome, menu, filters, avatars, and Help"),
            Map.entry("help.tooltip.config_scoreboard", "Scoreboard, carousel, refresh, and cache"), Map.entry("help.tooltip.config_web", "Web listener, display, refresh, and rate limits"),
            Map.entry("help.open_config", "Open full configuration help"), Map.entry("help.click_to_fill", "Click to fill the chat command"),
            Map.entry("help.arg.period", "period"), Map.entry("help.arg.metric", "metric"),
            Map.entry("help.arg.limit", "limit"), Map.entry("help.arg.address", "address"),
            Map.entry("help.arg.name", "name"), Map.entry("help.arg.player", "player"),
            Map.entry("help.arg.option", "option"),
            Map.entry("help.arg.value", "value"), Map.entry("help.arg.color", "color"),
            Map.entry("data.get", "Leaderboard data {0} / {1}: {2} ({3})"),
            Map.entry("data.set", "Set {0}'s {1} to {2} ({3}); vanilla stats unchanged. Reset: {4}"),
            Map.entry("data.add", "Added to {0}'s {1}, now {2} ({3}); vanilla stats unchanged. Reset: {4}"),
            Map.entry("data.reset", "Restored {0}'s actual {1} statistic."),
            Map.entry("data.reset.none", "No test override for {0}'s actual {1} statistic."),
            Map.entry("data.reset.all", "Cleared {1} leaderboard test values for {0} and restored actual statistics."),
            Map.entry("menu.hint", "Click a leaderboard to switch your personal vanilla sidebar."),
            Map.entry("menu.tooltip.scores", "Show all of your statistics"), Map.entry("menu.tooltip.close_board", "Close your client scoreboard"),
            Map.entry("menu.tooltip.open_board", "Restore your previously closed client scoreboard"), Map.entry("menu.tooltip.close_look", "Disable your look-up+sneak menu"),
            Map.entry("menu.tooltip.open_look", "Enable your look-up+sneak menu"), Map.entry("menu.tooltip.carousel", "Rotate leaderboards for the current period"),
            Map.entry("menu.tooltip.help", "View RankBoard Help"), Map.entry("menu.tooltip.intro", "View metric purposes and units"), Map.entry("menu.tooltip.metric", "Show the {0} all-time sidebar"),
            Map.entry("menu.all_disabled", "All leaderboard displays are disabled by an operator."),
            Map.entry("whitelist.heading", "Quick filter setup:"), Map.entry("whitelist.first_heading", "First-time leaderboard filter:"),
            Map.entry("whitelist.server", "Server whitelist"), Map.entry("whitelist.mod", "Mod whitelist"), Map.entry("whitelist.none", "No whitelist"),
            Map.entry("whitelist.server_tooltip", "Show only players on the server whitelist"), Map.entry("whitelist.mod_tooltip", "Show only players on the RankBoard mod whitelist"),
            Map.entry("whitelist.none_tooltip", "Show all players that pass the other filters"), Map.entry("whitelist.selected", "Selected: {0}."),
            Map.entry("whitelist.read_prompt", "Read leaderboard data now:"), Map.entry("whitelist.read", "Read leaderboard data"),
            Map.entry("whitelist.later", "Not now"), Map.entry("whitelist.read_tooltip", "Scan world/stats/*.json and rebuild the leaderboard cache"),
            Map.entry("whitelist.later_tooltip", "Keep the current cache; use /leaderboard cache reload later"),
            Map.entry("whitelist.server_selected", "Server whitelist"), Map.entry("whitelist.mod_selected", "Mod whitelist"),
            Map.entry("whitelist.none_selected", "No whitelist"),
            Map.entry("command.invalid_period", "Unknown period \"{0}\". Choose daily, weekly, monthly, yearly or all."),
            Map.entry("command.invalid_metric", "Unknown metric \"{0}\". Press Tab to see available metrics."),
            Map.entry("command.invalid_enabled", "Invalid switch \"{0}\". Use true or false."),
            Map.entry("whitelist.both_selected", "Both whitelists (players must be on both lists)"),
            Map.entry("whitelist.current", "Current leaderboard filter: {0}."),
            Map.entry("whitelist.server_usage", "Only vanilla whitelist members appear. Editing this list can affect server access."),
            Map.entry("whitelist.mod_usage", "Only RankBoard members appear. This filter does not change server access."),
            Map.entry("whitelist.ask_admin", "Ask a server administrator to manage the vanilla whitelist."),
            Map.entry("whitelist.empty", "The list is empty. Add a player first or no one will qualify."),
            Map.entry("whitelist.history", "Use /leaderboard cache reload to scan offline players’ historical statistics."),
            Map.entry("whitelist.action.add", "Add a player"),
            Map.entry("whitelist.action.remove", "Remove a player"),
            Map.entry("whitelist.action.list", "List members"),
            Map.entry("whitelist.action.reload", "Reread the list file"),
            Map.entry("whitelist.action.status", "Check status"),
            Map.entry("whitelist.action.choose", "Change filter"),
            Map.entry("whitelist.deferred", "Kept the existing cache. Use /leaderboard cache reload later."),
            Map.entry("whitelist.save_failed", "Could not save whitelist settings: {0}"),
            Map.entry("whitelist.entries", "RankBoard whitelist ({0}): {1}"),
            Map.entry("whitelist.reloaded", "Reloaded the RankBoard whitelist ({0} entries)."),
            Map.entry("whitelist.added", "Added {0} to the RankBoard whitelist."),
            Map.entry("whitelist.exists", "{0} is already on the RankBoard whitelist."),
            Map.entry("whitelist.removed", "Removed {0} from the RankBoard whitelist."),
            Map.entry("whitelist.missing", "{0} is not on the RankBoard whitelist."),
            Map.entry("cache_compare.cache_busy", "The history cache is not ready or is currently scanning."),
            Map.entry("cache_compare.already_running", "A leaderboard data comparison is already running on this server."),
            Map.entry("cache_compare.queue_failed", "Could not queue the leaderboard comparison task."),
            Map.entry("cache_compare.started_all", "Reloading leaderboard statistics for all players; differences and confirmation options will appear when it finishes."),
            Map.entry("cache_compare.started_player", "Reloading leaderboard statistics for {0}; differences and confirmation options will appear when it finishes."),
            Map.entry("cache_compare.player_not_found", "Could not resolve player {0}; check that the server has a cached profile for this name."),
            Map.entry("cache_compare.summary", "Reload complete: {0} players read, {1} with differences, {2} missing stat files, {3} read errors."),
            Map.entry("cache_compare.scope", "Compares vanilla-stat cache values. Confirmation updates only RankBoard's cache; it does not edit vanilla stat files, custom metrics, or test overrides."),
            Map.entry("cache_compare.view_differences", "View changed players"),
            Map.entry("cache_compare.view_differences_hint", "List players with changed data or missing source files"),
            Map.entry("cache_compare.use_latest", "Use all new results"),
            Map.entry("cache_compare.use_latest_hint", "Open the confirmation step before applying all reread results"),
            Map.entry("cache_compare.incomplete", "The reread is incomplete. Review missing files or read errors; bulk apply is disabled."),
            Map.entry("cache_compare.list_title", "{0} players to review · page {1}/{2}"),
            Map.entry("cache_compare.no_differences", "No player data differences found."),
            Map.entry("cache_compare.source_missing", "source file missing"),
            Map.entry("cache_compare.source_missing_hint", "Cached data exists, but no usable stat file was found"),
            Map.entry("cache_compare.read_error", "read error"),
            Map.entry("cache_compare.read_error_hint", "This player's stat file could not be read; check the server log and compare again"),
            Map.entry("cache_compare.open_player_hint", "View this player's current and reread values for every metric"),
            Map.entry("cache_compare.previous_page", "Previous"),
            Map.entry("cache_compare.page_hint", "Browse changed players"),
            Map.entry("cache_compare.next_page", "Next"),
            Map.entry("cache_compare.player_title", "Leaderboard data for {0}:"),
            Map.entry("cache_compare.no_fresh_data", "No usable new stat result is available; this player will not be synced."),
            Map.entry("cache_compare.no_current_data", "No current cache entry exists; old values below are shown as 0."),
            Map.entry("cache_compare.player_matches", "All leaderboard values match."),
            Map.entry("cache_compare.sync_player", "Sync this player's new result"),
            Map.entry("cache_compare.sync_player_hint", "Open a second confirmation; only this player's RankBoard cache will be updated"),
            Map.entry("cache_compare.confirm_all_prompt", "Apply reread results for {0} players? Confirm to continue."),
            Map.entry("cache_compare.confirm_player_prompt", "Apply the reread result for {0}? Confirm to continue."),
            Map.entry("cache_compare.confirm", "Confirm apply"),
            Map.entry("cache_compare.confirm_hint", "Click again to apply the reread result now"),
            Map.entry("cache_compare.confirm_required", "Click the apply button first, then confirm within 30 seconds."),
            Map.entry("cache_compare.cancel", "Cancel"),
            Map.entry("cache_compare.cancel_hint", "Discard this comparison without changing the cache"),
            Map.entry("cache_compare.nothing_to_apply", "There are no new results to apply."),
            Map.entry("cache_compare.invalid_player", "Invalid player UUID."),
            Map.entry("cache_compare.applied_all", "Applied reread results for {0} players to the RankBoard cache."),
            Map.entry("cache_compare.applied_player", "Applied the reread result for {0} to the RankBoard cache."),
            Map.entry("cache_compare.cancelled", "Cancelled; the cache was not changed."),
            Map.entry("cache_compare.stale", "The data changed during the comparison or a cache scan started. Nothing was applied to avoid a rollback; compare again."),
            Map.entry("cache_compare.expired", "The comparison expired or was already used. Run the comparison again."),
            Map.entry("cache_compare.scan_failed", "The comparison failed. Check the server log; the cache was not changed."),
            Map.entry("scoreboard.total", "Total"), Map.entry("scoreboard.partial", "Partial"), Map.entry("scoreboard.my_overview", "My overview"),
            Map.entry("scoreboard.hours", " (h)"), Map.entry("scoreboard.km", " (km)"),
            Map.entry("scoreboard.displayed", "Personal vanilla scoreboard displayed; use /leaderboard display off to close it."),
            Map.entry("error.player_only", "This command can only be used by a player."),
            Map.entry("scoreboard.display_failed", "Failed to display personal scoreboard: {0}"),
            Map.entry("scoreboard.metric_disabled", "{0} is currently disabled by an operator."),
            Map.entry("scoreboard.disabled_self", "Personal scoreboard closed."),
            Map.entry("scoreboard.disabled_other", "Closed {0}'s personal scoreboard."),
            Map.entry("scoreboard.all_disabled", "All leaderboards are disabled by an operator."),
            Map.entry("scoreboard.restored", "Personal scoreboard restored."),
            Map.entry("scoreboard.open_failed", "Failed to open personal scoreboard: {0}"),
            Map.entry("carousel.config_disabled", "Leaderboard carousel is disabled in the configuration."),
            Map.entry("carousel.enabled", "Leaderboard carousel enabled; switching every {0} seconds."),
            Map.entry("carousel.disabled", "Leaderboard carousel disabled; current scoreboard kept."),
            Map.entry("carousel.status", "Leaderboard carousel: {0}; interval {1} seconds; period {2}; current metric {3}"),
            Map.entry("scoreboard.global_updated", "Updated the global vanilla scoreboard: {0}"),
            Map.entry("scoreboard.global_failed", "Failed to display global scoreboard: {0}"),
            Map.entry("scoreboard.global_closed", "Global vanilla scoreboard closed."),
            Map.entry("foreign.none", "No other-mod scoreboard displays detected."),
            Map.entry("foreign.closed", "Closed {0} other scoreboard display slots: {1}"),
            Map.entry("foreign.enabled", "Automatic blocking of other-mod scoreboards enabled; closed {0} slots."),
            Map.entry("foreign.disabled", "Automatic blocking of other-mod scoreboards disabled; cleanup remains available."),
            Map.entry("foreign.save_failed", "Failed to save scoreboard blocking settings: {0}"),
            Map.entry("foreign.status", "Automatic blocking of other-mod scoreboards: {0}"),
            Map.entry("foreign.status.ask", "Not selected (blocking off by default; prompt remains)"),
            Map.entry("foreign.status.enabled", "Enabled"), Map.entry("foreign.status.disabled", "Disabled"),
            Map.entry("foreign.prompt", "Other-mod scoreboard blocking has not been selected: "),
            Map.entry("foreign.enable", "Enable"), Map.entry("foreign.disable", "Disable"),
            Map.entry("foreign.fill_enable", "Fill in the enable automatic blocking command"),
            Map.entry("foreign.fill_disable", "Fill in the disable automatic blocking command"),
            Map.entry("scoreboard.disabled_by_op", "The current leaderboard is disabled by an operator; your personal scoreboard was closed."),
            Map.entry("period.all", "All time"), Map.entry("period.day", "Last day"), Map.entry("period.week", "Last week"), Map.entry("period.month", "Last month"), Map.entry("period.year", "Last year"),
            Map.entry("metric.food", "Food eater"), Map.entry("metric.jumps", "Jumps"), Map.entry("metric.mined", "Mining"), Map.entry("metric.placed", "Placing"),
            Map.entry("metric.kills", "Kills"), Map.entry("metric.pvp", "PvP"), Map.entry("metric.deaths", "Deaths"), Map.entry("metric.trades", "Trades"),
            Map.entry("metric.playtime", "Playtime"), Map.entry("metric.afk", "AFK time"), Map.entry("metric.elytra", "Flight"), Map.entry("metric.fishing", "Fishing"), Map.entry("metric.damage", "Damage taken"),
            Map.entry("metric.dealt", "Damage dealt"), Map.entry("metric.dropped", "Dropped items"), Map.entry("metric.picked", "Picked items"), Map.entry("metric.crafted", "Crafted items"), Map.entry("metric.redstone", "Redstone builder"),
            Map.entry("metric.breeding", "Breeding"), Map.entry("metric.bedrock", "Bedrock breaking"),
            Map.entry("metric.description.food", "Total food items eaten"), Map.entry("metric.description.jumps", "Total jumps"),
            Map.entry("metric.description.mined", "Total registered blocks mined"), Map.entry("metric.description.placed", "Total blocks placed"),
            Map.entry("metric.description.breeding", "Total animals bred"), Map.entry("metric.description.bedrock", "Bedrock blocks disappearing within 5 blocks (disabled by default)"),
            Map.entry("metric.description.kills", "Total mobs and players killed"), Map.entry("metric.description.pvp", "Total players killed"),
            Map.entry("metric.description.deaths", "Total deaths"), Map.entry("metric.description.trades", "Total villager trades"),
            Map.entry("metric.description.playtime", "Total play time in hours"), Map.entry("metric.description.afk", "AFK time after 3 minutes without movement, in hours"),
            Map.entry("metric.description.elytra", "Elytra distance in km"), Map.entry("metric.description.fishing", "Total fish caught"),
            Map.entry("metric.description.damage", "Total damage taken"), Map.entry("metric.description.dealt", "Total damage dealt"),
            Map.entry("metric.description.dropped", "Total items dropped"), Map.entry("metric.description.picked", "Total items picked up"),
            Map.entry("metric.description.crafted", "Total items crafted"), Map.entry("metric.description.redstone", "Total redstone components placed"));
    /** Chinese Help descriptions and their built-in English translation. Keys written to JSON are stable hashes. */
    private static final Map<String, String> HELP_EN = Map.ofEntries(
            Map.entry("打开排行榜菜单", "Open the leaderboard menu"), Map.entry("查询所有个人统计并显示总览", "Show all of your statistics and the overview"),
            Map.entry("添加或者减少榜单", "Add or remove leaderboards"),
            Map.entry("按榜单直接设置显示状态", "Set a leaderboard display state directly"),
            Map.entry("查看、开启或关闭此榜单", "View, enable, or disable this leaderboard"),
            Map.entry("设置指定榜单颜色；支持 16 色预选或 RGB", "Set a leaderboard color; 16-color presets and RGB are supported"),
            Map.entry("列出所有榜单的名称、标识和当前颜色", "List all leaderboard names, IDs, and current colors"),
            Map.entry("恢复指定榜单或全部榜单默认颜色", "Reset one or all leaderboard colors to their defaults"),
            Map.entry("设置指定榜单显示名称；同步游戏和网页", "Set a leaderboard display name; synchronizes game and web"),
            Map.entry("介绍所有可用榜单", "Describe all available metrics"),
            Map.entry("查询指定周期的个人统计", "Show your statistics for the selected period"), Map.entry("查看排行榜", "View a leaderboard"),
            Map.entry("控制榜单轮播", "Control leaderboard carousel"), Map.entry("关闭或开启自己的抬头蹲起菜单", "Enable or disable your look-up-and-sneak menu"),
            Map.entry("关闭或开启自己的进服排行榜菜单", "Enable or disable your leaderboard menu on join"),
            Map.entry("OP 设置全服默认聊天语言；会更新在线和已记录玩家", "OP: set the server-wide default chat language; updates online and known players"),
            Map.entry("显示个人单榜计分板", "Show a personal single-metric scoreboard"), Map.entry("恢复关闭前的个人计分板", "Restore your previously closed personal scoreboard"),
            Map.entry("关闭个人计分板", "Close your personal scoreboard"), Map.entry("显示个人所有榜单总览", "Show your personal all-metrics overview"),
            Map.entry("清理其他模组计分板", "Clear scoreboards from other mods"), Map.entry("设置其他模组计分板自动屏蔽", "Configure automatic blocking of other-mod scoreboards"),
            Map.entry("OP 设置轮播标题是否跟随榜单颜色", "OP: choose whether carousel titles follow metric colors"),
            Map.entry("设置网站按钮地址，默认 127.0.0.1:8765", "Set the website button address; default is 127.0.0.1:8765"),
            Map.entry("显示或隐藏菜单和帮助中的网站按钮", "Show or hide the website button in the menu and Help"),
            Map.entry("选择图标自动取色或默认蓝色网页主题", "Use icon-derived colors or the default blue web theme"),
            Map.entry("开启或关闭网页服务；游戏内修改立即生效，手动编辑后执行配置重载", "Enable or disable the web service; in-game changes apply immediately, while manual edits require a config reload"),
            Map.entry("设置左上角服务器切换按钮名称、排序权重和其他网页地址", "Set the top-left server switcher name, sort weight, and peer web addresses"),
            Map.entry("设置左侧服务器切换按钮名称、排序权重和其他网页地址", "Set server switcher name, sort weight, and peer web addresses"),
            Map.entry("开关 OP 进服时的服务器切换名称提醒", "Enable or disable the operator join reminder for the server switcher name"),
            Map.entry("端口被占用时自动选择空闲端口，避免第二个服务器启动失败", "Automatically choose a free port when the configured port is occupied so a second server can start"),
            Map.entry("查看或修改配置", "View or edit configuration"), Map.entry("清除网页限流", "Clear web rate limits"),
            Map.entry("测试榜单数值；只覆盖 RankBoard 显示，不修改原版统计，reset 可恢复", "Test leaderboard values; overrides RankBoard only, does not change vanilla stats, and reset restores the real value"),
            Map.entry("控制服务器白名单筛选", "Control vanilla server whitelist filtering"),
            Map.entry("管理模组自带白名单", "Manage the RankBoard whitelist"), Map.entry("筛选 bot_ 前缀玩家；立即生效", "Filter bot_ prefixed players; takes effect immediately"),
            Map.entry("筛选无法识别身份的历史玩家；立即生效", "Filter unrecognised historical players; takes effect immediately"),
            Map.entry("只显示在线玩家；立即生效", "Show only online players; takes effect immediately"),
            Map.entry("查询 Mojang 玩家名或批量补全白名单名称", "Look up Mojang names or complete whitelist names"),
            Map.entry("管理榜单显示", "Manage metric visibility"), Map.entry("关闭 RankBoard 全服共享侧边栏", "Close the RankBoard global sidebar"),
            Map.entry("屏蔽其他模组计分板", "Block scoreboards from other mods"), Map.entry("列出全部榜单的中文名称、英文标识和当前颜色", "List metric names, IDs, and current colors"),
            Map.entry("恢复单个或全部榜单默认颜色", "Restore default color for one or all metrics"),
            Map.entry("查看或恢复榜单显示名称", "View or reset metric display names"), Map.entry("OP 控制全服抬头蹲起菜单", "OP: control the global look-up-and-sneak menu"),
            Map.entry("立即清除全部网页限流记录", "Immediately clear all web rate-limit records"),
            Map.entry("列出全部配置、当前值和所属文件", "List all configuration values and their files"), Map.entry("重新读取主配置和网页配置并立即应用", "Reload and apply main and web configuration"),
            Map.entry("重新读取配置并重启网页服务", "Reload configuration and restart the web service"),
            Map.entry("重新扫描历史统计并应用缓存相关修改", "Rescan historical statistics and apply cache settings"),
            Map.entry("首次安装时选择服务器白名单、模组白名单或无白名单；随后可选择是否读取榜单数据", "On first install, choose vanilla whitelist, RankBoard whitelist, or no whitelist; then choose whether to read statistics"),
            Map.entry("控制哪些在线玩家接收个人榜单数据；白名单和黑名单复用模组名单", "Choose which online players receive personal leaderboard data; whitelist and blacklist use the RankBoard list"),
            Map.entry("显示全服共享原版侧边栏；不会改变玩家名字颜色", "Show a server-wide vanilla sidebar; does not change player name colors"),
            Map.entry("检测并关闭当前其他模组计分板显示槽", "Detect and close currently displayed other-mod scoreboard slots"),
            Map.entry("设置全服名字颜色：全部位置、全部关闭或仅排行榜；立即生效", "Set global name colors: everywhere, disabled, or scoreboard only; takes effect immediately"),
            Map.entry("不填颜色时打开英中双语 16 色预选；颜色名支持 Tab 补全；立即生效", "Without a color, open bilingual 16-color presets; names support Tab completion; takes effect immediately"),
            Map.entry("自定义榜单显示名称；支持中文、英文和空格；立即生效", "Set a custom metric display name; Chinese, English, and spaces are supported; takes effect immediately"),
            Map.entry("设置网站按钮地址；重启网页服务后仍保留", "Set the website button address; it persists after web service restart"),
            Map.entry("管理网页服务器切换列表；权重越小越靠前，1 最先显示", "Manage web server switcher entries; lower weight appears first and 1 is highest priority"),
            Map.entry("查看缓存状态；仅首次安装或缓存无效时自动扫描，reload 手动重新读取统计文件", "View cache status; scans automatically only on first install or invalid cache, while reload manually rereads statistics"),
            Map.entry("重新读取榜单数据并对比；可预览差异，确认后仅更新 RankBoard 缓存", "Reread and compare statistics; preview differences and confirm before updating only the RankBoard cache"),
            Map.entry("导出当前服务器筛选后的排行榜为 Excel 可打开的 CSV 表格", "Export the currently filtered leaderboard as an Excel-compatible CSV table"),
            Map.entry("设置或查看历史扫描线程；0 自动，最多使用 50% 逻辑处理器；下次 cache reload 时生效", "Set or view history scan threads; 0 is automatic and uses up to 50% of CPUs; applies on the next cache reload"),
            Map.entry("开关玩家头像缓存；重新进服时生效", "Enable or disable player avatar caching; takes effect on the next join"),
            Map.entry("查看配置当前值、用途与生效方式", "View a configuration value, its purpose, and when it takes effect"),
            Map.entry("开关破基岩榜；默认关闭，启用后记录周围 5 格内消失的基岩", "Enable or disable the bedrock-breaking metric; disabled by default and records bedrock disappearing within 5 blocks"),
            Map.entry("修改并保存配置；网页项会重启网页服务", "Change and save configuration; web options restart the web service"),
            Map.entry("列出所有配置当前值", "List all current configuration values"), Map.entry("查看单项当前值和用途", "View one configuration value and its purpose"));
    private static final Map<String, Map<String, String>> PACKS = new java.util.concurrent.ConcurrentHashMap<>();

    private RankBoardLanguage() { }

    static void load(MinecraftServer server) {
        Path directory = RankBoardConfig.configDirectory(server).resolve("lang");
        try {
            Files.createDirectories(directory);
            writeDefault(directory.resolve("zh_cn.json"), defaults(ZH_CN, false));
            writeDefault(directory.resolve("en_us.json"), defaults(EN_US, true));
            migrateDefaultValue(directory.resolve("zh_cn.json"), "menu.scores", "查询分数", "总览");
            migrateDefaultValue(directory.resolve("en_us.json"), "menu.scores", "My scores", "Overview");
            migrateDefaultValue(directory.resolve("zh_cn.json"), "help.scoreboard", "计分板", "排行榜");
            migrateDefaultValue(directory.resolve("zh_cn.json"), "help.admin_scoreboard", "计分板与颜色", "排行榜与颜色");
            migrateDefaultValue(directory.resolve("zh_cn.json"), "help.config_scoreboard", "计分板与缓存", "排行榜与缓存");
            migrateDefaultValue(directory.resolve("en_us.json"), "help.scoreboard", "Scoreboard", "Leaderboards");
            migrateDefaultValue(directory.resolve("en_us.json"), "help.admin_scoreboard", "Scoreboard & colors", "Leaderboards & colors");
            migrateDefaultValue(directory.resolve("en_us.json"), "help.config_scoreboard", "Scoreboard & cache", "Leaderboards & cache");
            PACKS.clear();
            try (var files = Files.list(directory)) {
                files.filter(path -> path.getFileName().toString().endsWith(".json")).forEach(path -> {
                    String fileName = path.getFileName().toString();
                    String code = fileName.substring(0, fileName.length() - ".json".length()).toLowerCase(java.util.Locale.ROOT);
                    if (!code.matches("[a-z0-9_-]{2,32}")) return;
                    try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                        Map<String, String> values = new java.util.HashMap<>();
                        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                            if (entry.getValue().isJsonPrimitive() && entry.getValue().getAsJsonPrimitive().isString()) {
                                values.put(entry.getKey(), entry.getValue().getAsString());
                            }
                        }
                        PACKS.put(code, values);
                    } catch (IOException exception) {
                        RankBoardMod.LOGGER.warn("Could not read language pack {}", path, exception);
                    }
                });
            }
        } catch (IOException exception) {
            RankBoardMod.LOGGER.warn("Could not prepare RankBoard language directory {}", directory, exception);
        }
    }

    static TreeSet<String> codes() { return new TreeSet<>(PACKS.keySet()); }
    static boolean exists(String code) { return PACKS.containsKey(code); }

    static String text(ServerPlayer player, String key, Object... arguments) {
        String code = LeaderboardState.get(PlayerCompat.server(player)).language(player.getUUID());
        Map<String, String> pack = PACKS.getOrDefault(code, PACKS.get("zh_cn"));
        String value = pack == null ? ZH_CN.getOrDefault(key, key) : pack.getOrDefault(key, ZH_CN.getOrDefault(key, key));
        for (int index = 0; index < arguments.length; index++) {
            value = value.replace("{" + index + "}", String.valueOf(arguments[index]));
        }
        return value;
    }

    static String defaultText(String key, Object... arguments) {
        String value = ZH_CN.getOrDefault(key, key);
        for (int index = 0; index < arguments.length; index++) {
            value = value.replace("{" + index + "}", String.valueOf(arguments[index]));
        }
        return value;
    }
    static String help(ServerPlayer player, String fallback) {
        String code = LeaderboardState.get(PlayerCompat.server(player)).language(player.getUUID());
        Map<String, String> pack = PACKS.getOrDefault(code, PACKS.get("zh_cn"));
        return pack == null ? fallback : pack.getOrDefault(helpKey(fallback), fallback);
    }
    // Keep Help keys readable in user-maintained JSON packs instead of exposing opaque hashes.
    private static String helpKey(String fallback) { return "help." + fallback; }
    private static Map<String, String> defaults(Map<String, String> base, boolean english) {
        Map<String, String> values = new java.util.HashMap<>(base);
        HELP_EN.forEach((zh, en) -> values.put(helpKey(zh), english ? en : zh));
        return values;
    }

    private static void writeDefault(Path path, Map<String, String> entries) throws IOException {
        JsonObject root = new JsonObject();
        if (Files.isRegularFile(path)) {
            try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
                root = JsonParser.parseReader(reader).getAsJsonObject();
            } catch (RuntimeException exception) {
                // An interrupted first-run write can leave an empty/truncated file.
                // Recover it from the bundled defaults instead of crashing server startup.
                RankBoardMod.LOGGER.warn("Resetting invalid language pack {} to bundled defaults", path);
                root = new JsonObject();
            }
        } else {
            try (InputStream stream = RankBoardLanguage.class.getClassLoader()
                    .getResourceAsStream("assets/rankboard/lang/" + path.getFileName())) {
                if (stream != null) {
                    root = JsonParser.parseReader(new java.io.InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
                }
            }
        }
        JsonObject existing = root;
        boolean changed = !Files.exists(path) || entries.keySet().stream().anyMatch(key -> !existing.has(key));
        if (!changed) return;
        JsonObject target = root;
        entries.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .forEach(entry -> { if (!target.has(entry.getKey())) target.addProperty(entry.getKey(), entry.getValue()); });
        Files.writeString(path, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root)
                + System.lineSeparator(), StandardCharsets.UTF_8);
    }

    private static void migrateDefaultValue(Path path, String key, String oldValue, String newValue) throws IOException {
        if (!Files.isRegularFile(path)) return;
        JsonObject root;
        try (var reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
            root = JsonParser.parseReader(reader).getAsJsonObject();
        } catch (RuntimeException exception) {
            return;
        }
        JsonElement value = root.get(key);
        if (value == null || !value.isJsonPrimitive() || !oldValue.equals(value.getAsString())) return;
        root.addProperty(key, newValue);
        Files.writeString(path, new com.google.gson.GsonBuilder().setPrettyPrinting().create().toJson(root)
                + System.lineSeparator(), StandardCharsets.UTF_8);
    }
}
