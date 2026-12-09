package dev.betterdogs.goal;

import dev.betterdogs.Compat;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import net.minecraft.entity.ai.FuzzyTargeting;
import net.minecraft.entity.ai.goal.Goal;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.math.Vec3d;

import java.util.EnumSet;

/** Free-roaming exploration during the day: long trots, then a sniff around. */
public class RoamGoal extends Goal {
    private final WolfEntity wolf;

    public RoamGoal(WolfEntity wolf) {
        this.wolf = wolf;
        this.setControls(EnumSet.of(Control.MOVE));
    }

    private boolean roaming() {
        DogData d = DogBrain.data(wolf);
        return wolf.isTamed() && !wolf.isSitting() && d.mode == DogMode.ROAM && !Compat.isNight(Compat.world(wolf))
                && d.latchVictim == null && d.vomitTicks <= 0;
    }

    @Override
    public boolean canStart() {
        if (!roaming() || wolf.getRandom().nextInt(40) != 0) return false;
        return true;
    }

    @Override
    public void start() {
        Vec3d t = FuzzyTargeting.find(wolf, 26, 8);
        if (t == null) t = FuzzyTargeting.find(wolf, 12, 6);
        if (t != null) wolf.getNavigation().startMovingTo(t.x, t.y, t.z, wolf.getRandom().nextInt(4) == 0 ? 1.3 : 1.0);
    }

    @Override
    public boolean shouldContinue() {
        return roaming() && !wolf.getNavigation().isIdle();
    }

    @Override
    public void stop() {
        DogBrain.data(wolf).sniffAnimTicks = 30 + wolf.getRandom().nextInt(30);
    }
}
