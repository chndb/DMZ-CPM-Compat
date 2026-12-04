package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Config;
import com.dragonminez.client.render.DMZRenderHand;
import com.mojang.blaze3d.vertex.PoseStack;
import com.tom.cpm.client.CustomPlayerModelsClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DMZRenderHand.class, remap = false)
public abstract class CPMMapHandMixin {

    @Inject(method = "renderRightHand", at = @At("HEAD"), cancellable = true)
    private void dmzcpm$renderRightMapHand(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            AbstractClientPlayer player,
            CallbackInfo ci
    ) {
        if (dmzcpm$renderCPMMapHand(poseStack, bufferSource, packedLight, player, HumanoidArm.RIGHT)) {
            ci.cancel();
        }
    }

    @Inject(method = "renderLeftHand", at = @At("HEAD"), cancellable = true)
    private void dmzcpm$renderLeftMapHand(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            AbstractClientPlayer player,
            CallbackInfo ci
    ) {
        if (dmzcpm$renderCPMMapHand(poseStack, bufferSource, packedLight, player, HumanoidArm.LEFT)) {
            ci.cancel();
        }
    }

    @Unique
    private boolean dmzcpm$renderCPMMapHand(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            AbstractClientPlayer player,
            HumanoidArm arm
    ) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null
                || Config.isCPMFirstPersonItem(player.getMainHandItem())
                || Config.isCPMFirstPersonItem(player.getOffhandItem())) {
            if (!(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor clientAccessor)) {
                return false;
            }

            var manager = clientAccessor.dmzcpm$getManager();
            if (manager == null
                    || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer playerRenderer)) {
                return false;
            }

            PlayerModel<AbstractClientPlayer> playerModel = playerRenderer.getModel();
            CustomPlayerModelsClient.INSTANCE.renderHand(bufferSource, playerModel);
            boolean hasBoundModel;
            try {
                var boundPlayer = manager.getPlayerFromModel(playerModel);
                hasBoundModel = boundPlayer != null && boundPlayer.definition != null;
            } finally {
                CustomPlayerModelsClient.INSTANCE.renderHandPost(bufferSource, playerModel);
            }

            if (!hasBoundModel) {
                return false;
            }

            if (arm == HumanoidArm.RIGHT) {
                playerRenderer.renderRightHand(poseStack, bufferSource, packedLight, player);
            } else {
                playerRenderer.renderLeftHand(poseStack, bufferSource, packedLight, player);
            }
            return true;
        }

        return false;
    }

}