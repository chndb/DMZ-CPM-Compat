package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.DMZPlayerRendererAccess;
import com.dragonminez.client.render.DMZPlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

@Mixin(value = DMZPlayerRenderer.class, remap = false)
public interface DMZPlayerRendererCallerMixin extends DMZPlayerRendererAccess {
    @Override
    @Accessor("caller")
    GeoRenderLayer<?> dmzcpm$getCaller();
}