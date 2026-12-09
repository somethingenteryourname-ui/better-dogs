package dev.betterdogs.goal;

import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.ai.goal.ActiveTargetGoal;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.Difficulty;

/** Target selectors: buffed hunting, guarding, and feral packs that attack on sight. */
public final class DogTargetGoals {
    private DogTargetGoals() {}

    public static class Hunt extends ActiveTargetGoal<LivingEntity> {
        private final WolfEntity wolf;

        public Hunt(WolfEntity wolf) {
            super(wolf, LivingEntity.class, 5, true, false, (target, world) -> DogBrain.canHunt(wolf, target));
            this.wolf = wolf;
        }

        @Override
        public boolean canStart() {
            DogData d = DogBrain.data(wolf);
            return wolf.isTamed() && !wolf.isSitting() && d.buffLevel > 0 && d.mode != DogMode.SNIFF
                    && d.mode != DogMode.SIT && super.canStart();
        }

        @Override
        public boolean shouldContinue() {
            return DogBrain.data(wolf).buffLevel > 0 && super.shouldContinue();
        }
    }

    public static class Guard extends ActiveTargetGoal<LivingEntity> {
        private final WolfEntity wolf;

        public Guard(WolfEntity wolf) {
            super(wolf, LivingEntity.class, 5, true, false, (target, world) -> DogBrain.canGuardAttack(wolf, target));
            this.wolf = wolf;
        }

        @Override
        public boolean canStart() {
            return wolf.isTamed() && !wolf.isSitting() && DogBrain.data(wolf).mode == DogMode.GUARD && super.canStart();
        }
    }

    public static class Feral extends ActiveTargetGoal<PlayerEntity> {
        private final WolfEntity wolf;

        public Feral(WolfEntity wolf) {
            super(wolf, PlayerEntity.class, 10, true, false,
                    (target, world) -> DogBrain.isFeral(wolf) && world.getDifficulty() != Difficulty.PEACEFUL);
            this.wolf = wolf;
        }

        @Override
        public boolean canStart() {
            return DogBrain.isFeral(wolf) && !wolf.isBaby() && super.canStart();
        }
    }
}
