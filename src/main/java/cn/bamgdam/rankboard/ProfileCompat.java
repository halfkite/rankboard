package cn.bamgdam.rankboard;

import com.google.common.collect.Multimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Collection;

/** Reads profile data across Authlib's JavaBean (1.21-1.21.8) and record-style (1.21.9-1.21.11) APIs. */
final class ProfileCompat {
    private static final boolean RECORD_PROFILE = GameProfile.class.isRecord();
    private static final MethodHandle PROPERTIES_HANDLE = RECORD_PROFILE ? resolveGetter("properties") : null;
    private static final MethodHandle NAME_HANDLE = RECORD_PROFILE ? resolveGetter("name") : null;

    private ProfileCompat() { }

    @SuppressWarnings("unchecked")
    static Collection<Property> textures(GameProfile profile) {
        if (!RECORD_PROFILE) return profile.getProperties().get("textures");
        try {
            return ((Multimap<String, Property>) PROPERTIES_HANDLE.invoke(profile)).get("textures");
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read player profile textures", throwable);
        }
    }

    static String name(GameProfile profile) {
        if (!RECORD_PROFILE) return profile.getName();
        try {
            return (String) NAME_HANDLE.invokeExact(profile);
        } catch (Throwable throwable) {
            throw new IllegalStateException("Could not read player profile name", throwable);
        }
    }

    private static MethodHandle resolveGetter(String name) {
        try {
            return MethodHandles.lookup().findVirtual(
                    GameProfile.class, name, MethodType.methodType(
                            GameProfile.class.getMethod(name).getReturnType()));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unsupported Authlib GameProfile API: " + name, exception);
        }
    }
}
