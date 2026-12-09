package dev.betterdogs.mixin;

import dev.betterdogs.DogAccess;
import dev.betterdogs.DogBrain;
import dev.betterdogs.DogData;
import dev.betterdogs.DogMode;
import dev.betterdogs.HuntFilter;
import dev.betterdogs.goal.DogTargetGoals;
import dev.betterdogs.goal.FetchGoal;
import dev.betterdogs.goal.NightReturnGoal;
import dev.betterdogs.goal.RoamGoal;
import dev.betterdogs.goal.SniffLeadGoal;
import dev.betterdogs.goal.StayInAreaGoal;
import net.minecraft.entity.EntityData;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.data.DataTracker;
import net.minecraft.entity.data.TrackedData;
import net.minecraft.entity.data.TrackedDataHandlerRegistry;
import net.minecraft.entity.passive.TameableEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.storage.ReadView;
import net.minecraft.storage.WriteView;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.LocalDifficulty;
import net.minecraft.world.ServerWorldAccess;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WolfEntity.class)
public abstract class WolfEntityMixin extends TameableEntity implements DogAccess {
    @Unique
    private static final TrackedData<Integer> BD_STATE = DataTracker.registerData(WolfEntity.class, TrackedDataHandlerRegistry.INTEGER);

    @Unique
    private final DogData bd$dogData = new DogData();

    protected WolfEntityMixin(EntityType<? extends TameableEntity> type, World world) {
        super(type, world);
    }

    @Override
    public DogData bd$data() {
        return bd$dogData;
    }

    @Override
    public int bd$synced() {
        return this.dataTracker.get(BD_STATE);
    }

    @Override
    public void bd$setSynced(int value) {
        this.dataTracker.set(BD_STATE, value);
    }

    @Inject(method = "initDataTracker", at = @At("TAIL"))
    private void bd$initTracker(DataTracker.Builder builder, CallbackInfo ci) {
        builder.add(BD_STATE, 0);
    }

    @Inject(method = "initGoals", at = @At("TAIL"))
    private void bd$addGoals(CallbackInfo ci) {
        WolfEntity self = (WolfEntity) (Object) this;
        this.goalSelector.add(2, new SniffLeadGoal(self));
        this.goalSelector.add(2, new FetchGoal(self));
        this.goalSelector.add(3, new NightReturnGoal(self));
        this.goalSelector.add(4, new StayInAreaGoal(self));
        this.goalSelector.add(7, new RoamGoal(self));
        this.targetSelector.add(2, new DogTargetGoals.Guard(self));
        this.targetSelector.add(3, new DogTargetGoals.Hunt(self));
        this.targetSelector.add(4, new DogTargetGoals.Feral(self));
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void bd$tick(CallbackInfo ci) {
        DogBrain.tick((WolfEntity) (Object) this);
    }

    @Inject(method = "interactMob", at = @At("HEAD"), cancellable = true)
    private void bd$interact(PlayerEntity player, Hand hand, CallbackInfoReturnable<ActionResult> cir) {
        ActionResult r = DogBrain.tryFeed((WolfEntity) (Object) this, player, hand);
        if (r != null) cir.setReturnValue(r);
    }

    @Inject(method = "initialize", at = @At("RETURN"))
    private void bd$spawned(ServerWorldAccess world, LocalDifficulty difficulty, SpawnReason spawnReason,
                            @Nullable EntityData entityData, CallbackInfoReturnable<EntityData> cir) {
        if (spawnReason == SpawnReason.NATURAL || spawnReason == SpawnReason.CHUNK_GENERATION) {
            DogBrain.onNaturalSpawn((WolfEntity) (Object) this);
        } else {
            bd$dogData.spawnChecked = true;
        }
    }

    @Inject(method = "writeCustomData", at = @At("TAIL"))
    private void bd$write(WriteView view, CallbackInfo ci) {
        DogData d = bd$dogData;
        view.putInt("bd_mode", d.mode.ordinal());
        view.putInt("bd_hunt", d.hunt.ordinal());
        view.putInt("bd_buff", d.buffLevel);
        view.putInt("bd_buff_ticks", d.buffTicks);
        view.putBoolean("bd_feral", d.feral);
        view.putBoolean("bd_checked", d.spawnChecked);
        view.putBoolean("bd_stick", d.holdingStick);
        if (d.anchor != null) view.putLong("bd_anchor", d.anchor.asLong());
        if (d.sniffPos != null && d.sniffTarget != null) {
            view.putLong("bd_sniff_pos", d.sniffPos.asLong());
            view.putInt("bd_sniff_target", d.sniffTarget.ordinal());
        }
    }

    @Inject(method = "readCustomData", at = @At("TAIL"))
    private void bd$read(ReadView view, CallbackInfo ci) {
        DogData d = bd$dogData;
        d.mode = DogMode.byId(view.getInt("bd_mode", 0));
        d.hunt = HuntFilter.byId(view.getInt("bd_hunt", 0));
        d.buffLevel = view.getInt("bd_buff", 0);
        d.buffTicks = view.getInt("bd_buff_ticks", 0);
        d.feral = view.getBoolean("bd_feral", false);
        d.spawnChecked = view.getBoolean("bd_checked", true);
        d.holdingStick = view.getBoolean("bd_stick", false);
        long anchor = view.getLong("bd_anchor", Long.MIN_VALUE);
        d.anchor = anchor == Long.MIN_VALUE ? null : BlockPos.fromLong(anchor);
        long sniff = view.getLong("bd_sniff_pos", Long.MIN_VALUE);
        if (sniff != Long.MIN_VALUE) {
            d.sniffPos = BlockPos.fromLong(sniff);
            d.sniffTarget = dev.betterdogs.SniffTarget.byId(view.getInt("bd_sniff_target", 0));
        }
        if (d.mode == DogMode.SNIFF && d.sniffPos == null) d.mode = DogMode.FOLLOW;
        if ((d.mode == DogMode.STAY || d.mode == DogMode.GUARD) && d.anchor != null) {
            this.setPositionTarget(d.anchor, d.mode == DogMode.STAY ? DogBrain.STAY_RADIUS : DogBrain.GUARD_RADIUS);
        }
    }
}
