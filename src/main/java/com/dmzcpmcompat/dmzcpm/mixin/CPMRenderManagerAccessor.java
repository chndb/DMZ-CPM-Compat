package com.dmzcpmcompat.dmzcpm.mixin;

import com.mojang.authlib.GameProfile;
import com.tom.cpm.shared.model.RenderManager;
import com.tom.cpm.shared.model.render.ModelRenderManager;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = RenderManager.class, remap = false)
public interface CPMRenderManagerAccessor {
    @Accessor("renderManager")
    ModelRenderManager<MultiBufferSource, ?, ModelPart, Model> dmzcpm$getRenderManager();
}