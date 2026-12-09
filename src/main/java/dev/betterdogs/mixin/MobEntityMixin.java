package dev.betterdogs.mixin;

import dev.betterdogs.DogBrain;
import net.minecraft.entity.Entity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A wild wolf's bite on a player turns into the arm-latch attack. */
@Mixin(MobEntity.class)
public abstract class MobEntityMixin {
    @Inject(method = "tryAttack", at = @At("HEAD"), cancellable = true)
    private void bd$latchBite(ServerWorld world, Entity target, CallbackInfoReturnable<Boolean> cir) {
        if (!((Object) this instanceof WolfEntity wolf) || wolf.isTamed()) return;
        if (DogBrain.data(wolf).latchVictim != null) {
            cir.setReturnValue(false);
            return;
        }
        if (target instanceof ServerPlayerEntity player && DogBrain.tryStartLatch(wolf, player)) {
            cir.setReturnValue(true);
        }
    }
}
