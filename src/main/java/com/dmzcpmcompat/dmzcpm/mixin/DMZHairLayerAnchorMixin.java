package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dragonminez.client.render.layer.DMZHairLayer;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DMZHairLayer.class, remap = false)
public abstract class DMZHairLayerAnchorMixin {
    @Shadow @Final private Matrix4f headPose;
    @Shadow @Final private Matrix4f headBonePose;
    @Shadow @Final private Matrix3f headNormal;

    @Inject(method = "render", at = @At("HEAD"))
    private void dmzcpm$anchorHairToCPMHead(CallbackInfo ci) {
        Client.applyCPMHeadTransform(headPose, headBonePose, headNormal);
    }
}