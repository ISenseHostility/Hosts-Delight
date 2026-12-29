package hostsdelight.guest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import hostsdelight.HostsDelight;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.biome.Biome;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * What endermen bring back from their travels. Each biome's souvenirs come from the data map
 * {@code data/hostsdelight/data_maps/worldgen/biome/enderman_souvenirs.json}.
 */
public record Souvenirs(List<Holder<Item>> items, int count) {
    public static final Codec<Souvenirs> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ExtraCodecs.nonEmptyList(ItemStack.ITEM_NON_AIR_CODEC.listOf()).fieldOf("items").forGetter(Souvenirs::items),
            ExtraCodecs.intRange(1, 64).optionalFieldOf("count", 8).forGetter(Souvenirs::count)
    ).apply(instance, Souvenirs::new));

    public static final DataMapType<Biome, Souvenirs> DATA_MAP = DataMapType.builder(HostsDelight.id("enderman_souvenirs"), Registries.BIOME, CODEC).build();

    /** The game already keeps track of every overworld biome a player has seen, for this advancement. */
    private static final ResourceLocation ADVENTURING_TIME = ResourceLocation.withDefaultNamespace("adventure/adventuring_time");

    public static void registerDataMap(RegisterDataMapTypesEvent event) {
        event.register(DATA_MAP);
    }

    static List<ItemStack> fetch(Dinner dinner) {
        ServerPlayer host = dinner.level().getServer().getPlayerList().getPlayer(dinner.host());
        Map<ResourceKey<Biome>, Souvenirs> all = dinner.level().registryAccess().registryOrThrow(Registries.BIOME).getDataMap(DATA_MAP);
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
        AdvancementHolder advancement = player == null ? null : player.server.getAdvancements().get(ADVENTURING_TIME);
        if (advancement != null) {
            Set<String> remaining = new HashSet<>();
            player.getAdvancements().getOrStartProgress(advancement).getRemainingCriteria().forEach(remaining::add);
            biomes.stream().filter(biome -> remaining.contains(biome.location().toString())).forEach(unseen::add);
        }
        return unseen;
    }
}
