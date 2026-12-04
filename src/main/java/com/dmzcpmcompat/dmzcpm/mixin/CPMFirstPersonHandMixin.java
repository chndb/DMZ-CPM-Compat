package com.dmzcpmcompat.dmzcpm.mixin;

import com.dragonminez.client.render.DMZRenderHand;
import com.tom.cpm.client.CustomPlayerModelsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DMZRenderHand.class, remap = false)
public abstract class CPMFirstPersonHandMixin {
    @Inject(
            method = "renderPart(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;"
                    + "ILnet/minecraft/client/model/geom/ModelPart;Lnet/minecraft/resources/ResourceLocation;[F)V",
            at = @At("HEAD"),
            cancellable = true
    )
    private void renderCPMHand(
            com.mojang.blaze3d.vertex.PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            ModelPart dmzArm,
            ResourceLocation texture,
            float[] tint,
            CallbackInfo ci
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        AbstractClientPlayer player = minecraft.player;
        if (player == null || !player.getSkinTextureLocation().equals(texture)
                || !(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor clientAccessor)) {
            return;
        }

        var manager = clientAccessor.dmzcpm$getManager();
        if (manager == null
                || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
            return;
        }

        PlayerModel<AbstractClientPlayer> playerModel = playerRenderer.getModel();
        CustomPlayerModelsClient.INSTANCE.renderHand(bufferSource, playerModel);
        var boundPlayer = manager.getPlayerFromModel(playerModel);
        if (boundPlayer == null || boundPlayer.definition == null) {
            CustomPlayerModelsClient.INSTANCE.renderHandPost(bufferSource, playerModel);
            return;
        }

        ci.cancel();
        try {
            ModelPart cpmArm = dmzArm.x < 0.0F ? playerModel.rightArm : playerModel.leftArm;
            float red = tint == null ? 1.0F : tint[0];
            float green = tint == null ? 1.0F : tint[1];
            float blue = tint == null ? 1.0F : tint[2];
            cpmArm.render(
                    poseStack,
                    bufferSource.getBuffer(RenderType.entityCutout(texture)),
                    packedLight,
                    net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    red,
                    green,
                    blue,
                    1.0F
            );
        } finally {
            CustomPlayerModelsClient.INSTANCE.renderHandPost(bufferSource, playerModel);
        }
    }
}