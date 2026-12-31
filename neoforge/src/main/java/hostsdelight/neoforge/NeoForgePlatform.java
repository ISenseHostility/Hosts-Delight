package hostsdelight.neoforge;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.guest.Souvenirs;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.registries.datamaps.DataMapType;

public class NeoForgePlatform implements Platform {
    static final DataMapType<Biome, Souvenirs> SOUVENIRS = DataMapType.builder(HostsDelight.id("enderman_souvenirs"), Registries.BIOME, Souvenirs.CODEC).build();

    private static final Map<Registry<?>, DeferredRegister<?>> REGISTERS = new HashMap<>();

    /** Everything has to go through {@link #register} before this. */
    static void init(IEventBus modBus) {
        REGISTERS.values().forEach(register -> register.register(modBus));
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> Supplier<T> register(Registry<? super T> registry, String name, Supplier<T> factory) {
        DeferredRegister<T> register = (DeferredRegister<T>) REGISTERS.computeIfAbsent(registry, key -> DeferredRegister.create(key, HostsDelight.MOD_ID));
        return register.register(name, factory);
    }

    @Override
    public <T> Attachment<T> attachment(String name, Codec<T> codec, T fallback, boolean keptOnDeath) {
        Supplier<AttachmentType<T>> type = register(NeoForgeRegistries.ATTACHMENT_TYPES, name, () -> {
            AttachmentType.Builder<T> builder = AttachmentType.builder(() -> fallback).serialize(new Serializer<>(asMap(codec), fallback));
            return (keptOnDeath ? builder.copyOnDeath() : builder).build();
        });
        return new Attachment<>() {
            @Override
            public T get(Entity entity) {
                return entity.getExistingData(type).orElse(fallback);
            }

            @Override
            public void set(Entity entity, T value) {
                entity.setData(type, value);
            }
        };
    }

    @Override
    public boolean mayBreak(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
        return !CommonHooks.fireBlockBreak(level, player.gameMode.getGameModeForPlayer(), player, pos, state).isCanceled();
    }

    @Override
    public void tryToGrow(ServerLevel level, BlockPos pos, BlockState state, BlockState grown, float boost) {
        float speed = Crop.speed(state, level, pos) * boost;
        if (CommonHooks.canCropGrow(level, pos, state, level.getRandom().nextInt((int) (25.0F / speed) + 1) == 0)) {
            level.setBlock(pos, grown, Block.UPDATE_CLIENTS);
            CommonHooks.fireCropGrowPost(level, pos, state);
        }
    }

    @Override
    public ItemStack craftingRemainder(ItemStack stack) {
        ItemStackTemplate remainder = stack.getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }

    @Override
    public void finalizeSpawn(ServerLevel level, Mob mob, EntitySpawnReason reason, SpawnGroupData group) {
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(mob.blockPosition()), reason, group);
    }

    @Override
    public Map<ResourceKey<Biome>, Souvenirs> souvenirs(MinecraftServer server) {
        return server.registryAccess().lookupOrThrow(Registries.BIOME).getDataMap(SOUVENIRS);
    }

    private static <T> MapCodec<T> asMap(Codec<T> codec) {
        return codec instanceof MapCodec.MapCodecCodec<T> map ? map.codec() : codec.fieldOf("value");
    }

    /**
     * Before Minecraft 26, NeoForge wrote numbers down as they are. Now it only passes on what is in a compound, so from the night of
     * the last Warden in such a world nothing is left to read. That is no reason for an error: it just counts as a new night.
     */
    private record Serializer<T>(MapCodec<T> codec, T fallback) implements IAttachmentSerializer<T> {
        @Override
        public T read(IAttachmentHolder holder, ValueInput input) {
            return input.read(codec).orElse(fallback);
        }

        @Override
        public boolean write(T value, ValueOutput output) {
            if (value.equals(fallback)) {
                return false;
            }
            output.store(codec, value);
            return true;
        }
    }

    /** Only here to reach the growing speed of crops, which the game keeps to itself. */
    private abstract static class Crop extends CropBlock {
        private Crop(Properties properties) {
            super(properties);
        }

        static float speed(BlockState state, BlockGetter level, BlockPos pos) {
            return getGrowthSpeed(state, level, pos);
        }
    }
}
