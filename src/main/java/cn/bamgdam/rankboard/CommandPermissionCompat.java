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
