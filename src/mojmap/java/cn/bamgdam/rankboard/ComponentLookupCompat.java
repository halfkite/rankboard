package cn.bamgdam.rankboard;

import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;

/** Reads an item component across Minecraft 1.21+ DataComponentMap API revisions without reflection. */
final class ComponentLookupCompat {
    private ComponentLookupCompat() { }

    static boolean has(DataComponentMap components, DataComponentType<?> componentType) {
        return components.keySet().contains(componentType);
    }
}
