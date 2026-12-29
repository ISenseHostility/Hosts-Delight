package hostsdelight.mixin;

import hostsdelight.guest.GuestState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FarmlandBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FarmlandBlock.class)
public class FarmBlockMixin {
    /** Guests mind the seedlings. Farmland that dries out does so without an entity. */
    @Inject(method = "turnToDirt", at = @At("HEAD"), cancellable = true)
    private static void hostsdelight$mindTheSeedlings(@Nullable Entity trampler, BlockState state, Level level, BlockPos pos, CallbackInfo callback) {
        if (trampler != null && GuestState.of(trampler).isActive()) {
            callback.cancel();
        }
    }
}
