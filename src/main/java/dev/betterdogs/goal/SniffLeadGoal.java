package dev.betterdogs.goal;

import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import dev.betterdogs.DogSounds;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.ai.pathing.Path;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Runs toward the scent, stopping to wait whenever the owner falls behind. */
public class SniffLeadGoal extends Goal {
    private static final double WAIT_DIST = 14;
    private final WolfEntity wolf;
    private int repath;
    private int barkTimer;

    public SniffLeadGoal(WolfEntity wolf) {
        this.wolf = wolf;
        this.setControls(EnumSet.of(Control.MOVE, Control.LOOK));
    }

    @Override
    public boolean canStart() {
        DogData d = DogBrain.data(wolf);
        return wolf.isTamed() && !wolf.isSitting() && d.mode == DogMode.SNIFF && d.sniffPos != null && d.latchVictim == null;
    }

    @Override
    public boolean shouldContinue() {
        return canStart();
    }

    @Override
    public boolean shouldRunEveryTick() {
        return true;
    }

    @Override
    public void start() {
        repath = 0;
        barkTimer = 40;
    }

    @Override
    public void stop() {
        wolf.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (!(Compat.world(wolf) instanceof ServerWorld sw)) return;
        DogData d = DogBrain.data(wolf);
        BlockPos target = d.sniffPos;
        if (target == null) return;
        double dx = target.getX() + 0.5 - wolf.getX();
        double dz = target.getZ() + 0.5 - wolf.getZ();
        double hd = Math.sqrt(dx * dx + dz * dz);
        if (hd < 12) {
            DogBrain.sniffFound(wolf);
            return;
        }
        LivingEntity owner = wolf.getOwner();
        PlayerEntity ownerPlayer = owner instanceof PlayerEntity p ? p : null;
        DogBrain.sniffProgress(wolf, ownerPlayer);

        boolean ownerHere = owner != null && Compat.world(owner) == sw;
        double od = ownerHere ? wolf.distanceTo(owner) : 0;
        if (ownerHere && od > 40) {
            // owner got lost: go back for them
            if (--repath <= 0) {
                repath = 10;
                wolf.getNavigation().startMovingTo(owner, 1.3);
            }
            return;
        }
        if (ownerHere && od > WAIT_DIST) {
            wolf.getNavigation().stop();
            wolf.getLookControl().lookAt(owner, 30F, 30F);
            d.happyTicks = Math.max(d.happyTicks, 10);
            if (--barkTimer <= 0) {
                barkTimer = 50 + wolf.getRandom().nextInt(30);
                DogSounds.bark(wolf);
            }
            return;
        }
        if (wolf.age % 70 == 0) d.sniffAnimTicks = 18;
        if (--repath <= 0 || wolf.getNavigation().isIdle()) {
            repath = 25;
            Vec3d dir = new Vec3d(dx, 0, dz).normalize();
            double step = Math.min(14, hd);
            Path path = null;
            for (double turn : new double[]{0, 0.5, -0.5, 1.0, -1.0, 1.6, -1.6}) {
                Vec3d rd = dir.rotateY((float) turn);
                int x = (int) Math.floor(wolf.getX() + rd.x * step);
                int z = (int) Math.floor(wolf.getZ() + rd.z * step);
                int y = DogBrain.surfaceY(sw, x, z, wolf.getBlockY());
                path = wolf.getNavigation().findPathTo(x + 0.5, y, z + 0.5, 1);
                if (path != null) break;
            }
            if (path != null) {
                wolf.getNavigation().startMovingAlong(path, 1.2);
            }
        }
        wolf.getLookControl().lookAt(wolf.getX() + dx, wolf.getEyeY() - 0.3, wolf.getZ() + dz);
    }
}
