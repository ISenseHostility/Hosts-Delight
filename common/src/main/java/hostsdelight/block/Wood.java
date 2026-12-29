package hostsdelight.block;

import hostsdelight.compat.Sounds;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.WoodType;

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
    BAMBOO(WoodType.BAMBOO, Blocks.BAMBOO_PLANKS),
    CRIMSON(WoodType.CRIMSON, Blocks.CRIMSON_PLANKS),
    WARPED(WoodType.WARPED, Blocks.WARPED_PLANKS);

    private final WoodType type;
    private final Block planks;

    Wood(WoodType type, Block planks) {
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
        for (Wood wood : values()) {
            all.put(wood, maker.apply(wood));
        }
        return all;
    }
}
