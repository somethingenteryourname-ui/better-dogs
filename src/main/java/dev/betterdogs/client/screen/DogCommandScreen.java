package dev.betterdogs.client.screen;

import dev.betterdogs.DogAccess;
import dev.betterdogs.DogCommand;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import dev.betterdogs.HuntFilter;
import dev.betterdogs.SniffTarget;
import dev.betterdogs.net.DogCommandPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** Radial command wheel for one dog. */
public class DogCommandScreen extends Screen {
    private enum Page { MAIN, SNIFF, HUNT }

    private record Option(String label, ItemStack icon, Runnable action) {}

    private final WolfEntity dog;
    private Page page = Page.MAIN;
    private List<Option> options = List.of();
    private int hovered = -1;
    private int openTicks;

    public DogCommandScreen(WolfEntity dog) {
        super(Text.literal("Dog Commands"));
        this.dog = dog;
        rebuild();
    }

    private void send(int command, int arg) {
        ClientPlayNetworking.send(new DogCommandPayload(dog.getId(), command, arg));
        this.close();
    }

    private void go(Page p) {
        page = p;
        openTicks = 0;
        rebuild();
    }

    private void rebuild() {
        List<Option> o = new ArrayList<>();
        switch (page) {
            case MAIN -> {
                o.add(new Option("Follow", new ItemStack(Items.LEAD), () -> send(DogCommand.FOLLOW, 0)));
                o.add(new Option("Rest", new ItemStack(Items.RED_BED), () -> send(DogCommand.SIT, 0)));
                o.add(new Option("Stay here", new ItemStack(Items.OAK_FENCE), () -> send(DogCommand.STAY, 0)));
                o.add(new Option("Roam free", new ItemStack(Items.COMPASS), () -> send(DogCommand.ROAM, 0)));
                o.add(new Option("Guard", new ItemStack(Items.SHIELD), () -> send(DogCommand.GUARD, 0)));
                o.add(new Option("Sniff out...", new ItemStack(Items.FILLED_MAP), () -> go(Page.SNIFF)));
                o.add(new Option("Hunt...", new ItemStack(Items.GOLDEN_APPLE), () -> go(Page.HUNT)));
                o.add(new Option("Come here", new ItemStack(Items.GOAT_HORN), () -> send(DogCommand.COME, 0)));
                o.add(new Option("Speak", new ItemStack(Items.NOTE_BLOCK), () -> send(DogCommand.SPEAK, 0)));
            }
            case SNIFF -> {
                o.add(new Option("Village", new ItemStack(Items.BELL), () -> send(DogCommand.SNIFF, SniffTarget.VILLAGE.ordinal())));
                o.add(new Option("River", new ItemStack(Items.WATER_BUCKET), () -> send(DogCommand.SNIFF, SniffTarget.RIVER.ordinal())));
                o.add(new Option("Shipwreck", new ItemStack(Items.OAK_BOAT), () -> send(DogCommand.SNIFF, SniffTarget.SHIPWRECK.ordinal())));
                o.add(new Option("Ruined portal", new ItemStack(Items.CRYING_OBSIDIAN), () -> send(DogCommand.SNIFF, SniffTarget.RUINED_PORTAL.ordinal())));
                o.add(new Option("Mineshaft", new ItemStack(Items.RAIL), () -> send(DogCommand.SNIFF, SniffTarget.MINESHAFT.ordinal())));
                o.add(new Option("Death spot", new ItemStack(Items.SKELETON_SKULL), () -> send(DogCommand.SNIFF, SniffTarget.DEATH_SPOT.ordinal())));
                o.add(new Option("Your bed", new ItemStack(Items.WHITE_BED), () -> send(DogCommand.SNIFF, SniffTarget.HOME.ordinal())));
                o.add(new Option("Back", new ItemStack(Items.ARROW), () -> go(Page.MAIN)));
            }
            case HUNT -> {
                o.add(new Option("Don't hunt", new ItemStack(Items.BARRIER), () -> send(DogCommand.HUNT, HuntFilter.OFF.ordinal())));
                o.add(new Option("Hostile", new ItemStack(Items.IRON_SWORD), () -> send(DogCommand.HUNT, HuntFilter.HOSTILE.ordinal())));
                o.add(new Option("Undead only", new ItemStack(Items.ROTTEN_FLESH), () -> send(DogCommand.HUNT, HuntFilter.UNDEAD.ordinal())));
                o.add(new Option("Passive only", new ItemStack(Items.PORKCHOP), () -> send(DogCommand.HUNT, HuntFilter.PASSIVE.ordinal())));
                o.add(new Option("Any mob", new ItemStack(Items.NETHERITE_SWORD), () -> send(DogCommand.HUNT, HuntFilter.ALL.ordinal())));
                o.add(new Option("Back", new ItemStack(Items.ARROW), () -> go(Page.MAIN)));
            }
        }
        options = o;
        hovered = -1;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        openTicks++;
        if (!dog.isAlive() || dog.isRemoved()) this.close();
    }

