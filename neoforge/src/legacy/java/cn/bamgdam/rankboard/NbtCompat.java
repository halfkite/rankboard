package cn.bamgdam.rankboard;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

final class NbtCompat {
    private static final boolean LEGACY_NBT = isLegacyNbt();
    private static final MethodHandle GET_BOOLEAN_OR = LEGACY_NBT ? null : resolve(CompoundTag.class, "getBooleanOr", String.class, boolean.class);
    private static final MethodHandle GET_LONG_OR = LEGACY_NBT ? null : resolve(CompoundTag.class, "getLongOr", String.class, long.class);
    private static final MethodHandle GET_STRING_OR = LEGACY_NBT ? null : resolve(CompoundTag.class, "getStringOr", String.class, String.class);
    private static final MethodHandle AS_STRING = LEGACY_NBT ? null : resolve(Tag.class, "asString");
    private static final MethodHandle GET_LIST_OR_EMPTY = LEGACY_NBT ? null : resolve(CompoundTag.class, "getListOrEmpty", String.class);
    private static final MethodHandle GET_COMPOUND = LEGACY_NBT ? null : resolve(CompoundTag.class, "getCompound", String.class);
    private static final MethodHandle PUT_UUID = LEGACY_NBT ? null : resolveOptional(CompoundTag.class, "putUUID", String.class, UUID.class);
    private static final MethodHandle GET_UUID = LEGACY_NBT ? null : resolveOptional(CompoundTag.class, "getUUID", String.class);
    private static final MethodHandle GET_INT_ARRAY = LEGACY_NBT ? null : resolveOptional(CompoundTag.class, "getIntArray", String.class);

    private NbtCompat() { }

    static boolean getBoolean(CompoundTag nbt, String key) {
        if (LEGACY_NBT) return nbt.getBoolean(key);
        try {
            return (Boolean) GET_BOOLEAN_OR.invoke(nbt, key, false);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call CompoundTag.getBooleanOr", throwable);
        }
    }

    static long getLong(CompoundTag nbt, String key) {
        if (LEGACY_NBT) return nbt.getLong(key);
        try {
            return (Long) GET_LONG_OR.invoke(nbt, key, 0L);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call CompoundTag.getLongOr", throwable);
        }
    }

    static String getString(CompoundTag nbt, String key) {
        if (LEGACY_NBT) return nbt.getString(key);
        try {
            return unwrap(GET_STRING_OR.invoke(nbt, key, ""), "");
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call CompoundTag.getStringOr", throwable);
        }
    }

    static String asString(Tag element) {
        if (LEGACY_NBT) return element.getAsString();
        try {
            return unwrap(AS_STRING.invoke(element), "");
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call Tag.asString", throwable);
        }
    }

    static ListTag getList(CompoundTag nbt, String key, byte type) {
        if (LEGACY_NBT) return nbt.getList(key, (int) type);
        try {
            return (ListTag) GET_LIST_OR_EMPTY.invoke(nbt, key);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call CompoundTag.getListOrEmpty", throwable);
        }
    }

    static CompoundTag getCompound(CompoundTag nbt, String key) {
        if (LEGACY_NBT) return nbt.getCompound(key);
        try {
            Object value = GET_COMPOUND.invoke(nbt, key);
            if (value instanceof Optional<?> optional) return (CompoundTag) optional.orElseThrow();
            return (CompoundTag) value;
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not call CompoundTag.getCompound", throwable);
        }
    }

    static void putUuid(CompoundTag nbt, String key, UUID uuid) {
        if (LEGACY_NBT) {
            nbt.putUUID(key, uuid);
            return;
        }
        if (PUT_UUID != null) {
            try {
                PUT_UUID.invoke(nbt, key, uuid);
                return;
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not call CompoundTag.putUUID", throwable);
            }
        }
        nbt.putString(key, uuid.toString());
    }

    static UUID getUuid(CompoundTag nbt, String key) {
        if (LEGACY_NBT) return nbt.getUUID(key);
        if (GET_UUID != null) {
            try {
                Object old = GET_UUID.invoke(nbt, key);
                if (old instanceof UUID uuid) return uuid;
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not call CompoundTag.getUUID", throwable);
            }
        }
        String value = getString(nbt, key);
        if (!value.isEmpty()) return UUID.fromString(value);
        if (GET_INT_ARRAY != null) {
            try {
                Object ints = GET_INT_ARRAY.invoke(nbt, key);
                if (ints instanceof Optional<?> optional) ints = optional.orElse(null);
                if (ints instanceof int[] parts && parts.length == 4) {
                    long most = ((long) parts[0] << 32) | (parts[1] & 0xffffffffL);
                    long least = ((long) parts[2] << 32) | (parts[3] & 0xffffffffL);
                    return new UUID(most, least);
                }
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not call CompoundTag.getIntArray", throwable);
            }
        }
        throw new IllegalStateException("No UUID data for NBT key " + key);
    }

    private static boolean isLegacyNbt() {
        try {
            return CompoundTag.class.getMethod("getBoolean", String.class).getReturnType() == boolean.class;
        } catch (NoSuchMethodException ignored) {
            return false;
        }
    }

    private static MethodHandle resolve(Class<?> owner, String name, Class<?>... parameterTypes) {
        MethodHandle handle = resolveOptional(owner, name, parameterTypes);
        if (handle == null) throw new IllegalStateException("Missing " + owner.getName() + "." + name);
        return handle;
    }

    private static MethodHandle resolveOptional(Class<?> owner, String name, Class<?>... parameterTypes) {
        try {
            Method method = owner.getMethod(name, parameterTypes);
            return MethodHandles.lookup().unreflect(method);
        } catch (NoSuchMethodException ignored) {
            return null;
        } catch (IllegalAccessException exception) {
            throw new IllegalStateException("Could not bind " + owner.getName() + "." + name, exception);
        }
    }

    private static String unwrap(Object value, String fallback) {
        if (value instanceof Optional<?> optional) return optional.map(Object::toString).orElse(fallback);
        return value instanceof String text ? text : fallback;
    }
}
