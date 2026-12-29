package hostsdelight.guest;

import hostsdelight.HostsConfig;
import hostsdelight.Platform;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/** Has a guest from an earlier night walk in out of the dark again, as the same mob it was then. */
final class Homecoming {
    private static final int SPOTS = 24;
    private static final int PATHS = 3;
    private static final int FARTHEST = 32;
    private static final int VERTICAL_RANGE = 8;
    private static final int PHANTOM_HEIGHT = 20;
    private static final double KEEP_FROM_PLAYERS = 8.0;

    /** Returns the guest, ready to be added to the level, or null if there is nowhere it could come from. */
    @Nullable
    static Mob bring(ServerLevel level, KnownGuest guest, BlockPos candles, BlockPos chair) {
        if (!(guest.type().create(level, EntitySpawnReason.EVENT) instanceof Mob mob)) {
            return null;
        }
        int paths = 0;
        for (int i = 0; i < SPOTS && paths < PATHS; i++) {
            BlockPos spot = mob instanceof Phantom ? spotInTheSky(level, candles) : spotInTheDark(level, guest.type(), candles);
            if (spot == null) {
                continue;
            }
            mob.snapTo(Vec3.atBottomCenterOf(spot), level.getRandom().nextFloat() * 360.0F, 0.0F);
            mob.setOnGround(true); // Mobs only look for a way when they stand on something.
            paths++;
            if (AttendDinnerGoal.canReach(mob, chair)) {
                dress(level, mob, guest);
                return mob;
            }
        }
        return null;
    }

    /** Mobs only step out of the dark where they could also have spawned, so a well-lit home stays safe. */
    @Nullable
    private static BlockPos spotInTheDark(ServerLevel level, EntityType<?> type, BlockPos candles) {
        BlockPos column = around(level.getRandom(), candles, HostsConfig.TRUCE_RADIUS.get() + 4, Math.min(HostsConfig.INVITE_RANGE.get(), FARTHEST));
        if (!level.isPositionEntityTicking(column)) {
            return null;
        }
        List<BlockPos> spots = new ArrayList<>();
        for (int y = -VERTICAL_RANGE; y <= VERTICAL_RANGE; y++) {
            BlockPos pos = column.above(y);
            BlockPos ground = pos.below();
            if (level.getBlockState(ground).isValidSpawn(level, ground, type) && level.getFluidState(pos).isEmpty()
                    && level.getBrightness(LightLayer.BLOCK, pos) <= level.dimensionType().monsterSpawnBlockLightLimit()
                    && level.noCollision(type.getSpawnAABB(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5))
                    && !level.hasNearbyAlivePlayer(pos.getX(), pos.getY(), pos.getZ(), KEEP_FROM_PLAYERS)) {
                spots.add(pos);
            }
        }
        return spots.isEmpty() ? null : spots.get(level.getRandom().nextInt(spots.size()));
    }

    @Nullable
    private static BlockPos spotInTheSky(ServerLevel level, BlockPos candles) {
        BlockPos spot = around(level.getRandom(), candles.above(PHANTOM_HEIGHT), 4, 12);
        return level.isPositionEntityTicking(spot) && level.canSeeSky(spot) && level.isEmptyBlock(spot) ? spot : null;
    }

    private static BlockPos around(RandomSource random, BlockPos center, int near, int far) {
        float angle = random.nextFloat() * Mth.TWO_PI;
        float distance = Mth.lerp(random.nextFloat(), near, Math.max(near + 4, far));
        return center.offset(Mth.floor(Mth.cos(angle) * distance), 0, Mth.floor(Mth.sin(angle) * distance));
    }

    private static void dress(ServerLevel level, Mob mob, KnownGuest guest) {
        // Guests come alone: this keeps the game from putting them on a chicken.
        SpawnGroupData alone = mob instanceof Zombie ? new Zombie.ZombieGroupData(false, false) : mob instanceof Spider ? new Spider.SpiderEffectsGroupData() : null;
        Platform.INSTANCE.finalizeSpawn(level, mob, EntitySpawnReason.EVENT, alone);
        mob.getPassengers().forEach(Entity::discard);

        CompoundTag tag = save(mob);
        tag.merge(guest.looks());
        // Keeping its id also means there can never be two of it: the game refuses the second.
        tag.store(Entity.TAG_UUID, UUIDUtil.CODEC, guest.id());
        mob.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        mob.setCanPickUpLoot(false);
        guest.regular().ifPresent(identity -> identity.applyTo(mob));
    }

    static CompoundTag save(Mob mob) {
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, mob.registryAccess());
        mob.saveWithoutId(output);
        return output.buildResult();
    }

    private Homecoming() {
    }
}
