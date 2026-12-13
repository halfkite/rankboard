package cn.bamgdam.rankboard;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;

import static cn.bamgdam.rankboard.RankBoardMod.clickable;
import static cn.bamgdam.rankboard.RankBoardMod.localized;

final class WhitelistGuide {
    private final CommandDispatcher<CommandSourceStack> dispatcher;

    WhitelistGuide(CommandDispatcher<CommandSourceStack> dispatcher) {
        this.dispatcher = dispatcher;
    }

    static void firstSetup(CommandSourceStack source) {
        if (CommandPermissionCompat.has(source, 2) && LeaderboardState.get(source.getServer()).needsWhitelistModeSetup()) {
            source.sendSuccess(() -> buttons(source, "whitelist.first_heading"), false);
        }
    }

    static int setup(CommandSourceStack source) {
        source.sendSuccess(() -> buttons(source, "whitelist.heading"), false);
        return 1;
    }

    static Component buttons(CommandSourceStack source, String headingKey) {
        var result = Component.literal(localized(source, headingKey)).withStyle(ChatFormatting.GRAY);
        for (var mode : WhitelistCommands.Mode.values()) {
            String key = "whitelist." + mode.key;
            result.append(clickable("[" + localized(source, key + "_selected") + "]", mode.color,
                    "/leaderboard whitelist setup " + mode.key, localized(source, key + "_tooltip")));
        }
        return result;
    }

    private static String modeName(CommandSourceStack source, boolean server, boolean mod) {
        String mode = server ? (mod ? "both" : "server") : (mod ? "mod" : "none");
        return localized(source, "whitelist." + mode + "_selected");
    }

    static int status(CommandSourceStack source) {
        boolean server = LeaderboardState.get(source.getServer()).isWhitelistOnly();
        boolean mod = RankBoardConfig.get().modWhitelistEnabled;
        line(source, "whitelist.current", ChatFormatting.GREEN, modeName(source, server, mod));
        return server || mod ? 1 : 0;
    }

    int show(CommandSourceStack source, boolean selected) {
        boolean server = LeaderboardState.get(source.getServer()).isWhitelistOnly();
        boolean mod = RankBoardConfig.get().modWhitelistEnabled;
        line(source, selected ? "whitelist.selected" : "whitelist.current", ChatFormatting.GREEN,
                modeName(source, server, mod));
        if (server) {
            line(source, "whitelist.server_usage", ChatFormatting.YELLOW);
            var vanilla = dispatcher.getRoot().getChild("whitelist");
            if (vanilla != null && vanilla.canUse(source)) {
                actions(source, "/whitelist ", false);
            } else {
                line(source, "whitelist.ask_admin", ChatFormatting.GRAY);
            }
        }
        if (mod) {
            line(source, "whitelist.mod_usage", ChatFormatting.AQUA);
            if (RankBoardWhitelist.isEmpty()) line(source, "whitelist.empty", ChatFormatting.YELLOW);
            actions(source, "/leaderboard whitelist mod ", true);
            line(source, "whitelist.history", ChatFormatting.GRAY);
        }
        if (!server && !mod) {
            line(source, "whitelist.none_tooltip", ChatFormatting.GRAY);
            action(source, "/leaderboard whitelist status", "status", true, "");
        }
        action(source, "/leaderboard whitelist setup", "choose", true, "");
        var prompt = Component.literal(localized(source, "whitelist.read_prompt")).withStyle(ChatFormatting.GRAY)
                .append(clickable("[" + localized(source, "whitelist.read") + "]", ChatFormatting.GOLD,
                        "/leaderboard cache reload", localized(source, "whitelist.read_tooltip")))
                .append(clickable("[" + localized(source, "whitelist.later") + "]", ChatFormatting.GRAY,
                        "/leaderboard whitelist setup later", localized(source, "whitelist.later_tooltip")));
        source.sendSuccess(() -> prompt, false);
        return 1;
    }

    private void actions(CommandSourceStack source, String prefix, boolean mod) {
        for (String verb : new String[]{"add", "remove", "list", "reload"}) {
            if (!mod) {
                var node = dispatcher.getRoot().getChild("whitelist").getChild(verb);
                if (node == null || !node.canUse(source)) continue;
            }
            String argument = verb.equals("add") || verb.equals("remove")
                    ? " <" + localized(source, "help.arg.player") + (mod ? "|UUID>" : ">") : "";
            action(source, prefix + verb, verb, verb.equals("list"), argument);
        }
    }

    private static void action(CommandSourceStack source, String command, String key, boolean run, String argument) {
        String label = command + argument;
        String tip = localized(source, "whitelist.action." + key);
        Component link = run ? clickable(label, ChatFormatting.AQUA, command, tip)
                : Component.literal(label).setStyle(TextCompat.suggest(Style.EMPTY.withColor(ChatFormatting.AQUA),
                        argument.isEmpty() ? command : command + " ", Component.literal(localized(source, "help.click_to_fill"))));
        source.sendSuccess(() -> link.copy().append(Component.literal("  " + tip).withStyle(ChatFormatting.GRAY)), false);
    }

    private static void line(CommandSourceStack source, String key, ChatFormatting color, Object... args) {
        source.sendSuccess(() -> Component.literal(localized(source, key, args)).withStyle(color), false);
    }
}
