package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dragonminez.client.render.DMZPlayerRenderer;
import com.dragonminez.client.render.DMZRendererCache;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = DMZRendererCache.class, remap = false)
public abstract class DMZRendererCacheMixin {
    @Inject(method = "getRenderer", at = @At("RETURN"), cancellable = true)
    private static void skipDMZRendererDuringCPMRender(
            Player player,
            CallbackInfoReturnable<DMZPlayerRenderer<?>> cir
    ) {
        if (Client.isCPMRenderActive() && !Client.isCurioRenderActive()) {
            cir.setReturnValue(null);
        }
    }
}