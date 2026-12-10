package dev.betterdogs.client.model;

import dev.betterdogs.client.render.DogRenderState;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.EntityModel;
import net.minecraft.util.math.MathHelper;

/**
 * The realistic dog. Built at double resolution (see tools/dogspec.py) and
 * scaled by half on the "dog" root part.
 */
public class DogModel extends EntityModel<DogRenderState> {
    private static final float PI = (float) Math.PI;

    private final ModelPart dog, torso, neck, head, muzzle, jaw, tongueTip, stick, earL, earR;
    private final ModelPart legFL, legFLLower, legFR, legFRLower;
    private final ModelPart legHL, legHLHock, legHLMeta, legHR, legHRHock, legHRMeta;
    private final ModelPart tail, tail2, tail3, tail4;

    public DogModel(ModelPart root) {
        super(root);
        this.dog = root.getChild("dog");
        this.torso = dog.getChild("torso");
        this.neck = torso.getChild("neck");
        this.head = torso.getChild("head");
        this.muzzle = head.getChild("muzzle");
        this.jaw = muzzle.getChild("jaw");
        this.tongueTip = jaw.getChild("tongue_tip");
        this.stick = jaw.getChild("stick");
        this.earL = head.getChild("ear_l");
        this.earR = head.getChild("ear_r");
        this.legFL = torso.getChild("leg_fl");
        this.legFLLower = legFL.getChild("leg_fl_lower");
        this.legFR = torso.getChild("leg_fr");
        this.legFRLower = legFR.getChild("leg_fr_lower");
        this.legHL = torso.getChild("leg_hl");
        this.legHLHock = legHL.getChild("leg_hl_hock");
        this.legHLMeta = legHLHock.getChild("leg_hl_meta");
        this.legHR = torso.getChild("leg_hr");
        this.legHRHock = legHR.getChild("leg_hr_hock");
        this.legHRMeta = legHRHock.getChild("leg_hr_meta");
        this.tail = torso.getChild("tail");
        this.tail2 = tail.getChild("tail2");
        this.tail3 = tail2.getChild("tail3");
        this.tail4 = tail3.getChild("tail4");
    }

