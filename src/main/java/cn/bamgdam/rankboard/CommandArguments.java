package cn.bamgdam.rankboard;

import cn.bamgdam.rankboard.RankBoardMod.Metric;
import cn.bamgdam.rankboard.RankBoardMod.Period;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

final class CommandArguments {
    private static final Map<String, Period> PERIODS = index(Period.values(), p -> p.command);
    private static final Map<String, Metric> METRICS = index(Metric.values(), m -> m.command);
    private static final List<String> SWITCHES = List.of("true", "false");

    private CommandArguments() { }

    static ArgumentType<String> word() {
        //#if MC >= 260400
        return net.minecraft.commands.arguments.StringArgument.word();
        //#else
        //$$ return com.mojang.brigadier.arguments.StringArgumentType.word();
        //#endif
    }

    static ArgumentType<String> greedyString() {
        //#if MC >= 260400
        return net.minecraft.commands.arguments.StringArgument.greedyString();
        //#else
        //$$ return com.mojang.brigadier.arguments.StringArgumentType.greedyString();
        //#endif
    }

    static ArgumentType<Long> longArg(long min) {
        //#if MC >= 260400
        return net.minecraft.commands.arguments.LongArgument.longArg(min);
        //#else
        //$$ return com.mojang.brigadier.arguments.LongArgumentType.longArg(min);
        //#endif
    }

    static ArgumentType<Integer> integer(int min) {
        //#if MC >= 260400
        return net.minecraft.commands.arguments.IntegerArgument.integer(min);
        //#else
        //$$ return com.mojang.brigadier.arguments.IntegerArgumentType.integer(min);
        //#endif
    }

    static ArgumentType<Integer> integer(int min, int max) {
        //#if MC >= 260400
        return net.minecraft.commands.arguments.IntegerArgument.integer(min, max);
        //#else
        //$$ return com.mojang.brigadier.arguments.IntegerArgumentType.integer(min, max);
        //#endif
    }

    @FunctionalInterface
    interface Completion {
        CompletableFuture<Suggestions> complete(MinecraftServer server, ServerPlayer player,
                                                CommandContext<?> context, SuggestionsBuilder builder);
    }

    static SuggestionProvider<CommandSourceStack> provider(Completion completion) {
        //#if MC >= 260400
        net.minecraft.commands.suggestions.ServerOnlyCustomSuggestion suggestion = (server, context, builder) ->
                completion.complete(server, context.getSource().entity() instanceof ServerPlayer player ? player : null,
                        context, builder);
        return suggestion.toBrigadier();
        //#else
        //$$ return (context, builder) -> completion.complete(context.getSource().getServer(),
        //$$         context.getSource().getEntity() instanceof ServerPlayer player ? player : null, context, builder);
        //#endif
    }

    static CompletableFuture<Suggestions> suggest(Iterable<String> values, SuggestionsBuilder builder) {
        //#if MC >= 260400
        return net.minecraft.commands.suggestions.SuggestionContext.suggest(values, builder);
        //#else
        //$$ return net.minecraft.commands.SharedSuggestionProvider.suggest(values, builder);
        //#endif
    }

    private static <T> Map<String, T> index(T[] values, Function<T, String> name) {
        var result = new LinkedHashMap<String, T>();
        for (T value : values) result.put(name.apply(value), value);
        return result;
    }

    static RequiredArgumentBuilder<CommandSourceStack, String> periodArgument() {
        return Commands.argument("period", word()).suggests(provider((server, player, context, builder) -> {
            String prefix = builder.getRemainingLowerCase();
            PERIODS.forEach((key, period) -> {
                if (key.startsWith(prefix)) builder.suggest(key,
                        Component.literal(player == null ? period.label : RankBoardMod.localizedPeriod(player, period)));
            });
            return builder.buildFuture();
        }));
    }

    static RequiredArgumentBuilder<CommandSourceStack, String> metricArgument(boolean includeDisabled) {
        return Commands.argument("metric", word()).suggests(provider((server, player, context, builder) -> {
            if (context.getNodes().stream().anyMatch(n -> n.getNode().getName().equals("period"))
                    && !PERIODS.containsKey(StringArgumentType.getString(context, "period"))) {
                return builder.buildFuture();
            }
            LeaderboardState state = includeDisabled ? null : LeaderboardState.get(server);
            String prefix = builder.getRemainingLowerCase();
            METRICS.forEach((key, metric) -> {
                if (key.startsWith(prefix) && (state == null || state.isMetricDisplayEnabled(metric))) {
                    builder.suggest(key, Component.literal(player == null ? metric.label() : RankBoardMod.localizedMetric(player, metric)));
                }
            });
            return builder.buildFuture();
        }));
    }

    static Period period(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return parse(context, "period", PERIODS);
    }

    static Metric metric(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        return parse(context, "metric", METRICS);
    }

    private static <T> T parse(CommandContext<CommandSourceStack> context, String key, Map<String, T> options)
            throws CommandSyntaxException {
        String value = StringArgumentType.getString(context, key);
        T parsed = options.get(value);
        if (parsed == null) throw invalid(context, key, value);
        return parsed;
    }

    private static CommandSyntaxException invalid(CommandContext<CommandSourceStack> context, String key, String value) {
        return new SimpleCommandExceptionType(Component.literal(
                RankBoardMod.localized(context.getSource(), "command.invalid_" + key, value))).create();
    }

    @FunctionalInterface
    interface Toggle {
        int apply(CommandContext<CommandSourceStack> context, boolean enabled) throws CommandSyntaxException;
    }

    static RequiredArgumentBuilder<CommandSourceStack, String> toggle(Toggle action) {
        return Commands.argument("enabled", word())
                .suggests(provider((server, player, context, builder) -> suggest(SWITCHES, builder)))
                .executes(context -> {
                    String value = StringArgumentType.getString(context, "enabled");
                    boolean enabled = switch (value) {
                        case "true", "on", "enable" -> true;
                        case "false", "off", "disable" -> false;
                        default -> throw invalid(context, "enabled", value);
                    };
                    return action.apply(context, enabled);
                });
    }
}
