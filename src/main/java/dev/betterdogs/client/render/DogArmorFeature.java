package dev.betterdogs.client.render;

import dev.betterdogs.BetterDogs;
import dev.betterdogs.client.model.DogModel;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.DyedColorComponent;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;

/** Wolf armor re-drawn to fit the realistic dog's body. */
public class DogArmorFeature extends FeatureRenderer<DogRenderState, DogModel> {
    private static final Identifier ARMOR = Identifier.of(BetterDogs.MOD_ID, "textures/entity/dog/armor.png");
    private static final Identifier OVERLAY = Identifier.of(BetterDogs.MOD_ID, "textures/entity/dog/armor_overlay.png");
    private final DogModel armorModel;

    public DogArmorFeature(FeatureRendererContext<DogRenderState, DogModel> context, DogModel armorModel) {
        super(context);
        this.armorModel = armorModel;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, DogRenderState state, float limbAngle, float limbDistance) {
        if (state.invisible || !state.bodyArmor.isOf(Items.WOLF_ARMOR)) return;
        queue.getBatchingQueue(1).submitModel(armorModel, state, matrices, RenderLayer.getEntityCutoutNoCull(ARMOR),
                light, OverlayTexture.DEFAULT_UV, -1, null, state.outlineColor, null);
        DyedColorComponent dyed = state.bodyArmor.get(DataComponentTypes.DYED_COLOR);
        if (dyed != null) {
            int rgb = 0xFF000000 | dyed.rgb();
            queue.getBatchingQueue(2).submitModel(armorModel, state, matrices, RenderLayer.getEntityCutoutNoCull(OVERLAY),
                    light, OverlayTexture.DEFAULT_UV, rgb, null, state.outlineColor, null);
        }
    }
}
