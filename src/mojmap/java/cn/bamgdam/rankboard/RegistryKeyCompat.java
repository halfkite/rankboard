package cn.bamgdam.rankboard;

import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;

import java.util.Optional;

/** Resolves registry identifiers without linking to a version-specific return type or reflection. */
final class RegistryKeyCompat {
    private RegistryKeyCompat() {}

    @SuppressWarnings({"unchecked", "rawtypes"})
    static String id(Registry<?> registry, Object value) {
        Optional<?> optional = ((Registry) registry).getResourceKey(value);
        ResourceKey<?> key = optional.isPresent() ? (ResourceKey<?>) optional.get() : null;
        if (key == null) throw new IllegalArgumentException("Unregistered value: " + value);
        String text = key.toString();
        int slash = text.indexOf(" / ");
        int end = text.lastIndexOf(']');
        if (slash >= 0 && end > slash + 3) {
            return text.substring(slash + 3, end);
        }
        throw new IllegalStateException("Unexpected ResourceKey format: " + text);
    }

    static String path(Registry<?> registry, Object value) {
        String id = id(registry, value);
        int separator = id.indexOf(':');
        return separator >= 0 ? id.substring(separator + 1) : id;
    }
}
