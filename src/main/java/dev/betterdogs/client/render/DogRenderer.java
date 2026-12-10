package dev.betterdogs.client.render;

import dev.betterdogs.BetterDogs;
import dev.betterdogs.DogAccess;
import dev.betterdogs.DogData;
import dev.betterdogs.client.BetterDogsClient;
import dev.betterdogs.client.model.DogModel;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.MobEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.passive.WolfEntity;
import net.minecraft.util.Identifier;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

public class DogRenderer extends MobEntityRenderer<WolfEntity, DogRenderState, DogModel> {
    private static final Set<String> VARIANTS = Set.of("pale", "woods", "ashen", "black", "chestnut", "rusty", "spotted", "striped", "snowy");
    private static final Map<String, Identifier> TEXTURES = new HashMap<>();

    public DogRenderer(EntityRendererFactory.Context ctx) {
        super(ctx, new DogModel(ctx.getPart(BetterDogsClient.DOG_LAYER)), 0.5F);
        this.addFeature(new DogArmorFeature(this, new DogModel(ctx.getPart(BetterDogsClient.DOG_ARMOR_LAYER))));
        this.addFeature(new DogCollarFeature(this, new DogModel(ctx.getPart(BetterDogsClient.DOG_COLLAR_LAYER))));
    }

    private static Identifier texture(String variant, boolean angry) {
        String key = (VARIANTS.contains(variant) ? variant : "pale") + (angry ? "_angry" : "");
        return TEXTURES.computeIfAbsent(key, k -> Identifier.of(BetterDogs.MOD_ID, "textures/entity/dog/" + k + ".png"));
    }

    @Override
    public DogRenderState createRenderState() {
        return new DogRenderState();
    }

    @Override
    public Identifier getTexture(DogRenderState state) {
        return state.texture;
    }

    @Override
    public void updateRenderState(WolfEntity wolf, DogRenderState s, float tickDelta) {
        super.updateRenderState(wolf, s, tickDelta);
        int packed = DogAccess.synced(wolf);
        s.tamed = wolf.isTamed();
        s.angry = wolf.hasAngerTime() || (DogData.has(packed, DogData.F_FERAL) && wolf.getTarget() != null)
                || DogData.has(packed, DogData.F_LATCHING);
        String variant = ((dev.betterdogs.mixin.WolfEntityInvoker) wolf).bd$getVariant().getKey().map(k -> k.getValue().getPath()).orElse("pale");
        s.texture = texture(variant, s.angry);
        s.tailAngle = wolf.getTailAngle();
        s.sitting = wolf.isInSittingPose() || (wolf.isTamed() && wolf.isSitting());
        s.begProgress = wolf.getBegAnimationProgress(tickDelta);
        s.shakeProgress = wolf.getShakeProgress(tickDelta);
        s.wetness = wolf.getFurWetBrightnessMultiplier(tickDelta);
        s.collarColor = wolf.isTamed() ? wolf.getCollarColor() : null;
        s.bodyArmor = wolf.getEquippedStack(EquipmentSlot.BODY).copy();

        s.latching = DogData.has(packed, DogData.F_LATCHING);
        s.holdingStick = DogData.has(packed, DogData.F_STICK);
        s.vomiting = DogData.has(packed, DogData.F_VOMIT);
        s.sniffing = DogData.has(packed, DogData.F_SNIFFING) && wolf.getVelocity().horizontalLengthSquared() < 0.004;
        s.happy = DogData.has(packed, DogData.F_HAPPY);
        s.buffLevel = DogData.buff(packed);
        s.attackSwing = wolf.getHandSwingProgress(tickDelta);

        PlayerEntity me = MinecraftClient.getInstance().player;
        boolean ownerNear = me != null && wolf.isTamed() && wolf.isOwner(me) && wolf.squaredDistanceTo(me) < 7 * 7;
        s.softWag = ownerNear && !s.angry;
        float speed = (float) wolf.getVelocity().horizontalLength();
        boolean hot = wolf.getEntityWorld().getBiome(wolf.getBlockPos()).value().getTemperature() > 1.0F;
        s.panting = !s.angry && !s.holdingStick && !s.latching
                && (speed > 0.16F || s.happy || hot || (wolf.isTamed() && (((wolf.age + wolf.getId() * 137) / 160) % 5 == 0)));
    }

    @Override
    protected void scale(DogRenderState state, MatrixStack matrices) {
        if (state.buffLevel >= 2) {
            matrices.scale(1.08F, 1.08F, 1.08F);
        }
    }
}
