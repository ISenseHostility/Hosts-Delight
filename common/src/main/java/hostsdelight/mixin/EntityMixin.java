package hostsdelight.mixin;

import hostsdelight.registry.Attachment;
import hostsdelight.registry.ModAttachments;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class EntityMixin implements Attachment.Holder {
    @Unique
    private final Map<Attachment<?>, Object> hostsdelight$attachments = new HashMap<>();

    @Override
    public Map<Attachment<?>, Object> hostsdelight$attachments() {
        return hostsdelight$attachments;
    }

    @Inject(method = "saveWithoutId", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;addAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void hostsdelight$save(CompoundTag tag, CallbackInfoReturnable<CompoundTag> callback) {
        ModAttachments.ALL.forEach(attachment -> attachment.save((Entity) (Object) this, tag));
    }

    @Inject(method = "load", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;readAdditionalSaveData(Lnet/minecraft/nbt/CompoundTag;)V"))
    private void hostsdelight$load(CompoundTag tag, CallbackInfo callback) {
        ModAttachments.ALL.forEach(attachment -> attachment.load((Entity) (Object) this, tag));
    }
}
