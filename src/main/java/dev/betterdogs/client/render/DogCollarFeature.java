package dev.betterdogs.client.render;

import dev.betterdogs.BetterDogs;
import dev.betterdogs.client.model.DogModel;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.FeatureRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;

public class DogCollarFeature extends FeatureRenderer<DogRenderState, DogModel> {
    private static final Identifier COLLAR = Identifier.of(BetterDogs.MOD_ID, "textures/entity/dog/collar.png");
    private final DogModel collarModel;

    public DogCollarFeature(FeatureRendererContext<DogRenderState, DogModel> context, DogModel collarModel) {
        super(context);
        this.collarModel = collarModel;
    }

    @Override
    public void render(MatrixStack matrices, OrderedRenderCommandQueue queue, int light, DogRenderState state, float limbAngle, float limbDistance) {
        if (state.collarColor == null || state.invisible) return;
        int color = state.collarColor.getEntityColor();
        queue.getBatchingQueue(1).submitModel(collarModel, state, matrices, RenderLayer.getEntityCutoutNoCull(COLLAR),
                light, OverlayTexture.DEFAULT_UV, color, null, state.outlineColor, null);
    }
}
