package cn.bamgdam.rankboard;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;

import static cn.bamgdam.rankboard.CommandArguments.*;

final class RankingCommands {
    private final RankBoardMod mod;

    private RankingCommands(RankBoardMod mod) {
        this.mod = mod;
    }

    static void register(LiteralArgumentBuilder<CommandSourceStack> root, RankBoardMod mod) {
        new RankingCommands(mod).register(root);
    }

    private void register(LiteralArgumentBuilder<CommandSourceStack> root) {
        root.then(periodArgument().then(metricArgument(false)
                .executes(c -> mod.show(c.getSource(), period(c), metric(c), 10))
                .then(Commands.argument("limit", CommandArguments.integer(1, 50))
                        .executes(c -> mod.show(c.getSource(), period(c), metric(c), IntegerArgumentType.getInteger(c, "limit"))))));
        root.then(Commands.literal("export").requires(CommandPermissionCompat.requiresLevel(2))
                .then(periodArgument().then(metricArgument(true)
                        .executes(c -> mod.exportRanking(c.getSource(), period(c), metric(c))))));
        root.then(Commands.literal("displayfilter").requires(CommandPermissionCompat.requiresLevel(2))
                .executes(c -> mod.metricToggleMenu(c.getSource()))
                .then(metricArgument(true)
                        .then(toggle((c, enabled) -> mod.setMetricDisplay(c.getSource(), metric(c), enabled)))
                        .then(Commands.literal("status").executes(c -> mod.metricDisplayStatus(c.getSource(), metric(c))))));
        root.then(buildColorCommands());
        root.then(buildLabelCommands());
        root.then(buildMetricDataCommands());
    }

    static LiteralArgumentBuilder<CommandSourceStack> selection(boolean vanilla) {
        var selected = metricArgument(vanilla).executes(c -> vanilla
                ? BoardService.writeVanilla(c.getSource(), period(c), metric(c))
                : BoardService.enable(c.getSource(), period(c), metric(c)));
        if (!vanilla) {
            selected.then(Commands.argument("player", EntityArgument.player())
                    .requires(CommandPermissionCompat.requiresLevel(2))
                    .executes(c -> BoardService.enable(c.getSource(), EntityArgument.getPlayer(c, "player"),
                            period(c), metric(c))));
        }
        return Commands.literal("show").then(periodArgument().then(selected));
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildColorCommands() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("color")
                .requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("list").executes(context -> mod.listMetricColors(context.getSource())));
        LiteralArgumentBuilder<CommandSourceStack> reset = Commands.literal("reset")
                .then(Commands.literal("all").executes(context -> mod.resetAllMetricColors(context.getSource())));
        root.then(metricArgument(true)
                .executes(context -> mod.showColorPresets(context.getSource(), metric(context)))
                .then(Commands.argument("value", CommandArguments.word())
                        .suggests(CommandArguments.provider((server, player, context, builder) -> RankBoardMod.suggestColorPresets(builder)))
                        .executes(context -> mod.setMetricColor(context.getSource(), metric(context),
                                StringArgumentType.getString(context, "value")))));
        reset.then(metricArgument(true)
                .executes(context -> mod.resetMetricColor(context.getSource(), metric(context))));
        return root.then(reset);
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildLabelCommands() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("label")
                .requires(CommandPermissionCompat.requiresLevel(2))
                .then(Commands.literal("list").executes(context -> mod.listMetricLabels(context.getSource())));
        LiteralArgumentBuilder<CommandSourceStack> reset = Commands.literal("reset")
                .then(Commands.literal("all").executes(context -> mod.resetAllMetricLabels(context.getSource())));
        root.then(metricArgument(true)
                .executes(context -> mod.showMetricLabel(context.getSource(), metric(context)))
                .then(Commands.argument("name", CommandArguments.greedyString())
                        .executes(context -> mod.setMetricLabel(context.getSource(), metric(context),
                                StringArgumentType.getString(context, "name")))));
        reset.then(metricArgument(true)
                .executes(context -> mod.resetMetricLabel(context.getSource(), metric(context))));
        return root.then(reset);
    }

    private LiteralArgumentBuilder<CommandSourceStack> buildMetricDataCommands() {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("data")
                .requires(CommandPermissionCompat.requiresLevel(2));
        root.then(playerMetricCommand("get", false, false));
        root.then(playerMetricCommand("set", true, false));
        root.then(playerMetricCommand("add", true, true));
        LiteralArgumentBuilder<CommandSourceStack> reset = Commands.literal("reset");
        com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, EntitySelector> resetPlayer =
                Commands.argument("player", EntityArgument.player());
        resetPlayer.then(metricArgument(true)
                .executes(context -> mod.resetMetricData(context.getSource(),
                        EntityArgument.getPlayer(context, "player"), metric(context))));
        resetPlayer.then(Commands.literal("all")
                .executes(context -> mod.resetAllMetricData(context.getSource(),
                        EntityArgument.getPlayer(context, "player"))));
        reset.then(resetPlayer);
        root.then(reset);
        return root;
    }

    private LiteralArgumentBuilder<CommandSourceStack> playerMetricCommand(String operation,
                                                                             boolean takesValue,
                                                                             boolean add) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal(operation);
        com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, EntitySelector> playerNode =
                Commands.argument("player", EntityArgument.player());
        var metricNode = metricArgument(true);
        if (takesValue) {
            metricNode.then(Commands.argument("value", CommandArguments.longArg(0L))
                    .executes(context -> mod.setMetricData(context.getSource(),
                            EntityArgument.getPlayer(context, "player"), metric(context),
                            LongArgumentType.getLong(context, "value"), add)));
        } else {
            metricNode.executes(context -> mod.getMetricData(context.getSource(),
                    EntityArgument.getPlayer(context, "player"), metric(context)));
        }
        playerNode.then(metricNode);
        root.then(playerNode);
        return root;
    }
}
