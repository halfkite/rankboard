package cn.bamgdam.rankboard;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import java.util.Collection;

/** Reads profile data directly on record-style Authlib (1.21.9+ / 26.x). */
final class ProfileCompat {
    private ProfileCompat() { }

    static Collection<Property> textures(GameProfile profile) {
        return profile.properties().get("textures");
    }
}
