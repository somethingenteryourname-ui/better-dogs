package dev.betterdogs;

import dev.betterdogs.entity.ThrownStickEntity;
import dev.betterdogs.net.DogCommandPayload;
import dev.betterdogs.net.LatchStatePayload;
import dev.betterdogs.net.ShakeOffPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import net.minecraft.world.World;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class BetterDogs implements ModInitializer {
    public static final String MOD_ID = "betterdogs";
    public static final Logger LOGGER = LoggerFactory.getLogger("Better Dogs");

    public static final RegistryKey<EntityType<?>> THROWN_STICK_KEY =
            RegistryKey.of(RegistryKeys.ENTITY_TYPE, Identifier.of(MOD_ID, "thrown_stick"));

    public static final EntityType<ThrownStickEntity> THROWN_STICK = Registry.register(Registries.ENTITY_TYPE, THROWN_STICK_KEY,
            EntityType.Builder.<ThrownStickEntity>create(ThrownStickEntity::new, SpawnGroup.MISC)
                    .dimensions(0.3F, 0.3F)
                    .maxTrackingRange(6)
                    .trackingTickInterval(5)
                    .build(THROWN_STICK_KEY));

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(DogCommandPayload.ID, DogCommandPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(ShakeOffPayload.ID, ShakeOffPayload.CODEC);
        PayloadTypeRegistry.playS2C().register(LatchStatePayload.ID, LatchStatePayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(DogCommandPayload.ID, (payload, context) -> {
            Entity e = Compat.world(context.player()).getEntityById(payload.entityId());
            if (e instanceof WolfEntity wolf) {
                DogBrain.handleCommand(context.player(), wolf, payload.command(), payload.arg());
            }
        });
        ServerPlayNetworking.registerGlobalReceiver(ShakeOffPayload.ID, (payload, context) -> DogBrain.onShake(context.player()));

        // Right-click with a stick throws it for your dogs to fetch.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            ItemStack stack = player.getStackInHand(hand);
            if (!stack.isOf(Items.STICK) || player.isSneaking()) return ActionResult.PASS;
            if (!Compat.isClient(world)) {
                ThrownStickEntity stick = new ThrownStickEntity(world, player, stack.copyWithCount(1));
                stick.setVelocity(player, player.getPitch(), player.getYaw(), 0.0F, 1.1F, 1.0F);
                world.spawnEntity(stick);
                world.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.ENTITY_SNOWBALL_THROW,
                        SoundCategory.PLAYERS, 0.5F, 0.7F);
                stack.decrementUnlessCreative(1, player);
            }
            player.swingHand(hand);
            return ActionResult.SUCCESS;
        });

        // Hitting the wolf that's biting you helps shake it off.
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof WolfEntity wolf && DogBrain.data(wolf).latchVictim != null) {
                DogBrain.onLatchedWolfHit(wolf, source.getAttacker());
            }
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            WolfEntity wolf = DogBrain.LATCHES.remove(handler.getPlayer().getUuid());
            if (wolf != null) DogBrain.endLatch(wolf, false);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> DogBrain.LATCHES.clear());

        LOGGER.info("Better Dogs loaded: woof.");
    }

    @SuppressWarnings("unused")
    private static boolean isServer(World world) {
        return !Compat.isClient(world);
    }
}
