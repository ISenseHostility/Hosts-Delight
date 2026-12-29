package hostsdelight.mixin;

import hostsdelight.registry.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public class ServerPlayerMixin {
    @Inject(method = "restoreFrom", at = @At("TAIL"))
    private void hostsdelight$keepAttachments(ServerPlayer before, boolean keepEverything, CallbackInfo callback) {
        ModAttachments.ALL.forEach(attachment -> attachment.copy(before, (ServerPlayer) (Object) this, !keepEverything));
    }
}
