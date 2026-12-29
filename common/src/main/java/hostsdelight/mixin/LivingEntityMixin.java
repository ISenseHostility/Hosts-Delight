package hostsdelight.mixin;

import hostsdelight.guest.GuestEvents;
import hostsdelight.item.DishNotes;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public class LivingEntityMixin {
    /** At the end, so that hits which are blocked or otherwise come to nothing still count, but not those the game refuses. */
    @Inject(method = "actuallyHurt", at = @At("TAIL"))
    private void hostsdelight$breakTruce(DamageSource source, float amount, CallbackInfo callback) {
        hostsdelight$takeOffence(source);
    }

    /** Snowballs and the like do no damage at all, for which Forge never gets to the end. */
    @Inject(method = "actuallyHurt", at = @At("HEAD"))
    private void hostsdelight$breakTruceForNothing(DamageSource source, float amount, CallbackInfo callback) {
        if (amount <= 0.0F) {
            hostsdelight$takeOffence(source);
        }
    }

    @Unique
    private void hostsdelight$takeOffence(DamageSource source) {
        if ((Object) this instanceof Mob guest && !guest.level().isClientSide && source.getEntity() instanceof Player player) {
            GuestEvents.breakTruce(guest, player);
        }
    }

    /** Only once it is certain, as other mods can call off a death. */
    @Inject(method = "die", at = @At(value = "FIELD", target = "Lnet/minecraft/world/entity/LivingEntity;dead:Z", opcode = Opcodes.PUTFIELD))
    private void hostsdelight$buryGuest(DamageSource cause, CallbackInfo callback) {
        if ((Object) this instanceof Mob guest && !guest.level().isClientSide) {
            GuestEvents.buryGuest(guest, cause);
        }
    }

    /** What a witch stirred into a dish comes on top of what its kind always does. */
    @Inject(method = "addEatEffect", at = @At("TAIL"))
    private void hostsdelight$tasteSeasoning(ItemStack dish, Level level, LivingEntity eater, CallbackInfo callback) {
        MobEffectInstance seasoning = level.isClientSide ? null : DishNotes.seasoning(dish);
        if (seasoning != null) {
            eater.addEffect(seasoning);
        }
    }
}
