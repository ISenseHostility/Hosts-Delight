package hostsdelight.guest;

import hostsdelight.block.CandelabraBlockEntity;
import hostsdelight.block.SupperTableBlock;
import hostsdelight.block.SupperTableBlockEntity;
import hostsdelight.registry.ModAttachments;
import hostsdelight.registry.ModTags;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.SpawnUtil;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.phys.Vec3;

/** A dinner in the Deep Dark. Only the Warden comes, it eats everything, and it does so in silence. */
public class WardenFeast extends Dinner {
    /** How many different dishes it takes to interest a Warden. */
    public static final int DISHES = 5;

    private static final double HEARING = 16.0;
    private static final int PATIENCE = 3;
    /** Time between two noises that count, which is also how long the Warden stops to listen. */
    private static final int LISTEN_TICKS = 40;
    private static final int SPAWN_ATTEMPTS = 10;
    private static final int RESUME_TICKS = 100;

    /** Anywhere a Warden could normally climb out, except through the middle of dinner. */
    private static final SpawnUtil.Strategy BESIDE_THE_TABLE = (level, groundPos, ground, pos, state) ->
            !(ground.getBlock() instanceof SupperTableBlock) && SpawnUtil.Strategy.ON_TOP_OF_COLLIDER.canSpawnOn(level, groundPos, ground, pos, state);

    private final boolean resumed;
    private int spawnAttempts;
    private boolean arrived;
    private int noises;
    private int lastNoise = -LISTEN_TICKS;

    public WardenFeast(ServerLevel level, BlockPos candles, UUID host, CandelabraBlockEntity candelabra, boolean resumed) {
        super(level, candles, host, candelabra);
        this.resumed = resumed;
    }

    public static boolean isHeldAt(Level level, BlockPos candles) {
        return level.getBiome(candles).is(Biomes.DEEP_DARK);
    }

    static long countDishes(Level level, BlockPos candles) {
        return tablesNear(level, candles).stream().filter(WardenFeast::isServed).map(table -> table.getDish().getItem()).distinct().count();
    }

    static boolean hasHostedTonight(Player host) {
        return host.getExistingData(ModAttachments.LAST_WARDEN_FEAST).orElse(-1L) == today(host.level());
    }

    private static long today(Level level) {
        return level.getDayTime() / 24000L;
    }

    static boolean isServed(SupperTableBlockEntity table) {
        return table.getDish().is(ModTags.WARDEN_FEAST);
    }

    @Nullable
    SupperTableBlockEntity nearestDish(Warden warden, Set<BlockPos> except) {
        SupperTableBlockEntity nearest = null;
        for (SupperTableBlockEntity table : tables()) {
            if (isServed(table) && !except.contains(table.getBlockPos()) && (nearest == null
                    || table.getBlockPos().distToCenterSqr(warden.position()) < nearest.getBlockPos().distToCenterSqr(warden.position()))) {
                nearest = table;
            }
        }
        return nearest;
    }

    @Override
    protected void serve() {
        if (!guests.isEmpty()) {
            arrived = true;
        } else if (arrived) {
            end(EndReason.FINISHED, null);
        } else if (!resumed) {
            summon();
        } else if (age > RESUME_TICKS) {
            end(EndReason.NOBODY_CAME, null);
        }
    }

    private void summon() {
        SpawnUtil.trySpawnMob(EntityType.WARDEN, MobSpawnType.TRIGGERED, level(), candles(), 20, 5, 6, BESIDE_THE_TABLE).ifPresentOrElse(warden -> {
            GuestState.invited(candles(), candles()).applyTo(warden);
            guests.put(warden.getUUID(), candles());
            arrived = true;
            warden.playSound(SoundEvents.WARDEN_NEARBY_CLOSEST, 5.0F, 1.0F);
            tell(Component.translatable("hostsdelight.warden.coming"));
            if (level().getPlayerByUUID(host()) instanceof Player player) {
                player.setData(ModAttachments.LAST_WARDEN_FEAST, today(level()));
            }
        }, () -> {
            if (++spawnAttempts >= SPAWN_ATTEMPTS) {
                end(EndReason.NOBODY_CAME, null);
            }
        });
    }

    /** True for a moment after a noise, while the Warden puts down its food and listens. */
    boolean isListening() {
        return age - lastNoise < LISTEN_TICKS;
    }

    void hear(Vec3 pos, Player culprit) {
        if (isListening() || !pos.closerThan(Vec3.atCenterOf(candles()), HEARING)) {
            return;
        }
        Warden warden = guests.keySet().stream().map(level()::getEntity).filter(Warden.class::isInstance).map(Warden.class::cast).findFirst().orElse(null);
        if (warden == null || !GuestState.of(warden).isDining() || WardenFeastGoal.isUnderground(warden)) {
            return;
        }
        lastNoise = age;
        if (++noises >= PATIENCE) {
            end(EndReason.NOISE, culprit, culprit.getDisplayName());
            return;
        }
        warden.getLookControl().setLookAt(pos);
        warden.playSound(noises == 1 ? SoundEvents.WARDEN_LISTENING : SoundEvents.WARDEN_LISTENING_ANGRY, 5.0F, 1.0F);
        level().broadcastEntityEvent(warden, EntityEvent.TENDRILS_SHIVER);
        tell(Component.translatable("hostsdelight.warden.noise." + noises));
    }

    public int noises() {
        return noises;
    }

    @Override
    protected void sendHome(Mob guest) {
        WardenFeastGoal.digDown((Warden) guest);
    }

    @Override
    protected void turnOn(Mob guest, @Nullable LivingEntity target) {
        WardenFeastGoal.rage((Warden) guest, target);
    }
}
