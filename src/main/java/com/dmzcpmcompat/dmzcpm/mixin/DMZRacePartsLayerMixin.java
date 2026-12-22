package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dragonminez.client.render.layer.DMZRacePartsLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.BakedGeoModel;

@Mixin(value = DMZRacePartsLayer.class, remap = false)
public abstract class DMZRacePartsLayerMixin {
    @Inject(method = "renderAccessories", at = @At("HEAD"))
    private void dmzcpm$beginHeadTechRender(
            PoseStack poseStack,
            AbstractClientPlayer player,
            BakedGeoModel playerModel,
            MultiBufferSource bufferSource,
            float partialTick,
            int packedLight,
            CallbackInfo ci
    ) {
        Client.beginDMZHeadTechRender();
    }

    @Inject(method = "renderAccessories", at = @At("RETURN"))
    private void dmzcpm$endHeadTechRender(
            PoseStack poseStack,
            AbstractClientPlayer player,
            BakedGeoModel playerModel,
            MultiBufferSource bufferSource,
            float partialTick,
            int packedLight,
            CallbackInfo ci
    ) {
        Client.endDMZHeadTechRender();
    }

    @Inject(method = "renderWeights", at = @At("HEAD"))
    private void dmzcpm$beginWeightAnchor(
            PoseStack poseStack,
            AbstractClientPlayer player,
            MultiBufferSource bufferSource,
            String anchorName,
            float partialTick,
            int packedLight,
            float alpha,
            CallbackInfo ci
    ) {
        Client.beginDMZWeightRender(poseStack, anchorName);
    }

    @Inject(method = "renderWeights", at = @At("RETURN"))
    private void dmzcpm$endWeightAnchor(
            PoseStack poseStack,
            AbstractClientPlayer player,
            MultiBufferSource bufferSource,
            String anchorName,
            float partialTick,
            int packedLight,
            float alpha,
            CallbackInfo ci
    ) {
        Client.endDMZWeightRender(poseStack);
    }

}