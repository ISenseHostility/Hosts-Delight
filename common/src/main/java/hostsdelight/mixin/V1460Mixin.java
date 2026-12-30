package hostsdelight.mixin;

import com.mojang.datafixers.DSL;
import com.mojang.datafixers.schemas.Schema;
import com.mojang.datafixers.types.templates.TypeTemplate;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.util.datafix.schemas.V1460;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The game updates worlds from older versions, but only what it knows about. All later versions build on what this one lists.
 */
@Mixin(V1460.class)
public class V1460Mixin {
    /** Tells it that there is an item on a supper table. Without this, gifts would shrink to a single item and lose what makes them special. */
    @Inject(method = "registerBlockEntities", at = @At("RETURN"))
    private void hostsdelight$listSupperTable(Schema schema, CallbackInfoReturnable<Map<String, Supplier<TypeTemplate>>> callback) {
        schema.register(callback.getReturnValue(), "hostsdelight:supper_table", name -> DSL.optionalFields("Dish", References.ITEM_STACK.in(schema)));
    }
}