    @Override
    public void setAngles(DogRenderState s) {
        super.setAngles(s);
        dog.xScale = 0.5F;
        dog.yScale = 0.5F;
        dog.zScale = 0.5F;
        head.xScale = 1.1F;
        head.yScale = 1.1F;
        head.zScale = 1.1F;

        float age = s.age;
        float limb = s.limbSwingAnimationProgress;
        float amp = Math.min(1.0F, s.limbSwingAmplitude);

        // ---- head look ----
        head.yaw = s.relativeHeadYaw * MathHelper.RADIANS_PER_DEGREE;
        head.pitch = s.pitch * MathHelper.RADIANS_PER_DEGREE;
        head.roll = s.begProgress * 0.15F * PI;

        // ---- walk / trot cycle ----
        float sw = limb * 0.6662F;
        legFL.pitch = MathHelper.cos(sw) * 1.1F * amp;
        legFR.pitch = MathHelper.cos(sw + PI) * 1.1F * amp;
        legFLLower.pitch = Math.max(0F, MathHelper.sin(sw)) * 1.0F * amp;
        legFRLower.pitch = Math.max(0F, MathHelper.sin(sw + PI)) * 1.0F * amp;
        legHL.pitch += MathHelper.cos(sw + PI) * 0.9F * amp;
        legHR.pitch += MathHelper.cos(sw) * 0.9F * amp;
        legHLHock.pitch += Math.max(0F, -MathHelper.sin(sw + PI)) * 0.6F * amp;
        legHRHock.pitch += Math.max(0F, -MathHelper.sin(sw)) * 0.6F * amp;
        torso.originY += MathHelper.sin(sw * 2F) * 0.7F * amp;
        head.pitch += MathHelper.sin(sw * 2F + 0.6F) * 0.05F * amp;
        // breathing
        torso.yScale = 1.0F + MathHelper.sin(age * (s.panting ? 0.9F : 0.12F)) * (s.panting ? 0.012F : 0.006F);

        // ---- tail ----
        tail.pitch = s.tailAngle;
        if (s.angry) {
            tail.pitch = 1.15F;
        } else if (s.happy) {
            tail.pitch = Math.max(tail.pitch, 1.35F);
            float w = MathHelper.sin(age * 1.25F);
            tail.yaw = w * 0.7F;
            tail2.yaw = MathHelper.sin(age * 1.25F - 0.7F) * 0.35F;
            tail3.yaw = MathHelper.sin(age * 1.25F - 1.4F) * 0.25F;
            tail4.yaw = MathHelper.sin(age * 1.25F - 2.1F) * 0.2F;
            torso.yaw = w * 0.04F;
        } else if (s.softWag) {
            tail.yaw = MathHelper.sin(age * 0.45F) * 0.25F;
            tail2.yaw = MathHelper.sin(age * 0.45F - 0.7F) * 0.12F;
        } else {
            tail.yaw = MathHelper.sin(age * 0.07F) * 0.05F;
        }
        tail2.pitch += amp * -0.2F;
        tail3.pitch += amp * -0.15F;
        tail4.pitch += amp * -0.1F;

        // ---- jaw, tongue, ears ----
        float jawOpen = 0F;
        tongueTip.visible = false;
        if (s.panting) {
            jawOpen = 0.32F + MathHelper.sin(age * 0.9F) * 0.05F;
            tongueTip.visible = true;
            tongueTip.pitch = 0.85F + MathHelper.sin(age * 0.9F) * 0.06F;
        }
        if (s.angry) {
            jawOpen = Math.max(jawOpen, 0.08F + Math.abs(MathHelper.sin(age * 0.3F)) * 0.08F);
            earL.pitch = 0.55F;
            earR.pitch = 0.55F;
        }
        if (s.attackSwing > 0F) {
            jawOpen = Math.max(jawOpen, MathHelper.sin(s.attackSwing * PI) * 0.75F);
        }
        stick.visible = s.holdingStick;
        if (s.holdingStick) {
            jawOpen = Math.max(jawOpen, 0.14F);
            tongueTip.visible = false;
        }
        if (s.sniffing && !s.latching) {
            head.pitch = 0.6F + MathHelper.sin(age * 2.4F) * 0.06F;
            neck.pitch += 0.25F;
            earL.pitch = -0.15F;
            earR.pitch = -0.15F;
        }
        if (s.vomiting) {
            head.pitch = 0.85F + MathHelper.sin(age * 1.7F) * 0.12F;
            neck.pitch += 0.35F;
            jawOpen = 0.55F + MathHelper.sin(age * 1.7F) * 0.15F;
            tongueTip.visible = true;
            tongueTip.pitch = 1.1F;
            torso.originY += MathHelper.sin(age * 1.7F) * 0.8F;
        }
        jaw.pitch = jawOpen;

        // ---- whole-body poses ----
        if (s.latching) {
            poseLatch(age);
        } else if (s.sitting) {
            poseSit();
        }

        // shaking off water
        if (s.shakeProgress > 0F) {
            torso.roll = MathHelper.sin(s.shakeProgress * PI * 4F) * 0.25F;
            head.roll = MathHelper.sin(s.shakeProgress * PI * 4F + 0.5F) * 0.35F;
        }
    }

    private void poseSit() {
        float t = -0.75F;
        torso.originY = -14.5F;
        torso.originZ = 3F;
        torso.pitch = t;
        head.pitch -= t;
        neck.pitch = 0.55F - t * 0.4F;
        legFL.pitch = -t;
        legFR.pitch = -t;
        legFLLower.pitch = 0F;
        legFRLower.pitch = 0F;
        legHL.pitch = -0.3F - 1.05F;
        legHR.pitch = -0.3F - 1.05F;
        legHL.originX = -3.9F;
        legHR.originX = 3.9F;
        legHLHock.pitch = 2.3F;
        legHRHock.pitch = 2.3F;
        legHLMeta.pitch = -1.0F;
        legHRMeta.pitch = -1.0F;
        tail.pitch = 2.0F;
    }

    private void poseLatch(float age) {
        float t = -1.15F;
        torso.originY = -27F;
        torso.originZ = 6F;
        torso.pitch = t;
        torso.roll = MathHelper.sin(age * 0.9F) * 0.08F;
        head.pitch = -t + 0.05F;
        head.yaw = 0F;
        head.roll = MathHelper.sin(age * 1.6F) * 0.3F;   // shaking the arm
        neck.pitch = 0.85F;
        legFL.pitch = -0.5F;
        legFR.pitch = -0.6F;
        legFLLower.pitch = 0.9F;
        legFRLower.pitch = 1.0F;
        legHL.pitch = -0.3F - t - 0.25F;
        legHR.pitch = -0.3F - t - 0.25F;
        legHLHock.pitch = 0.65F;
        legHRHock.pitch = 0.65F;
        tail.pitch = 0.25F;
        tail.yaw = MathHelper.sin(age * 0.5F) * 0.3F;
        jaw.pitch = 0.18F;
        earL.pitch = 0.6F;
        earR.pitch = 0.6F;
    }
}
