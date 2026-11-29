package cn.bamgdam.rankboard;

import java.util.UUID;
//#if MC >= 12105
import net.minecraft.core.UUIDUtil;
//#endif
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

final class NbtCompat {
    private NbtCompat() { }

    //#if MC >= 12105
    static boolean getBoolean(CompoundTag nbt, String key) { return nbt.getBooleanOr(key, false); }
    static long getLong(CompoundTag nbt, String key) { return nbt.getLongOr(key, 0L); }
    static String getString(CompoundTag nbt, String key) { return nbt.getStringOr(key, ""); }
    static String asString(Tag element) { return element.asString().orElse(""); }
    static CompoundTag getCompound(CompoundTag nbt, String key) { return nbt.getCompound(key).orElseThrow(); }
    static ListTag getList(CompoundTag nbt, String key, byte type) { return nbt.getListOrEmpty(key); }
    static void putUuid(CompoundTag nbt, String key, UUID uuid) { nbt.putString(key, uuid.toString()); }

    static UUID getUuid(CompoundTag nbt, String key) {
        String value = nbt.getStringOr(key, "");
        if (!value.isEmpty()) return UUID.fromString(value);
        return nbt.getIntArray(key).map(UUIDUtil::uuidFromIntArray).orElseThrow();
    }
    //#else
    //$$ static boolean getBoolean(CompoundTag nbt, String key) { return nbt.getBoolean(key); }
    //$$ static long getLong(CompoundTag nbt, String key) { return nbt.getLong(key); }
    //$$ static String getString(CompoundTag nbt, String key) { return nbt.getString(key); }
    //$$ static String asString(Tag element) { return element.getAsString(); }
    //$$ static CompoundTag getCompound(CompoundTag nbt, String key) { return nbt.getCompound(key); }
    //$$ static ListTag getList(CompoundTag nbt, String key, byte type) { return nbt.getList(key, type); }
    //$$ static void putUuid(CompoundTag nbt, String key, UUID uuid) { nbt.putUUID(key, uuid); }
    //$$
    //$$ static UUID getUuid(CompoundTag nbt, String key) {
    //$$     if (nbt.hasUUID(key)) return nbt.getUUID(key);
    //$$     return UUID.fromString(nbt.getString(key));
    //$$ }
    //#endif
}
