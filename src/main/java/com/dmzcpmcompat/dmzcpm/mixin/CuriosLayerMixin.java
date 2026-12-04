package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;
import top.theillusivec4.curios.client.render.CuriosLayer;

@Mixin(value = CuriosLayer.class, remap = false)
public abstract class CuriosLayerMixin {
    @Inject(method = "render", at = @At("HEAD"), cancellable = true, remap = false)
    private void dmzcpm$skipDuplicateCuriosPass(
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            LivingEntity entity,
            float limbSwing,
            float limbSwingAmount,
            float partialTick,
            float ageInTicks,
            float netHeadYaw,
            float headPitch,
            CallbackInfo ci
    ) {
        if (Client.shouldSkipDuplicatePlayerLayerRender(entity)) {
            ci.cancel();
        }
    }

    @Redirect(
            method = "lambda$render$0",
            at = @At(
                    value = "INVOKE",
                    target = "Ltop/theillusivec4/curios/api/client/ICurioRenderer;render(" +
                            "Lnet/minecraft/world/item/ItemStack;" +
                            "Ltop/theillusivec4/curios/api/SlotContext;" +
                            "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                            "Lnet/minecraft/client/renderer/entity/RenderLayerParent;" +
                            "Lnet/minecraft/client/renderer/MultiBufferSource;" +
                            "IFFFFFF)V"
            )
    )
    private <T extends LivingEntity, M extends EntityModel<T>> void renderCurioWithCPMCompatibility(
            ICurioRenderer renderer,
            ItemStack stack,
            SlotContext slotContext,
            PoseStack poseStack,
            RenderLayerParent<T, M> renderLayerParent,
            MultiBufferSource bufferSource,
            int packedLight,
            float limbSwing,
            float limbSwingAmount,
            float partialTicks,
            float ageInTicks,
            float netHeadYaw,
            float headPitch
    ) {
        if (Client.shouldSkipDuplicatePlayerLayerRender()) {
            return;
        }

        boolean flipCurio = Client.isCPMRenderActive();
        Client.beginCurioRender();
        if (flipCurio) {
            poseStack.pushPose();
        }
        try {
            if (flipCurio) {
                poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
            }
            renderer.render(
                    stack, slotContext, poseStack, renderLayerParent, bufferSource, packedLight,
                    limbSwing, limbSwingAmount, partialTicks, ageInTicks, netHeadYaw, headPitch
            );
        } finally {
            if (flipCurio) {
                poseStack.popPose();
            }
            Client.endCurioRender();
        }
    }

}