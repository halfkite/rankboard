package cn.bamgdam.rankboard;

//#if MC >= 12105
import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
//#if MC >= 260000
import net.minecraft.resources.Identifier;
//#endif
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.saveddata.SavedDataType;
//#else
//$$ import net.minecraft.server.MinecraftServer;
//$$ import net.minecraft.util.datafix.DataFixTypes;
//$$ import net.minecraft.world.level.saveddata.SavedData;
//#endif

final class PersistentStateCompat {
    //#if MC < 12105
    //$$ private static final SavedData.Factory<LeaderboardState> FACTORY = new SavedData.Factory<>(
    //$$         LeaderboardState::new, LeaderboardState::fromNbt, DataFixTypes.SAVED_DATA_SCOREBOARD);
    //#endif

    private PersistentStateCompat() { }

    static LeaderboardState get(MinecraftServer server, String id) {
        //#if MC >= 260000
        SavedDataType<LeaderboardState> type = new SavedDataType<>(Identifier.withDefaultNamespace(id),
                LeaderboardState::new, codec(server.registryAccess()), DataFixTypes.SAVED_DATA_SCOREBOARD);
        return server.overworld().getDataStorage().computeIfAbsent(type);
        //#elseif MC >= 12105
        //$$ SavedDataType<LeaderboardState> type = new SavedDataType<>(id,
        //$$         LeaderboardState::new, codec(server.registryAccess()), DataFixTypes.SAVED_DATA_SCOREBOARD);
        //$$ return server.overworld().getDataStorage().computeIfAbsent(type);
        //#else
        //$$ return server.overworld().getDataStorage().computeIfAbsent(FACTORY, id);
        //#endif
    }

    //#if MC >= 12105
    private static Codec<LeaderboardState> codec(HolderLookup.Provider lookup) {
        return CompoundTag.CODEC.xmap(
                nbt -> LeaderboardState.fromNbt(nbt, lookup),
                state -> state.writeNbt(new CompoundTag(), lookup));
    }
    //#endif
}
