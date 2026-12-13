package cn.bamgdam.rankboard;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.util.Arrays;

import static cn.bamgdam.rankboard.RankBoardMod.localized;

final class WhitelistCommands {
    private WhitelistCommands() { }

    static void register(LiteralArgumentBuilder<CommandSourceStack> root, CommandDispatcher<CommandSourceStack> dispatcher) {
        var guide = new WhitelistGuide(dispatcher);
        var setup = Commands.literal("setup").executes(c -> WhitelistGuide.setup(c.getSource()));
        for (Mode mode : Mode.values()) {
            setup.then(Commands.literal(mode.key).executes(c -> configure(c.getSource(), mode, guide)));
        }
        setup.then(Commands.literal("later").executes(c -> {
            feedback(c.getSource(), "whitelist.deferred");
            return 1;
        }));
        root.then(Commands.literal("whitelist").requires(CommandPermissionCompat.requiresLevel(2))
                .executes(c -> guide.show(c.getSource(), false))
                .then(Commands.literal("help").executes(c -> guide.show(c.getSource(), false)))
                .then(Commands.literal("status").executes(c -> WhitelistGuide.status(c.getSource())))
                .then(CommandArguments.toggle((c, enabled) -> setServerFilter(c.getSource(), enabled)))
                .then(setup)
                .then(management("mod")));
        root.then(management("modwhitelist").requires(CommandPermissionCompat.requiresLevel(2)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> management(String name) {
        return Commands.literal(name)
                .then(Commands.literal("add").then(Commands.argument("player", CommandArguments.word())
                        .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(Arrays.asList(
                                server.getPlayerNames()), builder)))
                        .executes(c -> modify(c.getSource(), true, StringArgumentType.getString(c, "player")))))
                .then(Commands.literal("remove").then(Commands.argument("player", CommandArguments.word())
                        .suggests(CommandArguments.provider((server, player, context, builder) -> CommandArguments.suggest(RankBoardWhitelist.entries(), builder)))
                        .executes(c -> modify(c.getSource(), false, StringArgumentType.getString(c, "player")))))
                .then(Commands.literal("list").executes(c -> {
                    var entries = RankBoardWhitelist.entries();
                    feedback(c.getSource(), "whitelist.entries", entries.size(), String.join(", ", entries));
                    return entries.size();
                }))
                .then(Commands.literal("reload").executes(c -> {
                    CommandSourceStack source = c.getSource();
                    RankBoardWhitelist.reload(source.getServer());
                    refresh(source);
                    feedback(source, "whitelist.reloaded", RankBoardWhitelist.entries().size());
                    return 1;
                }));
    }

    enum Mode {
        SERVER("server", ChatFormatting.YELLOW), MOD("mod", ChatFormatting.AQUA), NONE("none", ChatFormatting.GREEN);
        final String key;
        final ChatFormatting color;
        Mode(String key, ChatFormatting color) { this.key = key; this.color = color; }
    }

    private static int configure(CommandSourceStack source, Mode mode, WhitelistGuide guide) {
        // Persist the fallible file write before changing world state.
        try {
            RankBoardConfig.set(source.getServer(), "mod-whitelist-enabled", Boolean.toString(mode == Mode.MOD));
        } catch (IOException e) {
            source.sendFailure(Component.literal(localized(source, "whitelist.save_failed", e.getMessage())));
            return 0;
        }
        setState(source, mode == Mode.SERVER);
        return guide.show(source, true);
    }

    private static int setServerFilter(CommandSourceStack source, boolean enabled) {
        setState(source, enabled);
        WhitelistGuide.status(source);
        return 1;
    }

    private static void setState(CommandSourceStack source, boolean enabled) {
        LeaderboardState state = LeaderboardState.get(source.getServer());
        state.setWhitelistOnly(enabled);
        state.setWhitelistModeConfigured();
        refresh(source);
    }

    private static void refresh(CommandSourceStack source) {
        BoardService.refreshAll(source.getServer());
        WebDashboard.invalidateRankings();
    }

    private static int modify(CommandSourceStack source, boolean add, String player) {
        try {
            boolean changed = add ? RankBoardWhitelist.add(source.getServer(), player)
                    : RankBoardWhitelist.remove(source.getServer(), player);
            if (changed) refresh(source);
            feedback(source, add ? (changed ? "whitelist.added" : "whitelist.exists")
                    : (changed ? "whitelist.removed" : "whitelist.missing"), player);
            if (changed && add && RankBoardConfig.get().modWhitelistEnabled) {
                feedback(source, "whitelist.history");
            }
            return changed ? 1 : 0;
        } catch (IOException | IllegalArgumentException e) {
            source.sendFailure(Component.literal(localized(source, "whitelist.save_failed", e.getMessage())));
            return 0;
        }
    }

    private static void feedback(CommandSourceStack source, String key, Object... args) {
        source.sendSuccess(() -> Component.literal(localized(source, key, args)), false);
    }
}
