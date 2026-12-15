package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dmzcpmcompat.dmzcpm.OffsetSync;
import com.dragonminez.client.render.DMZPlayerRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DMZPlayerRenderer.class, remap = false)
public abstract class DMZPlayerRendererRenderMixin {
    @Inject(method = "render", at = @At("HEAD"))
    private void dmzcpm$clearStaleHairAnchor(
            AbstractClientPlayer player,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        OffsetSync.beginRenderingPlayer(player.getUUID(), player.isLocalPlayer());
        Client.beginDMZPlayerRender();
        Client.clearCPMHeadTransform();
    }

    @Inject(method = "render", at = @At("RETURN"))
    private void dmzcpm$clearGeometrySuppression(
            AbstractClientPlayer player,
            float entityYaw,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            CallbackInfo ci
    ) {
        Client.setSuppressDMZBaseGeometry(false, player);
        Client.clearCPMHeadTransform();
        Client.endDMZPlayerRender();
        OffsetSync.endRenderingPlayer();
    }
}