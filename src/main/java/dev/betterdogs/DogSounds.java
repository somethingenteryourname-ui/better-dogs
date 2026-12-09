package dev.betterdogs;

import dev.betterdogs.mixin.WolfEntityInvoker;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.passive.WolfSoundVariant;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundEvent;
import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

/** Wolf sounds respect each wolf's own sound variant (1.21.5+). */
public final class DogSounds {
    private DogSounds() {}

    private static WolfSoundVariant variant(WolfEntity wolf) {
        return ((WolfEntityInvoker) wolf).bd$getSoundVariant().value();
    }

    private static void play(WolfEntity wolf, RegistryEntry<SoundEvent> sound, float volume, float pitch) {
        wolf.playSound(sound.value(), volume, pitch * (wolf.isBaby() ? 1.4F : 1.0F) + (wolf.getRandom().nextFloat() - 0.5F) * 0.1F);
    }

    public static void bark(WolfEntity wolf) {
        play(wolf, variant(wolf).ambientSound(), 1.2F, 1.0F);
    }

    public static void growl(WolfEntity wolf) {
        play(wolf, variant(wolf).growlSound(), 1.2F, 1.0F);
    }

    public static void whine(WolfEntity wolf) {
        play(wolf, variant(wolf).whineSound(), 1.0F, 1.0F);
    }

    public static void pant(WolfEntity wolf) {
        play(wolf, variant(wolf).pantSound(), 0.8F, 1.0F);
    }

    @Nullable
    public static BlockPos respawnPos(ServerPlayerEntity player, ServerWorld world) {
        ServerPlayerEntity.Respawn respawn = player.getRespawn();
        if (respawn == null) return null;
        if (!respawn.respawnData().getDimension().equals(world.getRegistryKey())) return null;
        return respawn.respawnData().getPos();
    }
}
