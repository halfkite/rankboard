package cn.bamgdam.rankboard;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

/** Small parent-loader bridge used by mixins in the NeoForge universal jar. */
public final class UniversalBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger("rankboard-universal");
    private static volatile ClassLoader implementationLoader;
    private static volatile ClassLoader resolvedLoader;
    private static volatile MethodHandle decorateHandle;

    private UniversalBridge() { }

    static void setImplementationLoader(ClassLoader loader) {
        implementationLoader = loader;
        resolvedLoader = null;
        decorateHandle = null;
    }

    public static Component decorate(ServerPlayer player, Component fallback) {
        ClassLoader target = implementationLoader;
        if (target == null) return PlayerNameColors.decorate(player, fallback);
        try {
            MethodHandle handle = resolveDecorateHandle(target);
            if (handle != null) return (Component) handle.invokeExact(player, fallback);
        } catch (Throwable throwable) {
            LOGGER.warn("Could not delegate player-name decoration", throwable);
        }
        return fallback;
    }

    private static MethodHandle resolveDecorateHandle(ClassLoader target) throws ReflectiveOperationException {
        MethodHandle cached = decorateHandle;
        if (cached != null && resolvedLoader == target) return cached;
        synchronized (UniversalBridge.class) {
            cached = decorateHandle;
            if (cached != null && resolvedLoader == target) return cached;
            Class<?> colors = Class.forName("cn.bamgdam.rankboard.PlayerNameColors", true, target);
            MethodHandle handle = MethodHandles.publicLookup().findStatic(
                    colors, "decorate", MethodType.methodType(Component.class, ServerPlayer.class, Component.class));
            resolvedLoader = target;
            decorateHandle = handle;
            return handle;
        }
    }
}
