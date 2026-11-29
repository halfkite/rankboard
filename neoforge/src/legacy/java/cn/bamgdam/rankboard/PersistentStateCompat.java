package cn.bamgdam.rankboard;

import com.mojang.serialization.Codec;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.level.storage.DimensionDataStorage;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.function.Supplier;

/** Bridges the 1.21.4 SavedData.Factory API and the 1.21.5+ SavedDataType API. */
final class PersistentStateCompat {
    private static final String MODERN_TYPE = "net.minecraft.world.level.saveddata.SavedDataType";
    private static final Method COMPUTE_IF_ABSENT = findComputeIfAbsent();
    private static final boolean LEGACY_API = COMPUTE_IF_ABSENT.getParameterCount() == 2;

    private PersistentStateCompat() { }

    static LeaderboardState get(MinecraftServer server, String id) {
        DimensionDataStorage storage = server.overworld().getDataStorage();
        if (LEGACY_API) {
            return LegacyLoader.get(storage, id);
        }
        Class<?> parameterType = COMPUTE_IF_ABSENT.getParameterTypes()[0];
        Object stateType = createType(parameterType, server, id);
        try {
            return LeaderboardState.class.cast(COMPUTE_IF_ABSENT.invoke(storage, stateType));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not load RankBoard persistent state", unwrap(exception));
        }
    }

    /** Loaded lazily only on 1.21-1.21.4 where SavedData.Factory exists. */
    private static final class LegacyLoader {
        private static final net.minecraft.world.level.saveddata.SavedData.Factory<LeaderboardState> FACTORY =
                new net.minecraft.world.level.saveddata.SavedData.Factory<>(
                        LeaderboardState::new, LeaderboardState::fromNbt, DataFixTypes.SAVED_DATA_SCOREBOARD);

        static LeaderboardState get(DimensionDataStorage storage, String id) {
            return storage.computeIfAbsent(FACTORY, id);
        }
    }

    private static Method findComputeIfAbsent() {
        for (Method method : DimensionDataStorage.class.getMethods()) {
            if (method.getName().equals("computeIfAbsent")
                    && (method.getParameterCount() == 1
                    || (method.getParameterCount() == 2 && method.getParameterTypes()[1] == String.class))
                    && method.getReturnType().isAssignableFrom(LeaderboardState.class)) {
                return method;
            }
        }
        throw new IllegalStateException("Could not find DimensionDataStorage.computeIfAbsent");
    }

    private static Object createType(Class<?> parameterType, MinecraftServer server, String id) {
        try {
            Class<?> modernType = Class.forName(MODERN_TYPE, true, PersistentStateCompat.class.getClassLoader());
            if (!parameterType.isAssignableFrom(modernType)) {
                throw new IllegalStateException("Unexpected modern saved-data type " + parameterType.getName());
            }
            for (Constructor<?> constructor : modernType.getDeclaredConstructors()) {
                Object[] arguments = constructorArguments(constructor, server, id);
                if (arguments == null) continue;
                if (!constructor.canAccess(null)) constructor.setAccessible(true);
                return constructor.newInstance(arguments);
            }
            throw new NoSuchMethodException("No compatible SavedDataType constructor");
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not create Minecraft SavedDataType", unwrap(exception));
        }
    }

    private static Object[] constructorArguments(Constructor<?> constructor, MinecraftServer server, String id) {
        Class<?>[] parameterTypes = constructor.getParameterTypes();
        Object[] arguments = new Object[parameterTypes.length];
        boolean hasId = false;
        boolean hasFactory = false;
        boolean hasCodec = false;
        boolean hasFixType = false;
        for (int index = 0; index < parameterTypes.length; index++) {
            Class<?> type = parameterTypes[index];
            if (type == String.class) {
                arguments[index] = id;
                hasId = true;
            } else if (type == DataFixTypes.class) {
                arguments[index] = DataFixTypes.SAVED_DATA_SCOREBOARD;
                hasFixType = true;
            } else if (Supplier.class.isAssignableFrom(type)) {
                arguments[index] = (Supplier<LeaderboardState>) LeaderboardState::new;
                hasFactory = true;
            } else if (type == Codec.class) {
                arguments[index] = codec(server.registryAccess());
                hasCodec = true;
            } else {
                return null;
            }
        }
        return hasId && hasFactory && hasFixType && hasCodec ? arguments : null;
    }

    private static Codec<LeaderboardState> codec(HolderLookup.Provider lookup) {
        return CompoundTag.CODEC.xmap(
                nbt -> LeaderboardState.fromNbt(nbt, lookup),
                state -> writeState(state, lookup));
    }

    private static CompoundTag writeState(LeaderboardState state, HolderLookup.Provider lookup) {
        for (String name : new String[]{"writeNbt", "save"}) {
            try {
                Method method = state.getClass().getMethod(name, CompoundTag.class, HolderLookup.Provider.class);
                return (CompoundTag) method.invoke(state, new CompoundTag(), lookup);
            } catch (NoSuchMethodException ignored) {
            } catch (ReflectiveOperationException exception) {
                throw new IllegalStateException("Could not serialize RankBoard persistent state", unwrap(exception));
            }
        }
        throw new IllegalStateException("No compatible LeaderboardState serializer");
    }

    private static Throwable unwrap(ReflectiveOperationException exception) {
        return exception instanceof InvocationTargetException invocation && invocation.getCause() != null
                ? invocation.getCause() : exception;
    }
}
