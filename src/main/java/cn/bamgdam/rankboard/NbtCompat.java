package cn.bamgdam.rankboard;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.nbt.NbtList;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.UUID;

final class NbtCompat {
    private static final boolean LEGACY_NBT = isLegacyNbt();
    private static final MethodHandle GET_BOOLEAN = LEGACY_NBT ? null : resolve(NbtCompound.class,
            new String[]{"method_68566", "getBoolean"}, new Class<?>[]{String.class, boolean.class});
    private static final MethodHandle GET_LONG = LEGACY_NBT ? null : resolve(NbtCompound.class,
            new String[]{"method_68080", "getLong"}, new Class<?>[]{String.class, long.class});
    private static final MethodHandle GET_STRING = LEGACY_NBT ? null : resolve(NbtCompound.class,
            new String[]{"method_68564", "getString"}, new Class<?>[]{String.class, String.class});
    private static final MethodHandle AS_STRING = LEGACY_NBT ? null : resolve(NbtElement.class,
            new String[]{"method_68658", "asString"}, new Class<?>[0]);
    private static final MethodHandle GET_LIST = LEGACY_NBT ? null : resolve(NbtCompound.class,
            new String[]{"method_68569", "getListOrEmpty"}, new Class<?>[]{String.class});
    private static final MethodHandle GET_COMPOUND = LEGACY_NBT ? null : resolve(NbtCompound.class,
            new String[]{"method_68568", "getCompoundOrEmpty"}, new Class<?>[]{String.class});
    private static final MethodHandle PUT_UUID = LEGACY_NBT ? null : resolveBySignature(
            NbtCompound.class, void.class, String.class, UUID.class);
    private static final MethodHandle GET_UUID = LEGACY_NBT ? null : resolveBySignature(
            NbtCompound.class, UUID.class, String.class);

    private NbtCompat() { }

    static boolean getBoolean(NbtCompound nbt, String key) {
        if (LEGACY_NBT) return nbt.getBoolean(key);
        try {
            Object value = unwrap(GET_BOOLEAN.invoke(nbt, key, false));
            return value instanceof Boolean result && result;
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT boolean", throwable);
        }
    }

    static long getLong(NbtCompound nbt, String key) {
        if (LEGACY_NBT) return nbt.getLong(key);
        try {
            Object value = unwrap(GET_LONG.invoke(nbt, key, 0L));
            return value instanceof Number number ? number.longValue() : 0L;
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT long", throwable);
        }
    }

    static String getString(NbtCompound nbt, String key) {
        if (LEGACY_NBT) return nbt.getString(key);
        try {
            Object value = unwrap(GET_STRING.invoke(nbt, key, ""));
            return value instanceof String result ? result : "";
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT string", throwable);
        }
    }

    static String asString(NbtElement element) {
        if (LEGACY_NBT) return element.asString();
        try {
            Object value = unwrap(AS_STRING.invoke(element));
            return value instanceof String result ? result : "";
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT element", throwable);
        }
    }

    static NbtList getList(NbtCompound nbt, String key, byte type) {
        if (LEGACY_NBT) return nbt.getList(key, (int) type);
        try {
            Object value = unwrap(GET_LIST.invoke(nbt, key));
            return value instanceof NbtList list ? list : new NbtList();
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT list", throwable);
        }
    }

    static NbtCompound getCompound(NbtCompound nbt, String key) {
        if (LEGACY_NBT) return nbt.getCompound(key);
        try {
            Object value = unwrap(GET_COMPOUND.invoke(nbt, key));
            return value instanceof NbtCompound compound ? compound : new NbtCompound();
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read a RankBoard NBT compound", throwable);
        }
    }

    static void putUuid(NbtCompound nbt, String key, UUID uuid) {
        if (LEGACY_NBT) {
            nbt.putUuid(key, uuid);
            return;
        }
        if (PUT_UUID == null) {
            nbt.putString(key, uuid.toString());
            return;
        }
        try {
            PUT_UUID.invoke(nbt, key, uuid);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not store a RankBoard UUID", throwable);
        }
    }

    static UUID getUuid(NbtCompound nbt, String key) {
        if (LEGACY_NBT) return nbt.getUuid(key);
        if (GET_UUID != null) {
            try {
                return (UUID) GET_UUID.invoke(nbt, key);
            } catch (Throwable throwable) {
                throw new IllegalStateException("Could not read a RankBoard UUID", throwable);
            }
        }
        try {
            return UUID.fromString(getString(nbt, key));
        } catch (RuntimeException exception) {
            throw new IllegalStateException("Could not read a RankBoard UUID", exception);
        }
    }

    private static boolean isLegacyNbt() {
        for (String name : new String[]{"method_10577", "getBoolean"}) {
            try {
                if (NbtCompound.class.getMethod(name, String.class).getReturnType() == boolean.class) {
                    return true;
                }
            } catch (NoSuchMethodException ignored) { }
        }
        return false;
    }

    private static MethodHandle resolve(Class<?> owner, String[] names, Class<?>[] parameterTypes) {
        for (String name : names) {
            try {
                Method method = owner.getMethod(name, parameterTypes);
                return MethodHandles.lookup().unreflect(method);
            } catch (NoSuchMethodException ignored) {
            } catch (IllegalAccessException exception) {
                throw new IllegalStateException("Could not bind NBT method " + name, exception);
            }
        }
        throw new IllegalStateException("Missing RankBoard NBT method on " + owner.getName());
    }

    private static MethodHandle resolveBySignature(Class<?> owner, Class<?> returnType, Class<?>... parameterTypes) {
        for (Method method : owner.getMethods()) {
            if (method.getReturnType() != returnType) continue;
            if (java.util.Arrays.equals(method.getParameterTypes(), parameterTypes)) {
                try {
                    return MethodHandles.lookup().unreflect(method);
                } catch (IllegalAccessException exception) {
                    throw new IllegalStateException("Could not bind NBT method " + method.getName(), exception);
                }
            }
        }
        return null;
    }

    private static Object unwrap(Object value) {
        return value instanceof Optional<?> optional ? optional.orElse(null) : value;
    }
}
