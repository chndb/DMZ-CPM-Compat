package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.CPMInspectorCubeTintRenderer;
import com.tom.cpl.math.MatrixStack;
import com.tom.cpl.render.VBuffers;
import com.tom.cpm.client.PlayerRenderManager;
import com.tom.cpm.shared.model.RenderedCube;
import com.tom.cpm.shared.model.render.ModelRenderManager;
import net.minecraft.client.model.geom.ModelPart;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = PlayerRenderManager.RedirectModelRendererBase.class, remap = false)
public abstract class CPMInspectorCubeTintMixin implements ModelRenderManager.RedirectRenderer<ModelPart> {
    @Override
    public void render(RenderedCube cube, MatrixStack matrices, VBuffers buffers,
                       float red, float green, float blue, float alpha,
                       boolean renderAll, boolean renderCustom) {
        new CPMInspectorCubeTintRenderer(this).render(cube, matrices, buffers,
                red, green, blue, alpha, renderAll, renderCustom);
    }
}