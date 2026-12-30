package hostsdelight.mixin;

import com.mojang.serialization.Dynamic;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** An item from before Minecraft 1.20.5, on its way to getting components. */
@Mixin(targets = "net.minecraft.util.datafix.fixes.ItemStackComponentizationFix$ItemStackData")
public abstract class ItemStackDataMixin {
    @Shadow
    private Dynamic<?> tag;

    @Shadow
    public abstract void setComponent(String component, Dynamic<?> value);

    /** On Minecraft 1.20.1, meals that are wrapped in silk only have a note that says so. */
    @Inject(method = "write", at = @At("HEAD"))
    private void hostsdelight$keepMealsWrapped(CallbackInfoReturnable<Dynamic<?>> callback) {
        if (tag.get("hostsdelight:silk_wrapped").asBoolean(false)) {
            setComponent("minecraft:max_stack_size", tag.createInt(64));
            tag = tag.remove("hostsdelight:silk_wrapped");
        }
    }
}
