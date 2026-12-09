package dev.betterdogs;

import net.minecraft.util.math.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Per-dog server state. Saved with the wolf; the visual bits are synced to clients. */
public final class DogData {
    public DogMode mode = DogMode.FOLLOW;
    public HuntFilter hunt = HuntFilter.OFF;
    @Nullable public BlockPos anchor;

    // golden apple buff
    public int buffLevel;   // 0 none, 1 golden apple, 2 enchanted golden apple
    public int buffTicks;

    // wild packs
    public boolean feral;
    public boolean spawnChecked;

    // sniffing
    @Nullable public SniffTarget sniffTarget;
    @Nullable public BlockPos sniffPos;
    public int sniffMessageCooldown;

    // fetch
    public boolean holdingStick;

    // latch bite
    @Nullable public UUID latchVictim;
    public float latchProgress;
    public int latchTicks;
    public int latchCooldown;

    // transient animation timers (server side, synced as flags)
    public int vomitTicks;
    public int pendingVomitTicks;
    public int happyTicks;
    public int sniffAnimTicks;
    public boolean returningForNight;

    // ---- synced flags ----
    public static final int MODE_MASK = 0x7;            // bits 0-2
    public static final int BUFF_SHIFT = 3;             // bits 3-4
    public static final int F_LATCHING = 1 << 5;
    public static final int F_STICK = 1 << 6;
    public static final int F_VOMIT = 1 << 7;
    public static final int F_SNIFFING = 1 << 8;
    public static final int F_HAPPY = 1 << 9;
    public static final int F_FERAL = 1 << 10;

    public int pack() {
        int v = mode.ordinal() & MODE_MASK;
        v |= (Math.min(buffLevel, 3) & 0x3) << BUFF_SHIFT;
        if (latchVictim != null) v |= F_LATCHING;
        if (holdingStick) v |= F_STICK;
        if (vomitTicks > 0) v |= F_VOMIT;
        if (sniffAnimTicks > 0 || mode == DogMode.SNIFF) v |= F_SNIFFING;
        if (happyTicks > 0) v |= F_HAPPY;
        if (feral) v |= F_FERAL;
        return v;
    }

    public static DogMode mode(int packed) {
        return DogMode.byId(packed & MODE_MASK);
    }

    public static int buff(int packed) {
        return (packed >> BUFF_SHIFT) & 0x3;
    }

    public static boolean has(int packed, int flag) {
        return (packed & flag) != 0;
    }
}
