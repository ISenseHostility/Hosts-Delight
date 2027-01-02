package hostsdelight.registry;

import hostsdelight.HostsDelight;
import hostsdelight.Platform;
import hostsdelight.block.Wood;
import hostsdelight.compat.Compost;
import hostsdelight.item.ContainedBurpItem;
import hostsdelight.item.DishItem;
import hostsdelight.item.DuskbellSeedsItem;
import hostsdelight.item.GuestbookItem;
import hostsdelight.item.SilkWrapItem;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.Block;
import vectorwing.farmersdelight.common.registry.ModEffects;

public final class ModItems {
    /** Every item, in the order of the creative tab. */
    public static final List<Supplier<? extends Item>> ALL = new ArrayList<>();

    public static final Map<Wood, Supplier<BlockItem>> SUPPER_TABLES = Wood.each(wood -> register(wood.prefix("supper_table"), ModBlocks.SUPPER_TABLES.get(wood)));
    public static final Map<Wood, Supplier<BlockItem>> DINING_CHAIRS = Wood.each(wood -> register(wood.prefix("dining_chair"), ModBlocks.DINING_CHAIRS.get(wood)));
    public static final Supplier<BlockItem> CANDELABRA = register("candelabra", ModBlocks.CANDELABRA);
    public static final Supplier<BlockItem> DINNER_BELL = register("dinner_bell", ModBlocks.DINNER_BELL);

    public static final Supplier<GuestbookItem> GUESTBOOK = register("guestbook", properties -> new GuestbookItem(properties.stacksTo(1)));

    public static final Supplier<BlockItem> WILD_DUSKBELLS = register("wild_duskbells", properties ->
            new BlockItem(ModBlocks.WILD_DUSKBELLS.get(), Compost.medium(properties).useBlockDescriptionPrefix()));

    public static final Supplier<Item> DUSKBELL_SEEDS = register("duskbell_seeds", properties -> new DuskbellSeedsItem(Compost.low(properties)));

    public static final Supplier<Item> DUSKBELL = register("duskbell", properties -> new Item(Compost.medium(properties).food(food(2, 0.3F).build())));

    public static final Supplier<Item> LEFTOVER_HASH = register("leftover_hash", properties ->
            bowlFood(properties, food(10, 0.7F), ModEffects.NOURISHMENT, 3600));

    public static final Supplier<Item> MOONMILK_CHOWDER = register("moonmilk_chowder", properties ->
            bowlFood(properties, food(9, 0.7F), MobEffects.NIGHT_VISION, 2400));

    public static final Supplier<Item> BLAZING_CHILI = register("blazing_chili", properties ->
            bowlFood(properties, food(12, 0.8F), MobEffects.FIRE_RESISTANCE, 1200));

    public static final Supplier<Item> GUNPOWDER_FIZZ = register("gunpowder_fizz", properties ->
            drink(properties, MobEffects.HASTE, 900));

    public static final Supplier<Item> STICKY_BUN = register("sticky_bun", properties ->
            sweet(properties, food(6, 0.5F), MobEffects.SPEED, 900));

    public static final Supplier<Item> CHORUS_COMPOTE = register("chorus_compote", properties ->
            bowlFood(properties, food(7, 0.6F), MobEffects.JUMP_BOOST, 1200));

    public static final Supplier<Item> SWAMP_GUMBO = register("swamp_gumbo", properties ->
            bowlFood(properties, food(9, 0.7F), MobEffects.WATER_BREATHING, 1800));

    public static final Supplier<Item> LULLABY_TEA = register("lullaby_tea", properties ->
            drink(properties, MobEffects.SLOW_FALLING, 1200));

    public static final Supplier<Item> DUSKBELL_RISOTTO = register("duskbell_risotto", properties ->
            bowlFood(properties, food(11, 0.7F), MobEffects.REGENERATION, 200));

