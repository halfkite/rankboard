package cn.bamgdam.rankboard;

import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.net.URI;

final class TextCompat {
    private static final boolean INTERFACE_EVENTS = ClickEvent.class.isInterface();
    private static final MethodHandle OPEN_URL_CTOR = INTERFACE_EVENTS
            ? resolveClickCtor("$OpenUrl", URI.class) : null;
    private static final MethodHandle RUN_COMMAND_CTOR = INTERFACE_EVENTS
            ? resolveClickCtor("$RunCommand", String.class) : null;
    private static final MethodHandle SUGGEST_COMMAND_CTOR = INTERFACE_EVENTS
            ? resolveClickCtor("$SuggestCommand", String.class) : null;
    private static final MethodHandle SHOW_TEXT_CTOR = HoverEvent.class.isInterface()
            ? resolveHoverCtor() : null;

    private TextCompat() { }

    static Style interactive(Style style, String command, Component hoverText) {
        return style.withClickEvent(runCommand(command)).withHoverEvent(showText(hoverText));
    }

    static Style suggest(Style style, String command, Component hoverText) {
        return style.withClickEvent(suggestCommand(command)).withHoverEvent(showText(hoverText));
    }

    static Style openUrl(Style style, String url, Component hoverText) {
        return style.withClickEvent(openUrlEvent(url)).withHoverEvent(showText(hoverText));
    }

    private static ClickEvent runCommand(String command) {
        if (!INTERFACE_EVENTS) return LegacyEvents.runCommand(command);
        try {
            return (ClickEvent) RUN_COMMAND_CTOR.invoke(command);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not create Minecraft click event RUN_COMMAND", throwable);
        }
    }

    private static ClickEvent suggestCommand(String command) {
        if (!INTERFACE_EVENTS) return LegacyEvents.suggestCommand(command);
        try {
            return (ClickEvent) SUGGEST_COMMAND_CTOR.invoke(command);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not create Minecraft click event SUGGEST_COMMAND", throwable);
        }
    }

    private static ClickEvent openUrlEvent(String url) {
        if (!INTERFACE_EVENTS) return LegacyEvents.openUrl(url);
        try {
            return (ClickEvent) OPEN_URL_CTOR.invoke(URI.create(url));
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not create Minecraft click event OPEN_URL", throwable);
        }
    }

    private static HoverEvent showText(Component text) {
        if (SHOW_TEXT_CTOR == null) return LegacyEvents.showText(text);
        try {
            return (HoverEvent) SHOW_TEXT_CTOR.invoke(text);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not create Minecraft hover event", throwable);
        }
    }

    /** Loaded lazily only on 1.21-1.21.4 where ClickEvent/HoverEvent are concrete classes. */
    private static final class LegacyEvents {
        static ClickEvent runCommand(String command) {
            return new ClickEvent(ClickEvent.Action.RUN_COMMAND, command);
        }

        static ClickEvent suggestCommand(String command) {
            return new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, command);
        }

        static ClickEvent openUrl(String url) {
            return new ClickEvent(ClickEvent.Action.OPEN_URL, url);
        }

        static HoverEvent showText(Component text) {
            return new HoverEvent(HoverEvent.Action.SHOW_TEXT, text);
        }
    }

    private static MethodHandle resolveClickCtor(String suffix, Class<?> parameter) {
        try {
            Class<?> implementation = Class.forName(ClickEvent.class.getName() + suffix, true,
                    ClickEvent.class.getClassLoader());
            return MethodHandles.lookup().findConstructor(implementation, MethodType.methodType(void.class, parameter));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not bind Minecraft click event " + suffix, exception);
        }
    }

    private static MethodHandle resolveHoverCtor() {
        try {
            Class<?> implementation = Class.forName(HoverEvent.class.getName() + "$ShowText", true,
                    HoverEvent.class.getClassLoader());
            return MethodHandles.lookup().findConstructor(implementation, MethodType.methodType(void.class, Component.class));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not bind Minecraft hover event", exception);
        }
    }
}
