package hostsdelight.gametest;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityProcessor;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.monster.Witch;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.monster.spider.Spider;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.storage.TagValueInput;

/** What the tests need from the game, in a way that works for every version of it. */
final class Game {
    // Looked up by name, as the constants moved to another class in 26.2
    static final EntityType<Cat> CAT = type("cat");
    static final EntityType<Creeper> CREEPER = type("creeper");
    static final EntityType<Mob> ENDERMAN = type("enderman");
    static final EntityType<Husk> HUSK = type("husk");
    static final EntityType<ItemEntity> ITEM = type("item");
    static final EntityType<LightningBolt> LIGHTNING_BOLT = type("lightning_bolt");
    static final EntityType<Phantom> PHANTOM = type("phantom");
    static final EntityType<Piglin> PIGLIN = type("piglin");
    static final EntityType<Skeleton> SKELETON = type("skeleton");
    static final EntityType<Spider> SPIDER = type("spider");
    static final EntityType<Warden> WARDEN = type("warden");
    static final EntityType<Witch> WITCH = type("witch");
    static final EntityType<Zombie> ZOMBIE = type("zombie");

    @SuppressWarnings("unchecked")
    private static <T extends Entity> EntityType<T> type(String name) {
        return (EntityType<T>) BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(name));
    }

    /** For mobs that not every version has. See {@link #hasMob}. */
    static EntityType<Mob> mob(String name) {
        return type(name);
    }

    static boolean hasMob(String name) {
        return BuiltInRegistries.ENTITY_TYPE.containsKey(Identifier.withDefaultNamespace(name));
    }

    /** Coloured things are no longer constants of their own from 26.2 on. */
    static BlockItem item(String name) {
        return (BlockItem) BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace(name));
    }

    static void setTime(ServerLevel level, long time) {
        level.getServer().clockManager().setTotalTicks(level.registryAccess().lookupOrThrow(Registries.WORLD_CLOCK).getOrThrow(WorldClocks.OVERWORLD), time);
    }

    static Entity loadEntity(ServerLevel level, CompoundTag saved) {
        return EntityType.loadEntityRecursive(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved), level, EntitySpawnReason.LOAD, EntityProcessor.NOP);
    }

    private Game() {
    }
}
