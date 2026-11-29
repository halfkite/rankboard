package cn.bamgdam.rankboard;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;

import java.util.Collection;

final class ProfileCompat {
    private ProfileCompat() { }

    static Collection<Property> textures(GameProfile profile) {
        //#if MC >= 12109
        return profile.properties().get("textures");
        //#else
        //$$ return profile.getProperties().get("textures");
        //#endif
    }
}
