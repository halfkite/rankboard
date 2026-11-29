package cn.bamgdam.rankboard;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.permissions.Permission;
import net.minecraft.server.permissions.PermissionLevel;

final class CommandPermissionCompat {
    private static final Permission[] LEVELS = {
            new Permission.HasCommandLevel(PermissionLevel.byId(0)),
            new Permission.HasCommandLevel(PermissionLevel.byId(1)),
            new Permission.HasCommandLevel(PermissionLevel.byId(2)),
            new Permission.HasCommandLevel(PermissionLevel.byId(3)),
            new Permission.HasCommandLevel(PermissionLevel.byId(4))
    };

    private CommandPermissionCompat() { }

    static boolean has(CommandSourceStack source, int level) {
        Permission permission = level >= 0 && level < LEVELS.length
                ? LEVELS[level]
                : new Permission.HasCommandLevel(PermissionLevel.byId(level));
        return source.permissions().hasPermission(permission);
    }
}
