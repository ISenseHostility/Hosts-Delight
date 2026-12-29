package hostsdelight.compat;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.monster.warden.Warden;

/** What has got another name in Minecraft 26.2. */
public final class Renamed {
    public static final EntityType<Warden> WARDEN = EntityTypes.WARDEN;

    public static boolean isInstant(MobEffect effect) {
        return effect.isInstantaneous();
    }

    private Renamed() {
    }
}
