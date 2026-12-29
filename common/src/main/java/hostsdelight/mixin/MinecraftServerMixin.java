package hostsdelight.mixin;

import hostsdelight.guest.Dinners;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {
    /** Without this, dinners from one single-player world would still be going on in the next. */
    @Inject(method = "stopServer", at = @At("TAIL"))
    private void hostsdelight$forgetDinners(CallbackInfo callback) {
        Dinners.clear();
    }
}
