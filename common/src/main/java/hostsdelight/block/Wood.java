package hostsdelight.block;

import hostsdelight.compat.Sounds;
import hostsdelight.compat.Vanilla;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;
import org.jspecify.annotations.Nullable;

/** The woods that tables and chairs come in. */
public enum Wood {
    OAK(WoodType.OAK, Blocks.OAK_PLANKS),
    SPRUCE(WoodType.SPRUCE, Blocks.SPRUCE_PLANKS),
    BIRCH(WoodType.BIRCH, Blocks.BIRCH_PLANKS),
    JUNGLE(WoodType.JUNGLE, Blocks.JUNGLE_PLANKS),
    ACACIA(WoodType.ACACIA, Blocks.ACACIA_PLANKS),
    DARK_OAK(WoodType.DARK_OAK, Blocks.DARK_OAK_PLANKS),
    MANGROVE(WoodType.MANGROVE, Blocks.MANGROVE_PLANKS),
    CHERRY(WoodType.CHERRY, Blocks.CHERRY_PLANKS),
    PALE_OAK(WoodType.PALE_OAK, Blocks.PALE_OAK_PLANKS),
    POPLAR(Vanilla.POPLAR, Vanilla.POPLAR_PLANKS),
    BAMBOO(WoodType.BAMBOO, Blocks.BAMBOO_PLANKS),
    CRIMSON(WoodType.CRIMSON, Blocks.CRIMSON_PLANKS),
    WARPED(WoodType.WARPED, Blocks.WARPED_PLANKS);

    /** The woods that this version of Minecraft has. */
    public static final List<Wood> ALL = Arrays.stream(values()).filter(wood -> wood.planks != null).toList();

    @Nullable
    private final WoodType type;
    @Nullable
    private final Block planks;

    Wood(@Nullable WoodType type, @Nullable Block planks) {
        this.type = type;
        this.planks = planks;
    }

    /** Oak goes without its name: before 0.4.0 it was the only wood, and worlds still know it that way. */
    public String prefix(String furniture) {
        return this == OAK ? furniture : name().toLowerCase(Locale.ROOT) + "_" + furniture;
    }

    public BlockBehaviour.Properties furniture(float strength) {
        BlockBehaviour.Properties properties = Sounds.wood(BlockBehaviour.Properties.of(), type).mapColor(planks.defaultMapColor()).strength(strength, 3.0F).noOcclusion();
        return this == CRIMSON || this == WARPED ? properties : properties.ignitedByLava();
    }

    public static <T> Map<Wood, T> each(Function<Wood, T> maker) {
        Map<Wood, T> all = new EnumMap<>(Wood.class);
        for (Wood wood : ALL) {
            all.put(wood, maker.apply(wood));
        }
        return all;
    }
}
