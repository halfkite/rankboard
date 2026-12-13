package cn.bamgdam.rankboard;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.server.level.ServerPlayer;

import static cn.bamgdam.rankboard.RankBoardMod.*;

final class CommandHelp {
    private CommandHelp() { }

    static int show(CommandSourceStack source, String group) {
        boolean op = CommandPermissionCompat.has(source, 2);
        if (group.equals("menu")) {
            Component line = clickable("[" + localized(source, "help.player") + "]", ChatFormatting.AQUA, "/leaderboard help player", localized(source, "help.tooltip.player"))
                    .copy().append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "help.scoreboard") + "]", ChatFormatting.YELLOW, "/leaderboard help scoreboard", localized(source, "help.tooltip.scoreboard")))
                    .append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "help.web") + "]", ChatFormatting.GREEN, "/leaderboard help web", localized(source, "help.tooltip.web")));
            if (op) line = line.copy().append(Component.literal(" "))
                    .append(clickable("[" + localized(source, "help.admin") + "]", ChatFormatting.RED, "/leaderboard help admin", localized(source, "help.tooltip.admin")));
            Component menuLine = line;
            source.sendSuccess(() -> menuLine, false);
            sendLanguageHelp(source);
            if (op) source.sendSuccess(() -> WhitelistGuide.buttons(source, "whitelist.heading"), false);
            return 1;
        }
        source.sendSuccess(() -> clickable("[" + localized(source, "help.back") + "]", ChatFormatting.GRAY,
                "/leaderboard help", localized(source, "help.tooltip.back")), false);
        switch (group) {
            case "player" -> {
                source.sendSuccess(() -> Component.literal(localized(source, "menu.join_compact")
                        + "：" + localized(source, "join.simple_help")), false);
                helpCommand(source, "/leaderboard language <zh|en|status>", "/leaderboard language ",
                        "选择聊天提示语言 / Choose Chinese or English chat prompts");
                if (op) helpCommand(source, "/leaderboard language default <语言>", "/leaderboard language default ",
                        "OP 设置全服默认聊天语言；会更新在线和已记录玩家");
                helpCommand(source, "/leaderboard", "/leaderboard", "打开排行榜菜单");
                helpCommand(source, "/leaderboard mine", "/leaderboard mine", "查询所有个人统计并显示总览");
                helpCommand(source, "/leaderboard intro", "/leaderboard intro", "介绍所有可用榜单");
                helpCommand(source, "/leaderboard mine <all|day|week|month>", "/leaderboard mine ", "查询指定周期的个人统计");
                helpCommand(source, "/leaderboard <周期> <榜单> [数量]", "/leaderboard all playtime ", "查看排行榜");
                helpCommand(source, "/leaderboard carousel true|false|status", "/leaderboard carousel ", "控制榜单轮播");
                helpCommand(source, "/leaderboard lookmenu true|false|status", "/leaderboard lookmenu ", "关闭或开启自己的抬头蹲起菜单");
                helpCommand(source, "/leaderboard joinmenu true|false|status", "/leaderboard joinmenu ", "关闭或开启自己的进服排行榜菜单");
            }
            case "scoreboard" -> {
                helpCommand(source, "/leaderboard display show <周期> <榜单>", "/leaderboard display show ", "显示个人单榜计分板");
                helpCommand(source, "/leaderboard display on", "/leaderboard display on", "恢复关闭前的个人计分板");
                helpCommand(source, "/leaderboard display off", "/leaderboard display off", "关闭个人计分板");
                helpCommand(source, "/leaderboard mine", "/leaderboard mine", "显示个人所有榜单总览");
                if (op) {
                    source.sendSuccess(() -> Component.literal("=== " + localized(source, "help.scoreboard_metrics") + " ===")
                            .withStyle(ChatFormatting.GRAY), false);
                    helpCommand(source, "/leaderboard displayfilter", "/leaderboard displayfilter",
                            "添加或者减少榜单");
                    helpCommand(source, "/leaderboard displayfilter <榜单> <true|false|status>",
                            "/leaderboard displayfilter ", "按榜单直接设置显示状态");
                    helpCommand(source, "/leaderboard color <榜单> [颜色名|#RRGGBB]", "/leaderboard color ",
                            "设置指定榜单颜色；支持 16 色预选或 RGB");
                    helpCommand(source, "/leaderboard color list", "/leaderboard color list",
                            "列出所有榜单的名称、标识和当前颜色");
                    helpCommand(source, "/leaderboard color reset <榜单|all>", "/leaderboard color reset ",
                            "恢复指定榜单或全部榜单默认颜色");
                    helpCommand(source, "/leaderboard label <榜单> <名称>", "/leaderboard label ",
                            "设置指定榜单显示名称；同步游戏和网页");
                    helpCommand(source, "/leaderboard label list|reset <榜单|all>", "/leaderboard label ",
                            "查看或恢复榜单显示名称");
                    helpCommand(source, "/leaderboard scoreboard cleanup", "/leaderboard scoreboard cleanup", "清理其他模组计分板");
                    helpCommand(source, "/leaderboard scoreboard blocking <true|false|status>",
                            "/leaderboard scoreboard blocking ", "设置其他模组计分板自动屏蔽");
                    helpCommand(source, "/leaderboard carousel color <true|false|status>",
                            "/leaderboard carousel color ", "OP 设置轮播标题是否跟随榜单颜色");
                }
            }
            case "web" -> {
                if (RankBoardConfig.get().websiteButtonEnabled && WebDashboard.isEnabled()) {
                    source.sendSuccess(() -> websiteButton(source), false);
                }
                if (op) helpCommand(source, "/leaderboard config set web-enabled <true|false>",
                        "/leaderboard config set web-enabled ", "开启或关闭网页服务；游戏内修改立即生效，手动编辑后执行配置重载");
                helpCommand(source, "/leaderboard config set web-public-address <地址|auto>",
                        "/leaderboard config set web-public-address ", "设置网站按钮地址，默认 127.0.0.1:8765");
                helpCommand(source, "/leaderboard config set website-button-enabled <true|false>",
                        "/leaderboard config set website-button-enabled ", "显示或隐藏菜单和帮助中的网站按钮");
                if (op) helpCommand(source, "/leaderboard webtheme <icon|blue|rgb #RRGGBB|true|false|status>",
                        "/leaderboard webtheme ", "选择图标自动取色或默认蓝色网页主题");
                if (op) helpCommand(source, "/leaderboard webswitch <name|weight|add|remove|list|status>",
                        "/leaderboard webswitch ", "设置左上角服务器切换按钮名称、排序权重和其他网页地址");
                if (op) helpCommand(source, "/leaderboard config set web-switcher-op-hint-enabled <true|false>",
                        "/leaderboard config set web-switcher-op-hint-enabled ", "开关 OP 进服时的服务器切换名称提醒");
                if (op) helpCommand(source, "/leaderboard config set web-port-fallback-enabled <true|false>",
                        "/leaderboard config set web-port-fallback-enabled ", "端口被占用时启用共享网页端口中继，关闭后第二个服务器不会启动网页");
                helpCommand(source, "/leaderboard config list|get|set|reload", "/leaderboard config ", "查看或修改配置");
                helpCommand(source, "/leaderboard ratelimit clear", "/leaderboard ratelimit clear", "清除网页限流");
                if (op) helpCommand(source, "/leaderboard cache compare [玩家]", "/leaderboard cache compare ",
                        "重新读取榜单数据并对比；可预览差异，确认后仅更新 RankBoard 缓存");
                source.sendSuccess(() -> Component.literal(
                        "配置文件：config/rankboard/rankboard-web.properties"), false);
            }
            case "admin" -> {
                if (!op) return 0;
                Component modules = clickable("[" + localized(source, "help.admin_players") + "]", ChatFormatting.AQUA,
                                "/leaderboard help admin players", localized(source, "help.tooltip.admin_players"))
                        .copy().append(Component.literal(" "))
                        .append(clickable("[" + localized(source, "help.admin_scoreboard") + "]", ChatFormatting.YELLOW,
                                "/leaderboard help admin scoreboard", localized(source, "help.tooltip.admin_scoreboard")))
                        .append(Component.literal(" "))
                        .append(clickable("[" + localized(source, "help.admin_web") + "]", ChatFormatting.GREEN,
                                "/leaderboard help admin web", localized(source, "help.tooltip.admin_web")))
                        .append(Component.literal(" "))
                        .append(clickable("[" + localized(source, "help.admin_config") + "]", ChatFormatting.LIGHT_PURPLE,
                                "/leaderboard help admin config", localized(source, "help.tooltip.admin_config")));
                source.sendSuccess(() -> modules, false);
            }
            case "admin-players" -> {
                if (!op) return 0;
                helpCommand(source, "/leaderboard data <set|add|get|reset> <玩家> <榜单> [数值]",
                        "/leaderboard data ", "测试榜单数值；只覆盖 RankBoard 显示，不修改原版统计，reset 可恢复");
                helpCommand(source, "/leaderboard whitelist <help|setup|status|true|false>", "/leaderboard whitelist ", "控制服务器白名单筛选");
                helpCommand(source, "/leaderboard whitelist setup <server|mod|none>", "/leaderboard whitelist setup ",
                        "首次安装时选择服务器白名单、模组白名单或无白名单；随后可选择是否读取榜单数据");
                source.sendSuccess(() -> WhitelistGuide.buttons(source, "whitelist.heading"), false);
                helpCommand(source, "/leaderboard whitelist mod <add|remove|list|reload>", "/leaderboard whitelist mod ", "管理模组自带白名单");
                helpCommand(source, "/leaderboard recipients <fake-only|false|whitelist|blacklist|status>", "/leaderboard recipients ", "控制哪些在线玩家接收个人榜单数据；白名单和黑名单复用模组名单");
                helpCommand(source, "/leaderboard botfilter <true|false|status>", "/leaderboard botfilter ", "筛选 bot_ 前缀玩家；立即生效");
                helpCommand(source, "/leaderboard customfilter <true|false|status>", "/leaderboard customfilter ", "筛选无法识别身份的历史玩家；立即生效");
                helpCommand(source, "/leaderboard onlinefilter <true|false|status>", "/leaderboard onlinefilter ", "只显示在线玩家；立即生效");
                helpCommand(source, "/leaderboard lookup <uuid|whitelist>", "/leaderboard lookup ", "查询 Mojang 玩家名或批量补全白名单名称");
            }
            case "admin-scoreboard" -> {
                if (!op) return 0;
                helpCommand(source, "/leaderboard scoreboard show <周期> <榜单>", "/leaderboard scoreboard show ", "显示全服共享原版侧边栏；不会改变玩家名字颜色");
                helpCommand(source, "/leaderboard scoreboard clear", "/leaderboard scoreboard clear", "关闭 RankBoard 全服共享侧边栏");
                helpCommand(source, "/leaderboard scoreboard cleanup", "/leaderboard scoreboard cleanup", "检测并关闭当前其他模组计分板显示槽");
                helpCommand(source, "/leaderboard scoreboard blocking <true|false|status>",
                        "/leaderboard scoreboard blocking ", "屏蔽其他模组计分板");
                helpCommand(source, "/leaderboard namecolor <true|false|scoreboard-only|status>", "/leaderboard namecolor ",
                        "设置全服名字颜色：全部位置、全部关闭或仅排行榜；立即生效");
                helpCommand(source, "/leaderboard lookmenu global <true|false|status>", "/leaderboard lookmenu global ", "OP 控制全服抬头蹲起菜单");
            }
            case "admin-web" -> {
                if (!op) return 0;
                if (RankBoardConfig.get().websiteButtonEnabled && WebDashboard.isEnabled()) {
                    source.sendSuccess(() -> websiteButton(source), false);
                }
                helpCommand(source, "/leaderboard config set web-enabled <true|false>",
                        "/leaderboard config set web-enabled ", "开启或关闭网页服务；游戏内修改立即生效，手动编辑后执行配置重载");
                helpCommand(source, "/leaderboard config set web-public-address <地址|auto>",
                        "/leaderboard config set web-public-address ", "设置网站按钮地址；重启网页服务后仍保留");
                helpCommand(source, "/leaderboard config set website-button-enabled <true|false>",
                        "/leaderboard config set website-button-enabled ", "显示或隐藏菜单和帮助中的网站按钮");
                helpCommand(source, "/leaderboard webtheme <icon|blue|rgb #RRGGBB|true|false|status>",
                        "/leaderboard webtheme ", "选择图标自动取色或默认蓝色网页主题");
                helpCommand(source, "/leaderboard webswitch <name|weight|add|remove|list|status>",
                        "/leaderboard webswitch ", "管理网页服务器切换列表；权重越小越靠前，1 最先显示");
                helpCommand(source, "/leaderboard config set web-switcher-op-hint-enabled <true|false>",
                        "/leaderboard config set web-switcher-op-hint-enabled ", "开关 OP 进服时的服务器切换名称提醒");
                helpCommand(source, "/leaderboard config set web-port-fallback-enabled <true|false>",
                        "/leaderboard config set web-port-fallback-enabled ", "端口被占用时启用共享网页端口中继，关闭后第二个服务器不会启动网页");
                helpCommand(source, "/leaderboard ratelimit clear", "/leaderboard ratelimit clear", "立即清除全部网页限流记录");
                helpCommand(source, "/leaderboard cache <status|reload>", "/leaderboard cache ",
                        "查看缓存状态；仅首次安装或缓存无效时自动扫描，reload 手动重新读取统计文件");
                helpCommand(source, "/leaderboard export <all|daily|weekly|monthly|yearly> <榜单>",
                        "/leaderboard export all playtime", "导出当前服务器筛选后的排行榜为 Excel 可打开的 CSV 表格");
                helpCommand(source, "/leaderboard cache threads <0-256|status>", "/leaderboard cache threads ",
                        "设置或查看历史扫描线程；0 自动，最多使用 50% 逻辑处理器；下次 cache reload 时生效");
                helpCommand(source, "/leaderboard config set avatar-cache-enabled <true|false>",
                        "/leaderboard config set avatar-cache-enabled ", "开关玩家头像缓存；重新进服时生效");
            }
            case "admin-config" -> {
                if (!op) return 0;
                helpCommand(source, "/leaderboard config set join-message-mode <simple|detailed>",
                        "/leaderboard config set join-message-mode ", localized(source, "join.mode_help"));
                helpCommand(source, "/leaderboard bedrock <true|false|status>", "/leaderboard bedrock ",
                        "开关破基岩榜；默认关闭，启用后记录周围 5 格内消失的基岩");
                helpCommand(source, "/leaderboard config list", "/leaderboard config list", "列出全部配置、当前值和所属文件");
                helpCommand(source, "/leaderboard config get <配置项>", "/leaderboard config get ", "查看配置当前值、用途与生效方式");
                helpCommand(source, "/leaderboard config set <配置项> <值>", "/leaderboard config set ", "修改并保存配置；网页项会重启网页服务");
                helpCommand(source, "/leaderboard config reload", "/leaderboard config reload", "重新读取主配置和网页配置并立即应用");
                source.sendSuccess(() -> clickable("[" + localized(source, "help.open_config") + "]", ChatFormatting.LIGHT_PURPLE,
                        "/leaderboard help config", localized(source, "help.tooltip.config")), false);
            }
            case "config" -> {
                if (!op) return 0;
                Component modules = clickable("[" + localized(source, "help.config_general") + "]", ChatFormatting.GOLD,
                                "/leaderboard help config general", localized(source, "help.tooltip.config_general"))
                        .copy().append(Component.literal(" "))
                        .append(clickable("[" + localized(source, "help.config_scoreboard") + "]", ChatFormatting.YELLOW,
                                "/leaderboard help config scoreboard", localized(source, "help.tooltip.config_scoreboard")))
                        .append(Component.literal(" "))
                        .append(clickable("[" + localized(source, "help.config_web") + "]", ChatFormatting.AQUA,
                                "/leaderboard help config web", localized(source, "help.tooltip.config_web")));
                source.sendSuccess(() -> modules, false);
                helpCommand(source, "/leaderboard config list", "/leaderboard config list", "列出所有配置当前值");
                helpCommand(source, "/leaderboard config get <配置项>", "/leaderboard config get ", "查看单项当前值和用途");
                helpCommand(source, "/leaderboard config reload", "/leaderboard config reload", "重新读取配置并重启网页服务");
                helpCommand(source, "/leaderboard cache reload", "/leaderboard cache reload", "重新扫描历史统计并应用缓存相关修改");
            }
            case "config-general" -> {
                if (!op) return 0;
                configHelpHeader(source);
                configHelp(source, "welcome-enabled");
                configHelp(source, "welcome-name");
                configHelp(source, "default-language");
                configHelp(source, "join-menu-enabled");
                configHelp(source, "join-message-mode");
                configHelp(source, "join-web-hint-enabled");
                configHelp(source, "website-button-enabled");
                configHelp(source, "web-public-address");
                configHelp(source, "help-visibility");
                configHelp(source, "mod-whitelist-enabled");
                configHelp(source, "scoreboard-recipient-filter");
                configHelp(source, "avatar-cache-enabled");
                configHelp(source, "avatar-cache-days");
            }
            case "config-scoreboard" -> {
                if (!op) return 0;
                configHelpHeader(source);
                configHelp(source, "foreign-scoreboard-blocking-mode");
                configHelp(source, "restore-scoreboard-on-join");
                configHelp(source, "look-up-sneak-menu-enabled");
                configHelp(source, "carousel-enabled");
                configHelp(source, "carousel-interval-seconds");
                configHelp(source, "carousel-color-follow-metric");
                configHelp(source, "client-scoreboard-show-zero");
                configHelp(source, "scoreboard-switch-message-enabled");
                configHelp(source, "scoreboard-name-color-enabled");
                configHelp(source, "player-name-color-render-mode");
                for (Metric metric : Metric.values()) configHelp(source, "metric-label-" + metric.command);
                for (Metric metric : Metric.values()) configHelp(source, "metric-color-" + metric.command);
                configHelp(source, "scoreboard-title-color-enabled");
                configHelp(source, "scoreboard-live-update-enabled");
                configHelp(source, "scoreboard-live-update-window-seconds");
                configHelp(source, "scoreboard-live-update-threshold");
                configHelp(source, "scoreboard-live-update-throttle-seconds");
                configHelp(source, "history-files-per-second");
                configHelp(source, "history-scan-threads");
            }
            case "config-web" -> {
                if (!op) return 0;
                configHelpHeader(source);
                configHelp(source, "web-enabled");
                configHelp(source, "host");
                 configHelp(source, "port");
                 configHelp(source, "web-port-fallback-enabled");
                 configHelp(source, "server-name");
                 configHelp(source, "web-default-language");
                 configHelp(source, "web-switcher-name");
                 configHelp(source, "web-switcher-weight");
                 configHelp(source, "web-switcher-peers");
                 configHelp(source, "web-switcher-op-hint-enabled");
                configHelp(source, "website-icon");
                configHelp(source, "web-data-requests-per-second");
                configHelp(source, "web-icon-request-interval-seconds");
                configHelp(source, "web-ranking-refresh-interval-seconds");
                configHelp(source, "web-theme-follow-icon");
                configHelp(source, "web-theme-base");
                configHelp(source, "web-theme-background");
                configHelp(source, "web-theme-surface");
                configHelp(source, "web-theme-primary");
                configHelp(source, "web-theme-secondary");
                configHelp(source, "web-theme-text");
                configHelp(source, "web-theme-muted");
                configHelp(source, "web-theme-border");
                configHelp(source, "web-theme-success");
                configHelp(source, "web-theme-danger");
            }
        }
        return 1;
    }

    private static void helpCommand(CommandSourceStack source, String label, String suggestion, String description) {
        if (source.getEntity() instanceof ServerPlayer player) description = RankBoardLanguage.help(player, description);
        String clickHint = source.getEntity() instanceof ServerPlayer player
                ? RankBoardLanguage.text(player, "help.click_to_fill") : "点击填入指令栏";
        String visibleLabel = commandSyntax(source, label);
        String visibleSuggestion = commandSyntax(source, suggestion);
        Component command = Component.literal(visibleLabel).setStyle(TextCompat.suggest(
                Style.EMPTY.withColor(ChatFormatting.WHITE), visibleSuggestion, Component.literal(clickHint)));
        Component annotation = Component.literal(" - " + description).setStyle(TextCompat.suggest(
                Style.EMPTY.withColor(ChatFormatting.GRAY), visibleSuggestion, Component.literal(clickHint)));
        Component line = command.copy().append(annotation);
        source.sendSuccess(() -> line, false);
    }

    private static void configHelpHeader(CommandSourceStack source) {
        source.sendSuccess(() -> clickable("[" + localized(source, "help.back_config") + "]", ChatFormatting.GRAY,
                "/leaderboard help config", localized(source, "help.tooltip.config")), false);
    }

    private static void configHelp(CommandSourceStack source, String key) {
        String effect = switch (key) {
            case "history-files-per-second", "history-scan-threads", "mod-whitelist-enabled" ->
                    "；不会自动读取统计文件，需执行 /leaderboard cache reload";
            case "host", "port", "server-name", "website-icon", "web-data-requests-per-second",
                    "web-icon-request-interval-seconds", "web-ranking-refresh-interval-seconds",
                    "web-switcher-name", "web-switcher-weight", "web-switcher-peers",
                    "web-switcher-op-hint-enabled", "web-port-fallback-enabled", "web-enabled" ->
                    "；修改后执行 /leaderboard config reload";
            default -> "；写入后立即生效";
        };
        helpCommand(source, "/leaderboard config set " + key + " <值>",
                "/leaderboard config set " + key + " ", RankBoardConfig.description(key) + effect);
    }

    private static void sendLanguageHelp(CommandSourceStack source) {
        if (source.getEntity() instanceof ServerPlayer) {
            source.sendSuccess(() -> languageButtons("语言 / Language: "), false);
        }
    }

    private static String commandSyntax(CommandSourceStack source, String syntax) {
        if (!(source.getEntity() instanceof ServerPlayer player)) return syntax;
        return syntax
                // Replace the words themselves, so union forms such as <榜单|all>
                // and <地址|auto> are translated as well.
                .replace("周期", RankBoardLanguage.text(player, "help.arg.period"))
                .replace("榜单", RankBoardLanguage.text(player, "help.arg.metric"))
                .replace("数量", RankBoardLanguage.text(player, "help.arg.limit"))
                .replace("地址", RankBoardLanguage.text(player, "help.arg.address"))
                .replace("名称", RankBoardLanguage.text(player, "help.arg.name"))
                .replace("玩家", RankBoardLanguage.text(player, "help.arg.player"))
                .replace("配置项", RankBoardLanguage.text(player, "help.arg.option"))
                .replace("数值", RankBoardLanguage.text(player, "help.arg.value"))
                .replace("值", RankBoardLanguage.text(player, "help.arg.value"))
                .replace("颜色名", RankBoardLanguage.text(player, "help.arg.color"));
    }
}