    private int radius() {
        return Math.min(96, Math.min(this.width, this.height) / 2 - 30);
    }

    private int optionAt(double mx, double my) {
        double dx = mx - this.width / 2.0;
        double dy = my - this.height / 2.0;
        double dist = Math.sqrt(dx * dx + dy * dy);
        if (dist < 34 || dist > radius() + 40) return -1;
        double ang = Math.toDegrees(Math.atan2(dy, dx)) + 90.0;
        ang = (ang % 360 + 360) % 360;
        double slice = 360.0 / options.size();
        return (int) Math.floor((ang + slice / 2) / slice) % options.size();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int cx = this.width / 2;
        int cy = this.height / 2;
        hovered = optionAt(mouseX, mouseY);
        float grow = MathHelper.clamp((openTicks + delta) / 4F, 0F, 1F);
        int r = (int) (radius() * (0.6F + 0.4F * grow));

        // centre: dog info
        int packed = DogAccess.synced(dog);
        DogMode mode = DogData.mode(packed);
        int buff = DogData.buff(packed);
        String name = dog.hasCustomName() ? dog.getName().getString() : "Your dog";
        ctx.fill(cx - 46, cy - 26, cx + 46, cy + 26, 0xC0101418);
        outline(ctx, cx - 46, cy - 26, cx + 46, cy + 26, 0xFF6B5A44);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(name), cx, cy - 21, 0xFFFFE7B0);
        String hp = "❤ " + Math.round(dog.getHealth()) + "/" + Math.round(dog.getMaxHealth());
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(hp), cx, cy - 9, 0xFFFF6060);
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(mode.label), cx, cy + 3, 0xFFB8D8FF);
        if (buff > 0) {
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(buff >= 2 ? "✦ SUPER BUFFED" : "✦ Buffed"), cx, cy + 14, 0xFFFFC233);
        } else {
            String pageName = switch (page) {
                case MAIN -> "Pick a command";
                case SNIFF -> "Sniff out...";
                case HUNT -> "Hunt (needs buff)";
            };
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(pageName), cx, cy + 14, 0xFF9A9A9A);
        }

        // option tiles around the circle
        int n = options.size();
        for (int i = 0; i < n; i++) {
            double ang = Math.toRadians(-90 + i * 360.0 / n);
            int x = cx + (int) Math.round(Math.cos(ang) * r);
            int y = cy + (int) Math.round(Math.sin(ang) * r);
            boolean hot = i == hovered;
            int w = 34, h = 22;
            int bg = hot ? 0xE0E0A84A : 0xC0202428;
            int border = hot ? 0xFFFFE0A0 : 0xFF57483A;
            ctx.fill(x - w, y - h, x + w, y + h, bg);
            outline(ctx, x - w, y - h, x + w, y + h, border);
            ctx.drawItem(options.get(i).icon(), x - 8, y - 17);
            ctx.drawCenteredTextWithShadow(textRenderer, Text.literal(options.get(i).label()), x, y + 5,
                    hot ? 0xFF201608 : 0xFFF2E6D0);
            String num = String.valueOf(i + 1);
            ctx.drawTextWithShadow(textRenderer, Text.literal(num), x - w + 3, y - h + 3, 0xFF8C7A66);
        }
        ctx.drawCenteredTextWithShadow(textRenderer, Text.literal("Click or press 1-" + n + "   •   Esc to close"),
                cx, this.height - 16, 0xFF9A9A9A);
    }

    private static void outline(DrawContext ctx, int x0, int y0, int x1, int y1, int color) {
        ctx.fill(x0, y0, x1, y0 + 1, color);
        ctx.fill(x0, y1 - 1, x1, y1, color);
        ctx.fill(x0, y0, x0 + 1, y1, color);
        ctx.fill(x1 - 1, y0, x1, y1, color);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        int i = optionAt(click.x(), click.y());
        if (click.button() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && page != Page.MAIN) {
            go(Page.MAIN);
            return true;
        }
        if (i >= 0 && i < options.size()) {
            options.get(i).action().run();
            return true;
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int key = input.key();
        if (key >= GLFW.GLFW_KEY_1 && key <= GLFW.GLFW_KEY_9) {
            int i = key - GLFW.GLFW_KEY_1;
            if (i < options.size()) {
                options.get(i).action().run();
                return true;
            }
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && page != Page.MAIN) {
            go(Page.MAIN);
            return true;
        }
        return super.keyPressed(input);
    }
}
