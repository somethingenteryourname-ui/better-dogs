package dev.betterdogs.client;

import dev.betterdogs.BetterDogs;
import dev.betterdogs.client.model.DogModelData;
import dev.betterdogs.client.render.DogRenderer;
import dev.betterdogs.client.screen.DogCommandScreen;
import dev.betterdogs.net.LatchStatePayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityModelLayerRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.entity.FlyingItemEntityRenderer;
import net.minecraft.client.render.entity.model.EntityModelLayer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.projectile.ProjectileUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

public final class BetterDogsClient implements ClientModInitializer {
    public static final EntityModelLayer DOG_LAYER = new EntityModelLayer(Identifier.of(BetterDogs.MOD_ID, "dog"), "main");
    public static final EntityModelLayer DOG_COLLAR_LAYER = new EntityModelLayer(Identifier.of(BetterDogs.MOD_ID, "dog"), "collar");
    public static final EntityModelLayer DOG_ARMOR_LAYER = new EntityModelLayer(Identifier.of(BetterDogs.MOD_ID, "dog"), "armor");

    private static final KeyBinding.Category CATEGORY = KeyBinding.Category.create(Identifier.of(BetterDogs.MOD_ID, "main"));
    public static KeyBinding commandKey;
    public static KeyBinding shakeKey;

    @Override
    public void onInitializeClient() {
        EntityModelLayerRegistry.registerModelLayer(DOG_LAYER, DogModelData::main);
        EntityModelLayerRegistry.registerModelLayer(DOG_COLLAR_LAYER, DogModelData::collar);
        EntityModelLayerRegistry.registerModelLayer(DOG_ARMOR_LAYER, DogModelData::armor);
        EntityRendererRegistry.register(EntityType.WOLF, DogRenderer::new);
        EntityRendererRegistry.register(BetterDogs.THROWN_STICK, FlyingItemEntityRenderer::new);

        commandKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.betterdogs.command", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, CATEGORY));
        shakeKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.betterdogs.shake", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_X, CATEGORY));

        ClientPlayNetworking.registerGlobalReceiver(LatchStatePayload.ID, (payload, context) -> ClientLatch.update(payload));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientLatch.reset());
        HudElementRegistry.addLast(Identifier.of(BetterDogs.MOD_ID, "latch"), ClientLatch::render);

        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
    }

    private void tick(MinecraftClient client) {
        if (client.player == null) {
            while (commandKey.wasPressed()) { }
            return;
        }
        while (commandKey.wasPressed()) {
            if (client.currentScreen != null) continue;
            WolfEntity dog = lookedAtDog(client);
            if (dog != null) {
                client.setScreen(new DogCommandScreen(dog));
            } else {
                client.player.sendMessage(Text.literal("Look at one of your dogs to give it a command.").formatted(Formatting.GRAY), true);
            }
        }
        ClientLatch.tick(client);
    }

    @Nullable
    private static WolfEntity lookedAtDog(MinecraftClient client) {
        if (client.targetedEntity instanceof WolfEntity w && w.isTamed() && w.isOwner(client.player)) return w;
        Entity cam = client.getCameraEntity();
        if (cam == null) return null;
        double range = 32;
        Vec3d start = cam.getCameraPosVec(1.0F);
        Vec3d dir = cam.getRotationVec(1.0F);
        Vec3d end = start.add(dir.multiply(range));
        Box box = cam.getBoundingBox().stretch(dir.multiply(range)).expand(1.0);
        EntityHitResult hit = ProjectileUtil.raycast(cam, start, end, box,
                e -> e instanceof WolfEntity w && w.isTamed() && w.isOwner(client.player), range * range);
        if (hit == null) return null;
        HitResult block = client.world.raycast(new RaycastContext(start, hit.getPos(), RaycastContext.ShapeType.COLLIDER,
                RaycastContext.FluidHandling.NONE, cam));
        if (block.getType() == HitResult.Type.BLOCK && block.getPos().squaredDistanceTo(start) < hit.getPos().squaredDistanceTo(start) - 0.5) {
            return null;
        }
        return (WolfEntity) hit.getEntity();
    }
}
