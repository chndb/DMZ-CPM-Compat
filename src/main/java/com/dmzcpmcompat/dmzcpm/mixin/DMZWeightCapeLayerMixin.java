package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dmzcpmcompat.dmzcpm.Config;
import com.dragonminez.client.render.layer.DMZWeightCapeLayer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.layer.ItemArmorGeoLayer;

@Mixin(value = ItemArmorGeoLayer.class, remap = false)
public abstract class DMZWeightCapeLayerMixin<T extends LivingEntity & GeoAnimatable> {
    @Inject(
            method = "renderForBone",
            at = @At("HEAD")
    )
    private void dmzcpm$offsetCape(PoseStack poseStack, T entity, GeoBone bone, RenderType renderType,
            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
            int packedLight, int packedOverlay,
            CallbackInfo ci
    ) {
        if (dmzcpm$shouldOffsetCape(entity)) {
            poseStack.pushPose();
            poseStack.translate(0.0, Config.getOffset(Config.DMZ_WEIGHT_CAPE_VERTICAL_OFFSET_PIXELS) / 16.0, 0.0);
        }
    }

    @Inject(
            method = "renderForBone",
            at = @At("RETURN")
    )
    private void dmzcpm$restoreCapePose(PoseStack poseStack, T entity, GeoBone bone, RenderType renderType,
            MultiBufferSource bufferSource, VertexConsumer buffer, float partialTick,
            int packedLight, int packedOverlay,
            CallbackInfo ci
    ) {
        if (dmzcpm$shouldOffsetCape(entity)) {
            poseStack.popPose();
        }
    }

    private boolean dmzcpm$shouldOffsetCape(T entity) {
        return (Object) this instanceof DMZWeightCapeLayer<?>
                && entity instanceof AbstractClientPlayer player
                && Client.isCPMBodyReplacementActive(player);
    }
}