package dev.betterdogs.mixin;

import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dogs that are staying, guarding, sniffing or roaming (by day) don't follow or teleport to you. */
@Mixin(TameableEntity.class)
public abstract class TameableEntityMixin {
    @Inject(method = "cannotFollowOwner", at = @At("HEAD"), cancellable = true)
    private void bd$cannotFollow(CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof WolfEntity wolf)) return;
        DogData d = DogBrain.data(wolf);
        switch (d.mode) {
            case STAY, GUARD, SNIFF -> cir.setReturnValue(true);
            case ROAM -> {
                if (!Compat.isNight(Compat.world(wolf))) cir.setReturnValue(true);
            }
            default -> {
                if (d.latchVictim != null || d.vomitTicks > 0) cir.setReturnValue(true);
            }
        }
    }
}
