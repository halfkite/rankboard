package cn.bamgdam.rankboard;

//#if MC >= 12109
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.players.NameAndId;
//#else
//$$ import com.mojang.authlib.GameProfile;
//$$ import net.minecraft.server.MinecraftServer;
//#endif

import java.util.UUID;

final class PlayerDirectoryCompat {
    private PlayerDirectoryCompat() { }

    static boolean isAllowed(MinecraftServer server, UUID uuid, String name) {
        //#if MC >= 12109
        return server.getPlayerList().getWhiteList().isWhiteListed(new NameAndId(uuid, name));
        //#else
        //$$ return server.getPlayerList().getWhiteList().isWhiteListed(new GameProfile(uuid, name));
        //#endif
    }

    static void cache(MinecraftServer server, UUID uuid, String name) {
        //#if MC >= 12109
        var cache = server.services().nameToIdCache();
        cache.add(new NameAndId(uuid, name));
        cache.save();
        //#else
        //$$ var cache = server.getProfileCache();
        //$$ if (cache != null) {
        //$$     cache.add(new GameProfile(uuid, name));
        //$$     cache.save();
        //$$ }
        //#endif
    }

    static void saveCache(MinecraftServer server) {
        //#if MC >= 12109
        server.services().nameToIdCache().save();
        //#else
        //$$ var cache = server.getProfileCache();
        //$$ if (cache != null) cache.save();
        //#endif
    }
}