    public static final Supplier<Item> CANDIED_DUSKBELLS = register("candied_duskbells", properties ->
            sweet(properties, food(4, 0.4F).alwaysEdible(), MobEffects.ABSORPTION, 1200));

    public static final Supplier<Item> MULLED_DUSKBELL = register("mulled_duskbell", properties ->
            drink(properties, MobEffects.INVISIBILITY, 600));

    /** The one dish that every kind of guest comes for. */
    public static final Supplier<Item> MIDNIGHT_PLATTER = register("midnight_platter", properties ->
            bowlFood(properties, food(14, 0.8F), ModEffects.NOURISHMENT, 6000));

    public static final Supplier<ContainedBurpItem> CONTAINED_BURP = register("contained_burp", properties ->
            new ContainedBurpItem(properties.stacksTo(16).rarity(Rarity.UNCOMMON)));

    public static final Supplier<SilkWrapItem> SILK_WRAP = register("silk_wrap", SilkWrapItem::new);

    // New items come last, so that a world from before them finds its own items under the same numbers. The creative tab has an order of its own.

    public static final Supplier<Item> NIGHTCAP = registerAfter(MULLED_DUSKBELL, "nightcap", properties ->
            drink(properties, MobEffects.RESISTANCE, 600));

    public static final Supplier<Item> EMBER_TODDY = registerAfter(NIGHTCAP, "ember_toddy", properties ->
            drink(properties, MobEffects.STRENGTH, 900));

    public static final Supplier<Item> PUMPKIN_STEAMER = registerAfter(EMBER_TODDY, "pumpkin_steamer", properties ->
            drink(properties, ModEffects.COMFORT, 3600));

    private static FoodProperties.Builder food(int nutrition, float saturation) {
        return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation);
    }

    private static DishItem dish(Item.Properties properties, FoodProperties.Builder food, Consumable.Builder consumable, Holder<MobEffect> effect, int ticks) {
        return new DishItem(properties.food(food.build(), consumable.onConsume(new ApplyStatusEffectsConsumeEffect(new MobEffectInstance(effect, ticks))).build()));
    }

    /** Whether someone eats it or crafts with it, the bowl or bottle is left over. */
    private static Item.Properties servedIn(Item container, Item.Properties properties) {
        return properties.craftRemainder(container).usingConvertsTo(container).stacksTo(16);
    }

    private static Item bowlFood(Item.Properties properties, FoodProperties.Builder food, Holder<MobEffect> effect, int ticks) {
        return dish(servedIn(Items.BOWL, properties), food, Consumables.defaultFood(), effect, ticks);
    }

    private static Item sweet(Item.Properties properties, FoodProperties.Builder food, Holder<MobEffect> effect, int ticks) {
        return dish(properties, food, Consumables.defaultFood(), effect, ticks);
    }

    private static Item drink(Item.Properties properties, Holder<MobEffect> effect, int ticks) {
        return dish(servedIn(Items.GLASS_BOTTLE, properties), food(3, 0.3F).alwaysEdible(), Consumables.defaultDrink(), effect, ticks);
    }

    private static Supplier<BlockItem> register(String name, Supplier<? extends Block> block) {
        return register(name, properties -> new BlockItem(block.get(), properties.useBlockDescriptionPrefix()));
    }

    private static <T extends Item> Supplier<T> register(String name, Function<Item.Properties, T> factory) {
        Supplier<T> item = Platform.INSTANCE.register(BuiltInRegistries.ITEM, name, () -> factory.apply(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, HostsDelight.id(name)))));
        ALL.add(item);
        return item;
    }

    /** An item that is next to another one in the creative tab. */
    private static Supplier<Item> registerAfter(Supplier<Item> neighbor, String name, Function<Item.Properties, Item> factory) {
        Supplier<Item> item = register(name, factory);
        ALL.remove(item);
        ALL.add(ALL.indexOf(neighbor) + 1, item);
        return item;
    }

    public static void register() {
    }

    private ModItems() {
    }
}
