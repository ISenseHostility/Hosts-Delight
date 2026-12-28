package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.item.ContainedBurpItem;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import vectorwing.farmersdelight.common.item.ConsumableItem;
import vectorwing.farmersdelight.common.item.DrinkableItem;
import vectorwing.farmersdelight.common.registry.ModEffects;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(HostsDelight.MOD_ID);

    public static final DeferredItem<BlockItem> SUPPER_TABLE = ITEMS.registerSimpleBlockItem(ModBlocks.SUPPER_TABLE);
    public static final DeferredItem<BlockItem> DINING_CHAIR = ITEMS.registerSimpleBlockItem(ModBlocks.DINING_CHAIR);
    public static final DeferredItem<BlockItem> CANDELABRA = ITEMS.registerSimpleBlockItem(ModBlocks.CANDELABRA);
    public static final DeferredItem<BlockItem> DINNER_BELL = ITEMS.registerSimpleBlockItem(ModBlocks.DINNER_BELL);

    public static final DeferredItem<Item> LEFTOVER_HASH = ITEMS.register("leftover_hash",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(10).saturationModifier(0.7F)
                    .effect(() -> new MobEffectInstance(ModEffects.NOURISHMENT, 3600), 1.0F)), true));

    public static final DeferredItem<Item> MOONMILK_CHOWDER = ITEMS.register("moonmilk_chowder",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(9).saturationModifier(0.7F)
                    .effect(() -> new MobEffectInstance(MobEffects.NIGHT_VISION, 2400), 1.0F)), true));

    public static final DeferredItem<Item> BLAZING_CHILI = ITEMS.register("blazing_chili",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(12).saturationModifier(0.8F)
                    .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 1200), 1.0F)), true));

    public static final DeferredItem<Item> GUNPOWDER_FIZZ = ITEMS.register("gunpowder_fizz",
            () -> new DrinkableItem(new Item.Properties().craftRemainder(Items.GLASS_BOTTLE).stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).alwaysEdible()
                            .effect(() -> new MobEffectInstance(MobEffects.DIG_SPEED, 900), 1.0F).build()), true));

    public static final DeferredItem<ContainedBurpItem> CONTAINED_BURP = ITEMS.registerItem("contained_burp", ContainedBurpItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    private static Item.Properties bowlFood(FoodProperties.Builder food) {
        return new Item.Properties().craftRemainder(Items.BOWL).stacksTo(16).food(food.build());
    }

    private ModItems() {
    }
}
