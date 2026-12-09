package dev.betterdogs.client;

import dev.betterdogs.net.LatchStatePayload;
import dev.betterdogs.net.ShakeOffPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.MathHelper;

/** Client side of the wolf-bite struggle: the mash prompt, arm shaking and camera jolts. */
public final class ClientLatch {
    private ClientLatch() {}

    private static boolean active;
    private static float progress;
    private static int shakeTicks;
    private static int age;

    public static void update(LatchStatePayload p) {
        if (p.active() && !active) {
            age = 0;
        }
        active = p.active();
        progress = Math.max(p.progress(), active ? progress - 0.02F : 0F);
        if (!active) {
            progress = 0F;
            shakeTicks = 0;
        }
    }

    public static void reset() {
        active = false;
        progress = 0F;
    }

    public static void tick(MinecraftClient client) {
        if (!active) {
            while (BetterDogsClient.shakeKey.wasPressed()) { }
            return;
        }
        age++;
        while (BetterDogsClient.shakeKey.wasPressed()) {
            ClientPlayNetworking.send(ShakeOffPayload.INSTANCE);
            client.player.swingHand(Hand.MAIN_HAND);
            shakeTicks = 5;
            progress = Math.min(1F, progress + 0.07F);
        }
        // the wolf yanking on your arm
        float jolt = shakeTicks > 0 ? 2.5F : 0.8F;
        client.player.setYaw(client.player.getYaw() + (client.player.getRandom().nextFloat() - 0.5F) * jolt);
        client.player.setPitch(MathHelper.clamp(client.player.getPitch() + (client.player.getRandom().nextFloat() - 0.35F) * jolt, -90F, 90F));
        if (shakeTicks > 0) shakeTicks--;
    }

    public static void render(DrawContext ctx, RenderTickCounter tickCounter) {
        if (!active) return;
        MinecraftClient client = MinecraftClient.getInstance();
        TextRenderer tr = client.textRenderer;
        int w = ctx.getScaledWindowWidth();
        int h = ctx.getScaledWindowHeight();
        int cx = w / 2;
        int y = h / 2 + 22;

        // red vignette pulse at the edges
        int pulse = (int) (60 + 40 * Math.sin(age * 0.35));
        int edge = (pulse << 24) | 0x8A0000;
        ctx.fill(0, 0, w, 6, edge);
        ctx.fill(0, h - 6, w, h, edge);
        ctx.fill(0, 0, 6, h, edge);
        ctx.fill(w - 6, 0, w, h, edge);

        String key = BetterDogsClient.shakeKey.getBoundKeyLocalizedText().getString().toUpperCase();
        Text title = Text.literal("A WOLF HAS YOUR ARM!");
        Text hint = Text.literal("Mash [" + key + "] to shake it off!");
        int jitter = shakeTicks > 0 ? (age % 2 == 0 ? 1 : -1) : 0;
        ctx.drawCenteredTextWithShadow(tr, title, cx + jitter, y, 0xFFFF4040);
        ctx.drawCenteredTextWithShadow(tr, hint, cx, y + 12, 0xFFFFFFFF);

        int bw = 150;
        int bx = cx - bw / 2;
        int by = y + 26;
        ctx.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
        ctx.fill(bx, by, bx + bw, by + 6, 0xFF3A0D0D);
        int fill = (int) (bw * MathHelper.clamp(progress, 0F, 1F));
        ctx.fill(bx, by, bx + fill, by + 6, 0xFF4FD34F);
    }
}
