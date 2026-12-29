package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.block.Wood;
import hostsdelight.item.ContainedBurpItem;
import hostsdelight.item.DuskbellSeedsItem;
import hostsdelight.item.GuestbookItem;
import hostsdelight.item.SilkWrapItem;
import java.util.Map;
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

    public static final Map<Wood, DeferredItem<BlockItem>> SUPPER_TABLES = Wood.each(wood -> ITEMS.registerSimpleBlockItem(ModBlocks.SUPPER_TABLES.get(wood)));
    public static final Map<Wood, DeferredItem<BlockItem>> DINING_CHAIRS = Wood.each(wood -> ITEMS.registerSimpleBlockItem(ModBlocks.DINING_CHAIRS.get(wood)));
    public static final DeferredItem<BlockItem> CANDELABRA = ITEMS.registerSimpleBlockItem(ModBlocks.CANDELABRA);
    public static final DeferredItem<BlockItem> DINNER_BELL = ITEMS.registerSimpleBlockItem(ModBlocks.DINNER_BELL);

    public static final DeferredItem<GuestbookItem> GUESTBOOK = ITEMS.registerItem("guestbook", GuestbookItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<BlockItem> WILD_DUSKBELLS = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_DUSKBELLS);

    public static final DeferredItem<Item> DUSKBELL_SEEDS = ITEMS.registerItem("duskbell_seeds", DuskbellSeedsItem::new);

    public static final DeferredItem<Item> DUSKBELL = ITEMS.registerSimpleItem("duskbell",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).build()));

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

    public static final DeferredItem<Item> STICKY_BUN = ITEMS.register("sticky_bun",
            () -> new ConsumableItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(6).saturationModifier(0.5F)
                    .effect(() -> new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 900), 1.0F).build()), true));

    public static final DeferredItem<Item> CHORUS_COMPOTE = ITEMS.register("chorus_compote",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(7).saturationModifier(0.6F)
                    .effect(() -> new MobEffectInstance(MobEffects.JUMP, 1200), 1.0F)), true));

    public static final DeferredItem<Item> SWAMP_GUMBO = ITEMS.register("swamp_gumbo",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(9).saturationModifier(0.7F)
                    .effect(() -> new MobEffectInstance(MobEffects.WATER_BREATHING, 1800), 1.0F)), true));

    public static final DeferredItem<Item> LULLABY_TEA = ITEMS.register("lullaby_tea",
            () -> new DrinkableItem(new Item.Properties().craftRemainder(Items.GLASS_BOTTLE).stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).alwaysEdible()
                            .effect(() -> new MobEffectInstance(MobEffects.SLOW_FALLING, 1200), 1.0F).build()), true));

    public static final DeferredItem<Item> DUSKBELL_RISOTTO = ITEMS.register("duskbell_risotto",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(11).saturationModifier(0.7F)
                    .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 200), 1.0F)), true));

    public static final DeferredItem<Item> CANDIED_DUSKBELLS = ITEMS.register("candied_duskbells",
            () -> new ConsumableItem(new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.4F).alwaysEdible()
                    .effect(() -> new MobEffectInstance(MobEffects.ABSORPTION, 1200), 1.0F).build()), true));

    public static final DeferredItem<Item> MULLED_DUSKBELL = ITEMS.register("mulled_duskbell",
            () -> new DrinkableItem(new Item.Properties().craftRemainder(Items.GLASS_BOTTLE).stacksTo(16)
                    .food(new FoodProperties.Builder().nutrition(3).saturationModifier(0.3F).alwaysEdible()
                            .effect(() -> new MobEffectInstance(MobEffects.INVISIBILITY, 600), 1.0F).build()), true));

    /** The one dish that every kind of guest comes for. */
    public static final DeferredItem<Item> MIDNIGHT_PLATTER = ITEMS.register("midnight_platter",
            () -> new ConsumableItem(bowlFood(new FoodProperties.Builder().nutrition(14).saturationModifier(0.8F)
                    .effect(() -> new MobEffectInstance(ModEffects.NOURISHMENT, 6000), 1.0F)), true));

    public static final DeferredItem<ContainedBurpItem> CONTAINED_BURP = ITEMS.registerItem("contained_burp", ContainedBurpItem::new,
            new Item.Properties().stacksTo(16).rarity(Rarity.UNCOMMON));

    public static final DeferredItem<SilkWrapItem> SILK_WRAP = ITEMS.registerItem("silk_wrap", SilkWrapItem::new);

    private static Item.Properties bowlFood(FoodProperties.Builder food) {
        return new Item.Properties().craftRemainder(Items.BOWL).stacksTo(16).food(food.build());
    }

    private ModItems() {
    }
}
