package dev.betterdogs.mixin;

import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.passive.WolfSoundVariant;
import net.minecraft.registry.entry.RegistryEntry;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(WolfEntity.class)
public interface WolfEntityInvoker {
    @Invoker("getSoundVariant")
    RegistryEntry<WolfSoundVariant> bd$getSoundVariant();

    @Invoker("getVariant")
    RegistryEntry<net.minecraft.entity.passive.WolfVariant> bd$getVariant();
}
