package cn.bamgdam.rankboard;

import net.minecraft.commands.CommandSourceStack;
//#if MC >= 12111
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;
//#endif

final class CommandPermissionCompat {
    //#if MC >= 12111
    private static final Permission[] LEVELS = {
            new Permission.HasCommandLevel(PermissionLevel.byId(0)),
            new Permission.HasCommandLevel(PermissionLevel.byId(1)),
            new Permission.HasCommandLevel(PermissionLevel.byId(2)),
            new Permission.HasCommandLevel(PermissionLevel.byId(3)),
            new Permission.HasCommandLevel(PermissionLevel.byId(4))
    };
    //#endif

    private CommandPermissionCompat() { }

    static java.util.function.Predicate<CommandSourceStack> requiresLevel(int level) {
        //#if MC >= 260400
        return net.minecraft.commands.Commands.hasPermission(
                new net.minecraft.server.permissions.PermissionCheck.Require(LEVELS[level]));
        //#else
        //$$ return source -> has(source, level);
        //#endif
    }

    static java.util.function.Predicate<CommandSourceStack> helpRequirement() {
        //#if MC >= 260400
        return net.minecraft.commands.Commands.hasPermission(HelpCheck.INSTANCE);
        //#else
        //$$ return source -> RankBoardConfig.get().helpVisible(source);
        //#endif
    }

    //#if MC >= 260400
    // The server constructs its command tree before RankBoard loads the world configuration.
    private enum HelpCheck implements net.minecraft.server.permissions.PermissionCheck {
        INSTANCE;

        @Override
        public boolean check(net.minecraft.server.permissions.PermissionSet permissions) {
            return switch (RankBoardConfig.get().helpVisibility) {
                case ALL -> true;
                case OP -> permissions.hasPermission(LEVELS[2]);
                case HIDDEN -> false;
            };
        }

        @Override
        public com.mojang.serialization.MapCodec<HelpCheck> codec() {
            return com.mojang.serialization.MapCodec.unit(INSTANCE);
        }
    }
    //#endif

    static boolean has(CommandSourceStack source, int level) {
        //#if MC >= 12111
        Permission permission = level >= 0 && level < LEVELS.length
                ? LEVELS[level]
                : new Permission.HasCommandLevel(PermissionLevel.byId(level));
        return source.permissions().hasPermission(permission);
        //#else
        //$$ return source.hasPermission(level);
        //#endif
    }
}
