package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AgeableListModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.Map;

@Mixin(AgeableListModel.class)
public abstract class PlayerModelMixin {
    private static final ThreadLocal<Deque<Map<ModelPart, ModelPartState>>> VANILLA_CUBOID_STATES =
            ThreadLocal.withInitial(ArrayDeque::new);

    private record ModelPartState(boolean skipDraw, boolean visible) {
    }

    @Inject(method = "renderToBuffer", at = @At("HEAD"))
    private void applyDMZAnimationsBeforePlayerModelRender(
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha,
            CallbackInfo ci
    ) {
        Object model = this;
        if (model instanceof PlayerModel<?> playerModel) {
            if (Client.isCPMRenderActive()) {
                if (!Client.isCPMInspectorPreview()) {
                    applyDMZAnimations(playerModel);
                    Client.captureCPMHeadTransform(poseStack, playerModel);
                }
                hideVanillaCuboids(playerModel);
            } else if (isScreenShowingPlayerHead(Minecraft.getInstance())) {
                showHeadForScreen(playerModel);
            }
        }
    }

    @Inject(method = "renderToBuffer", at = @At("RETURN"))
    private void restoreVanillaCuboidsAfterPlayerModelRender(
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha,
            CallbackInfo ci
    ) {
        if ((Object) this instanceof PlayerModel<?> playerModel &&
                (Client.isCPMRenderActive() || isScreenShowingPlayerHead(Minecraft.getInstance()))) {
            try {
                if (Client.isCPMRenderActive() && !Client.isCPMInspectorPreview()) {
                    renderChouShiyokenBonusArms(
                            playerModel, poseStack, vertexConsumer, packedLight, packedOverlay
                    );
                }
            } finally {
                restoreVanillaCuboids();
            }
        }
    }

    private static void renderChouShiyokenBonusArms(
            PlayerModel<?> playerModel,
            PoseStack poseStack,
            VertexConsumer vertexConsumer,
            int packedLight,
            int packedOverlay
    ) {
        Client.renderChouShiyokenBonusArms(
                playerModel, poseStack, vertexConsumer, packedLight, packedOverlay
        );
    }


    @SuppressWarnings("unchecked")
    private static void applyDMZAnimations(PlayerModel<?> playerModel) {
        Client.applyDMZAnimationsToPlayerModel((PlayerModel<AbstractClientPlayer>) playerModel);
    }

    private static void hideVanillaCuboids(PlayerModel<?> playerModel) {
        Map<ModelPart, ModelPartState> previousStates = new IdentityHashMap<>();
        Minecraft minecraft = Minecraft.getInstance();
        boolean showHeadForScreen = isScreenShowingPlayerHead(minecraft);
        boolean hideFirstPersonHead = Client.isActivePlayerFirstPerson()
                && !showHeadForScreen;
        for (ModelPart part : new ModelPart[]{
                playerModel.head, playerModel.hat, playerModel.body,
                playerModel.rightArm, playerModel.leftArm,
                playerModel.rightLeg, playerModel.leftLeg,
                playerModel.jacket, playerModel.rightSleeve, playerModel.leftSleeve,
                playerModel.rightPants, playerModel.leftPants
        }) {
            previousStates.put(part, new ModelPartState(part.skipDraw, part.visible));
            part.skipDraw = true;
        }
        if (hideFirstPersonHead) {
            playerModel.head.visible = false;
            playerModel.hat.visible = false;
        } else if (showHeadForScreen) {
            playerModel.head.visible = true;
            playerModel.hat.visible = true;
        }
        VANILLA_CUBOID_STATES.get().push(previousStates);
    }

    private static void showHeadForScreen(PlayerModel<?> playerModel) {
        Map<ModelPart, ModelPartState> previousStates = new IdentityHashMap<>();
        for (ModelPart part : new ModelPart[]{playerModel.head, playerModel.hat}) {
            previousStates.put(part, new ModelPartState(part.skipDraw, part.visible));
            part.visible = true;
        }
        VANILLA_CUBOID_STATES.get().push(previousStates);
    }

    private static boolean isScreenShowingPlayerHead(Minecraft minecraft) {
        return minecraft.screen != null && !(minecraft.screen instanceof ChatScreen);
    }

    private static void restoreVanillaCuboids() {
        Deque<Map<ModelPart, ModelPartState>> states = VANILLA_CUBOID_STATES.get();
        if (states.isEmpty()) {
            return;
        }
        for (Map.Entry<ModelPart, ModelPartState> entry : states.pop().entrySet()) {
            entry.getKey().skipDraw = entry.getValue().skipDraw();
            entry.getKey().visible = entry.getValue().visible();
        }
        if (states.isEmpty()) {
            VANILLA_CUBOID_STATES.remove();
        }
    }
}