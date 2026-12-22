package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.tom.cpm.shared.animation.AnimationEngine;
import com.tom.cpm.shared.animation.AnimationState;
import com.tom.cpm.shared.model.PlayerModelParts;
import com.tom.cpm.shared.model.render.ModelRenderManager;
import com.tom.cpm.shared.model.render.VanillaModelPart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ModelRenderManager.RedirectHolder.class, remap = false)
public abstract class CPMParentRenderMixin {
    @Shadow
    private AnimationState animState;

    @Inject(method = "enableParentRendering", at = @At("HEAD"), cancellable = true)
    private void suppressVanillaPlayerPart(VanillaModelPart part, CallbackInfoReturnable<Boolean> cir) {
        boolean firstPersonHand = animState != null &&
                animState.animationMode == AnimationEngine.AnimationMode.HAND &&
                (part == PlayerModelParts.LEFT_ARM || part == PlayerModelParts.RIGHT_ARM);
        if (Client.isCPMRenderActive() || firstPersonHand) {
            cir.setReturnValue(false);
        }
    }
}