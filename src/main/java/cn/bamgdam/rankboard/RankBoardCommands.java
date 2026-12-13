package cn.bamgdam.rankboard;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;

import static cn.bamgdam.rankboard.CommandArguments.toggle;

final class RankBoardCommands {
    private RankBoardCommands() { }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, RankBoardMod mod) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("leaderboard")
                .requires(CommandPermissionCompat.requiresLevel(0)).executes(context -> mod.menu(context.getSource()));
        root.then(Commands.literal("help").requires(CommandPermissionCompat.helpRequirement())
                .executes(context -> CommandHelp.show(context.getSource(), "menu"))
                .then(Commands.literal("player").executes(context -> CommandHelp.show(context.getSource(), "player")))
                .then(Commands.literal("scoreboard").executes(context -> CommandHelp.show(context.getSource(), "scoreboard")))
                .then(Commands.literal("web").executes(context -> CommandHelp.show(context.getSource(), "web")))
                .then(Commands.literal("config").requires(CommandPermissionCompat.requiresLevel(2))
                        .executes(context -> CommandHelp.show(context.getSource(), "config"))
                        .then(Commands.literal("general").executes(context -> CommandHelp.show(context.getSource(), "config-general")))
                        .then(Commands.literal("scoreboard").executes(context -> CommandHelp.show(context.getSource(), "config-scoreboard")))
                        .then(Commands.literal("web").executes(context -> CommandHelp.show(context.getSource(), "config-web"))))
                .then(Commands.literal("admin").requires(CommandPermissionCompat.requiresLevel(2))
                        .executes(context -> CommandHelp.show(context.getSource(), "admin"))
                        .then(Commands.literal("players").executes(context -> CommandHelp.show(context.getSource(), "admin-players")))
                        .then(Commands.literal("scoreboard").executes(context -> CommandHelp.show(context.getSource(), "admin-scoreboard")))
                        .then(Commands.literal("web").executes(context -> CommandHelp.show(context.getSource(), "admin-web")))
                        .then(Commands.literal("config").executes(context -> CommandHelp.show(context.getSource(), "admin-config")))));
        root.then(Commands.literal("intro")
                .executes(context -> mod.metricIntroduction(context.getSource())));
        root.then(Commands.literal("mine")
                .executes(context -> mod.showMyScores(context.getSource(), -1, "总计"))
                .then(Commands.literal("all").executes(context -> mod.showMyScores(context.getSource(), -1, "总计")))
                .then(Commands.literal("day").executes(context -> mod.showMyScores(context.getSource(), 1, "最近一日")))
                .then(Commands.literal("week").executes(context -> mod.showMyScores(context.getSource(), 7, "最近一周")))
                .then(Commands.literal("month").executes(context -> mod.showMyScores(context.getSource(), 30, "最近一月"))));
        root.then(Commands.literal("language")
                .executes(context -> mod.languageStatus(context.getSource()))
                .then(Commands.literal("status").executes(context -> mod.languageStatus(context.getSource())))
                .then(languageDefaultCommand(mod, "default"))
                .then(languageDefaultCommand(mod, "global"))
                .then(Commands.argument("code", CommandArguments.word())
                        .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(RankBoardLanguage.codes(), builder)))
                        .executes(context -> mod.setLanguage(context.getSource(),
                                StringArgumentType.getString(context, "code").toLowerCase(java.util.Locale.ROOT)))));
        RankingCommands.register(root, mod);
        WhitelistCommands.register(root, dispatcher);
        root.then(Commands.literal("carousel")
                .then(toggle((context, enabled) -> BoardService.setCarousel(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> BoardService.carouselStatus(context.getSource())))
                .then(Commands.literal("color").requires(CommandPermissionCompat.requiresLevel(2))
                        .then(toggle((context, enabled) -> mod.setCarouselColor(context.getSource(), enabled)))
                        .then(Commands.literal("status").executes(context -> mod.setCarouselColorStatus(context.getSource())))));
        root.then(Commands.literal("webtheme").requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("icon").executes(context -> mod.setWebThemeMode(context.getSource(), true)))
                .then(Commands.literal("blue").executes(context -> mod.setWebThemeMode(context.getSource(), false)))
                .then(toggle((context, enabled) -> mod.setWebThemeMode(context.getSource(), enabled)))
                .then(Commands.literal("rgb")
                        .then(Commands.argument("color", CommandArguments.word())
                                .executes(context -> mod.setWebThemeRgb(context.getSource(),
                                        StringArgumentType.getString(context, "color")))))
                .then(Commands.literal("status").executes(context -> mod.webThemeModeStatus(context.getSource()))));
        root.then(Commands.literal("webswitch").requires(CommandPermissionCompat.requiresLevel(2))
                .executes(context -> mod.webSwitchStatus(context.getSource()))
                .then(Commands.literal("status").executes(context -> mod.webSwitchStatus(context.getSource())))
                .then(Commands.literal("list").executes(context -> mod.webSwitchList(context.getSource())))
                .then(Commands.literal("name")
                        .then(Commands.argument("name", CommandArguments.greedyString())
                                .executes(context -> mod.setConfig(context.getSource(), "web-switcher-name",
                                        StringArgumentType.getString(context, "name")))))
                .then(Commands.literal("weight")
                        .then(Commands.argument("weight", CommandArguments.integer(1, 10000))
                                .executes(context -> mod.setConfig(context.getSource(), "web-switcher-weight",
                                        Integer.toString(IntegerArgumentType.getInteger(context, "weight"))))))
                .then(Commands.literal("add")
                        .then(Commands.argument("address", CommandArguments.word())
                                .executes(context -> mod.modifyWebSwitchPeer(context.getSource(), true,
                                        StringArgumentType.getString(context, "address")))))
                .then(Commands.literal("remove")
                        .then(Commands.argument("address", CommandArguments.word())
                                .executes(context -> mod.modifyWebSwitchPeer(context.getSource(), false,
                                        StringArgumentType.getString(context, "address"))))));
        root.then(Commands.literal("display")
                .then(Commands.literal("on").executes(context -> BoardService.enable(context.getSource())))
                .then(Commands.literal("off").executes(context -> BoardService.disable(context.getSource()))
                        .then(Commands.argument("player", EntityArgument.player()).requires(CommandPermissionCompat.requiresLevel(2))
                                .executes(context -> BoardService.disable(context.getSource(),
                                        EntityArgument.getPlayer(context, "player")))))
                .then(RankingCommands.selection(false)));
        root.then(Commands.literal("namecolor").requires(CommandPermissionCompat.requiresLevel(2))
                .then(toggle((context, enabled) -> mod.setNameColor(context.getSource(), Boolean.toString(enabled))))
                .then(Commands.literal("scoreboard-only").executes(context -> mod.setNameColor(context.getSource(), "scoreboard-only")))
                .then(Commands.literal("status").executes(context -> mod.nameColorStatus(context.getSource()))));
        root.then(Commands.literal("bedrock").requires(CommandPermissionCompat.requiresLevel(2))
                .then(toggle((context, enabled) -> mod.setConfig(context.getSource(),
                        "bedrock-break-leaderboard-enabled", Boolean.toString(enabled))))
                .then(Commands.literal("status").executes(context -> mod.getConfig(context.getSource(),
                        "bedrock-break-leaderboard-enabled"))));
        root.then(Commands.literal("lookmenu")
                .then(toggle((context, enabled) -> mod.setLookMenu(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> mod.lookMenuStatus(context.getSource())))
                .then(Commands.literal("global").requires(CommandPermissionCompat.requiresLevel(2))
                        .then(toggle((context, enabled) -> mod.setGlobalLookMenu(context.getSource(), enabled)))
                        .then(Commands.literal("status").executes(context -> mod.globalLookMenuStatus(context.getSource())))));
        root.then(Commands.literal("joinmenu")
                .then(toggle((context, enabled) -> mod.setJoinMenu(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> mod.joinMenuStatus(context.getSource()))));
        root.then(Commands.literal("scoreboard").requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("clear").executes(context -> BoardService.clearVanilla(context.getSource())))
                .then(Commands.literal("cleanup").executes(context -> BoardService.clearForeignScoreboards(context.getSource())))
                .then(Commands.literal("blocking")
                        .then(toggle((context, enabled) -> BoardService.setForeignScoreboardBlocking(context.getSource(), enabled)))
                        .then(Commands.literal("status").executes(context -> BoardService.foreignScoreboardBlockingStatus(context.getSource()))))
                .then(RankingCommands.selection(true)));
        root.then(Commands.literal("botfilter").requires(CommandPermissionCompat.requiresLevel(2))
                .then(toggle((context, enabled) -> mod.setBotFilter(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> mod.botFilterStatus(context.getSource()))));
        root.then(Commands.literal("customfilter").requires(CommandPermissionCompat.requiresLevel(2))
                .then(toggle((context, enabled) -> mod.setCustomFilter(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> mod.customFilterStatus(context.getSource()))));
        root.then(Commands.literal("onlinefilter").requires(CommandPermissionCompat.requiresLevel(2))
                .then(toggle((context, enabled) -> mod.setOnlineFilter(context.getSource(), enabled)))
                .then(Commands.literal("status").executes(context -> mod.onlineFilterStatus(context.getSource()))));
        root.then(Commands.literal("recipients").requires(CommandPermissionCompat.requiresLevel(2))
                .executes(context -> mod.recipientFilterStatus(context.getSource()))
                .then(Commands.literal("status").executes(context -> mod.recipientFilterStatus(context.getSource())))
                .then(Commands.literal("fake-only").executes(context -> mod.setRecipientFilter(context.getSource(), "fake-only")))
                .then(Commands.literal("false").executes(context -> mod.setRecipientFilter(context.getSource(), "false")))
                .then(Commands.literal("whitelist").executes(context -> mod.setRecipientFilter(context.getSource(), "whitelist")))
                .then(Commands.literal("blacklist").executes(context -> mod.setRecipientFilter(context.getSource(), "blacklist"))));
        root.then(Commands.literal("lookup").requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("whitelist").executes(context -> MojangNameLookup.lookupWhitelist(context.getSource())))
                .then(Commands.argument("uuid", CommandArguments.word())
                        .executes(context -> MojangNameLookup.lookupOne(context.getSource(),
                                StringArgumentType.getString(context, "uuid")))));
        root.then(Commands.literal("cache").requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("status").executes(context -> mod.cacheStatus(context.getSource())))
                .then(Commands.literal("reload").executes(context -> mod.reloadCache(context.getSource())))
                .then(cacheCompareCommands())
                .then(Commands.literal("threads")
                        .executes(context -> mod.cacheThreadsStatus(context.getSource()))
                        .then(Commands.literal("status").executes(context -> mod.cacheThreadsStatus(context.getSource())))
                        .then(Commands.argument("count", CommandArguments.integer(0, 256))
                                .executes(context -> mod.setCacheThreads(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "count"))))));
        root.then(Commands.literal("ratelimit").requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("clear").executes(context -> mod.clearRateLimits(context.getSource()))));
        root.then(Commands.literal("config").requires(CommandPermissionCompat.requiresLevel(2))
                .executes(context -> mod.listConfig(context.getSource()))
                .then(Commands.literal("list").executes(context -> mod.listConfig(context.getSource())))
                .then(Commands.literal("reload").executes(context -> mod.reloadConfig(context.getSource())))
                .then(Commands.literal("get")
                        .then(Commands.argument("key", CommandArguments.word())
                                .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(
                                        RankBoardConfig.optionKeys(), builder)))
                                .executes(context -> mod.getConfig(context.getSource(),
                                        StringArgumentType.getString(context, "key")))))
                .then(Commands.literal("set")
                        .then(Commands.argument("key", CommandArguments.word())
                                .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(
                                        RankBoardConfig.optionKeys(), builder)))
                                .then(Commands.argument("value", CommandArguments.greedyString())
                                        .executes(context -> mod.setConfig(context.getSource(),
                                                StringArgumentType.getString(context, "key"),
                                                StringArgumentType.getString(context, "value")))))));
        dispatcher.register(root);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> languageDefaultCommand(RankBoardMod mod, String literal) {
        return Commands.literal(literal)
                .requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.argument("code", CommandArguments.word())
                        .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(RankBoardLanguage.codes(), builder)))
                        .executes(context -> mod.setDefaultLanguage(context.getSource(),
                                StringArgumentType.getString(context, "code").toLowerCase(java.util.Locale.ROOT))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> cacheCompareCommands() {
        return Commands.literal("compare")
                .executes(context -> CacheComparisonService.compare(context.getSource(), null))
                .then(Commands.argument("player", CommandArguments.word())
                        .executes(context -> CacheComparisonService.compare(context.getSource(),
                                StringArgumentType.getString(context, "player"))))
                .then(Commands.literal("list")
                        .then(Commands.argument("id", CommandArguments.word())
                                .then(Commands.argument("page", CommandArguments.integer(1))
                                        .executes(context -> CacheComparisonService.list(context.getSource(),
                                                StringArgumentType.getString(context, "id"),
                                                IntegerArgumentType.getInteger(context, "page"))))))
                .then(Commands.literal("player")
                        .then(Commands.argument("id", CommandArguments.word())
                                .then(Commands.argument("uuid", CommandArguments.word())
                                        .executes(context -> CacheComparisonService.player(context.getSource(),
                                                StringArgumentType.getString(context, "id"),
                                                StringArgumentType.getString(context, "uuid"))))))
                .then(Commands.literal("apply-all")
                        .then(Commands.argument("id", CommandArguments.word())
                                .executes(context -> CacheComparisonService.prepareApplyAll(context.getSource(),
                                        StringArgumentType.getString(context, "id")))))
                .then(Commands.literal("apply-player")
                        .then(Commands.argument("id", CommandArguments.word())
                                .then(Commands.argument("uuid", CommandArguments.word())
                                        .executes(context -> CacheComparisonService.prepareApplyPlayer(
                                                context.getSource(), StringArgumentType.getString(context, "id"),
                                                StringArgumentType.getString(context, "uuid"))))))
                .then(Commands.literal("confirm-all")
                        .then(Commands.argument("id", CommandArguments.word())
                                .executes(context -> CacheComparisonService.confirmAll(context.getSource(),
                                        StringArgumentType.getString(context, "id")))))
                .then(Commands.literal("confirm-player")
                        .then(Commands.argument("id", CommandArguments.word())
                                .then(Commands.argument("uuid", CommandArguments.word())
                                        .executes(context -> CacheComparisonService.confirmPlayer(
                                                context.getSource(), StringArgumentType.getString(context, "id"),
                                                StringArgumentType.getString(context, "uuid"))))))
                .then(Commands.literal("cancel")
                        .then(Commands.argument("id", CommandArguments.word())
                                .executes(context -> CacheComparisonService.cancel(context.getSource(),
                                        StringArgumentType.getString(context, "id")))));
    }
}
