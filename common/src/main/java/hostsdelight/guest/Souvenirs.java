package hostsdelight.guest;

import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.datafixers.util.Either;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import hostsdelight.HostsDelight;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.Util;
import net.minecraft.advancements.Advancement;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * What endermen bring back from their travels. Each biome's souvenirs come from the data map
 * {@code data/hostsdelight/data_maps/worldgen/biome/enderman_souvenirs.json}.
 */
public record Souvenirs(List<Holder<Item>> items, int count) {
    public static final Codec<Souvenirs> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.nonEmptyList(BuiltInRegistries.ITEM.holderByNameCodec().listOf()).fieldOf("items").forGetter(Souvenirs::items),
            ExtraCodecs.intRange(1, 64).optionalFieldOf("count", 8).forGetter(Souvenirs::count)
    ).apply(instance, Souvenirs::new));

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final ResourceLocation FILE = HostsDelight.id("data_maps/worldgen/biome/enderman_souvenirs.json");

    /** The game already keeps track of every overworld biome a player has seen, for this advancement. */
    private static final ResourceLocation ADVENTURING_TIME = new ResourceLocation("adventure/adventuring_time");

    /** Data maps are newer than this version of the game, so this has to read them itself. Later data packs add to the earlier ones, and win over them. */
    public static Map<ResourceKey<Biome>, Souvenirs> readAll(MinecraftServer server) {
        Registry<Biome> biomes = server.registryAccess().registryOrThrow(Registries.BIOME);
        Map<ResourceKey<Biome>, Souvenirs> all = new HashMap<>();
        for (Resource resource : server.getResourceManager().getResourceStack(FILE)) {
            try (Reader reader = resource.openAsReader()) {
                DataMap map = Util.getOrThrow(DataMap.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)), JsonParseException::new);
                if (map.replace) {
                    all.clear();
                }
                map.values.forEach((key, souvenirs) -> find(biomes, key).forEach(biome -> all.put(biome, souvenirs)));
                map.remove.forEach(key -> find(biomes, key).forEach(all::remove));
            } catch (Exception exception) {
                LOGGER.error("Could not read {} from {}", FILE, resource.sourcePackId(), exception);
            }
        }
        return all;
    }

    private static Stream<ResourceKey<Biome>> find(Registry<Biome> biomes, ExtraCodecs.TagOrElementLocation key) {
        return key.tag() ? biomes.getTag(TagKey.create(Registries.BIOME, key.id())).stream().flatMap(HolderSet::stream).flatMap(biome -> biome.unwrapKey().stream())
                : biomes.getHolder(ResourceKey.create(Registries.BIOME, key.id())).stream().map(Holder.Reference::key);
    }

    /** One file, in the format that NeoForge uses. */
    private record DataMap(boolean replace, Map<ExtraCodecs.TagOrElementLocation, Souvenirs> values, List<ExtraCodecs.TagOrElementLocation> remove) {
        private static final Codec<Souvenirs> VALUE = Codec.either(Souvenirs.CODEC.fieldOf("value").codec(), Souvenirs.CODEC)
                .xmap(value -> value.map(Function.identity(), Function.identity()), Either::right);

        static final Codec<DataMap> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("replace", false).forGetter(DataMap::replace),
                Codec.unboundedMap(ExtraCodecs.TAG_OR_ELEMENT_ID, VALUE).fieldOf("values").forGetter(DataMap::values),
                ExtraCodecs.TAG_OR_ELEMENT_ID.listOf().optionalFieldOf("remove", List.of()).forGetter(DataMap::remove)
        ).apply(instance, DataMap::new));
    }

    static List<ItemStack> fetch(Dinner dinner) {
        ServerPlayer host = dinner.level().getServer().getPlayerList().getPlayer(dinner.host());
        Map<ResourceKey<Biome>, Souvenirs> all = readAll(dinner.level().getServer());
        Set<ResourceKey<Biome>> unseen = unseenBy(host, all.keySet());
        List<ResourceKey<Biome>> choices = new ArrayList<>(unseen.isEmpty() ? all.keySet() : unseen);
        if (choices.isEmpty()) {
            return List.of();
        }
        RandomSource random = dinner.level().random;
        ResourceKey<Biome> biome = choices.get(random.nextInt(choices.size()));
        Component name = Component.translatable(Util.makeDescriptionId("biome", biome.location()));
        dinner.tell(Component.translatable(unseen.isEmpty() ? "hostsdelight.gift.enderman" : "hostsdelight.gift.enderman.unseen", name));

        Souvenirs souvenirs = all.get(biome);
        return List.of(new ItemStack(souvenirs.items().get(random.nextInt(souvenirs.items().size())), souvenirs.count()));
    }

    /** Which of these biomes the player has never set foot in. Empty if they have seen them all, or are not around to ask. */
    public static Set<ResourceKey<Biome>> unseenBy(@Nullable ServerPlayer player, Set<ResourceKey<Biome>> biomes) {
        Set<ResourceKey<Biome>> unseen = new HashSet<>();
        Advancement advancement = player == null ? null : player.server.getAdvancements().getAdvancement(ADVENTURING_TIME);
        if (advancement != null) {
            Set<String> remaining = new HashSet<>();
            player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria().forEach(remaining::add);
            biomes.stream().filter(biome -> remaining.contains(biome.location().toString())).forEach(unseen::add);
        }
        return unseen;
    }
}
