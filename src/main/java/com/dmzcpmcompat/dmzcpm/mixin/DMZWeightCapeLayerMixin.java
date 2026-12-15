package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dmzcpmcompat.dmzcpm.Config;
import com.dragonminez.common.init.armor.client.render.WeightCapeRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AgeableListModel.class)
public abstract class DMZWeightCapeLayerMixin {
    @Inject(
            method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",
            at = @At("HEAD")
    )
    private void dmzcpm$offsetAnimatedCape(PoseStack poseStack, VertexConsumer buffer,
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha,
            CallbackInfo ci
    ) {
        if ((Object) this instanceof WeightCapeRenderer capeRenderer
                && capeRenderer.getCurrentEntity() instanceof AbstractClientPlayer player
                && Client.isCPMBodyReplacementActive(player)) {
            poseStack.pushPose();
            poseStack.translate(0.0, Config.getOffset(Config.DMZ_WEIGHT_CAPE_VERTICAL_OFFSET_PIXELS) / 16.0, 0.0);
        }
    }

    @Inject(
            method = "renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V",
            at = @At("RETURN")
    )
    private void dmzcpm$restoreAnimatedCapePose(PoseStack poseStack, VertexConsumer buffer,
            int packedLight, int packedOverlay, float red, float green, float blue, float alpha,
            CallbackInfo ci
    ) {
        if ((Object) this instanceof WeightCapeRenderer capeRenderer
                && capeRenderer.getCurrentEntity() instanceof AbstractClientPlayer player
                && Client.isCPMBodyReplacementActive(player)) {
            poseStack.popPose();
        }
    }
}