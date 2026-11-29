package cn.bamgdam.rankboard;

import net.minecraft.component.ComponentMap;
import net.minecraft.component.ComponentType;

/** Reads an item component across Minecraft 1.21 ComponentMap API revisions without reflection. */
final class ComponentLookupCompat {
    private ComponentLookupCompat() { }

    static boolean has(ComponentMap components, ComponentType<?> componentType) {
        return components.getTypes().contains(componentType);
    }
}
