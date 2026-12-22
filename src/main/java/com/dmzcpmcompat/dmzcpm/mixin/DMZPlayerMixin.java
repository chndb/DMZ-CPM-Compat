package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dmzcpmcompat.dmzcpm.GeoRendererFallback;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.GeoRenderer;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = GeoEntityRenderer.class, remap = false)
public abstract class DMZPlayerMixin implements GeoRendererFallback {
    @Redirect(
            method = "actuallyRender",
            at = @At(
                    value = "INVOKE",
                    target = "Lsoftware/bernie/geckolib/renderer/GeoRenderer;actuallyRender(" +
                            "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                            "Lsoftware/bernie/geckolib/core/animatable/GeoAnimatable;" +
                            "Lsoftware/bernie/geckolib/cache/object/BakedGeoModel;" +
                            "Lnet/minecraft/client/renderer/RenderType;" +
                            "Lnet/minecraft/client/renderer/MultiBufferSource;" +
                            "Lcom/mojang/blaze3d/vertex/VertexConsumer;" +
                            "ZFIIFFFF)V"
            )
    )
    private void renderCPMInsteadOfDMZ(
            GeoRenderer<GeoAnimatable> geoRenderer,
            PoseStack poseStack,
            GeoAnimatable animatable,
            BakedGeoModel model,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            float red, float green, float blue, float alpha
    ) {
        if (animatable instanceof AbstractClientPlayer player && !isReRender && !Client.isCPMRenderActive()) {
            if (Client.renderAnimatedCPMBody(
                    player, model, partialTick, poseStack, bufferSource, packedLight)) {
                Client.suppressDuplicatePlayerLayers(player);
                Client.setSuppressDMZBaseGeometry(true, player);
                renderDefaultGeckoGeometry(
                        poseStack, animatable, model, renderType, bufferSource, buffer,
                        isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha
                );
                return;
            }
        }
        renderDefaultGeckoGeometry(
                poseStack, animatable, model, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha
        );
    }

    @Redirect(
            method = "renderRecursively",
            at = @At(
                    value = "INVOKE",
                    target = "Lsoftware/bernie/geckolib/renderer/GeoEntityRenderer;renderCubesOfBone(" +
                            "Lcom/mojang/blaze3d/vertex/PoseStack;" +
                            "Lsoftware/bernie/geckolib/cache/object/GeoBone;" +
                            "Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V"
            )
    )
    private void suppressDMZBaseCubesDuringCPMReplacement(
            GeoEntityRenderer<?> renderer,
            PoseStack poseStack,
            GeoBone bone,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        if (Client.shouldRenderArcosianFifthFormShoulderBlades(renderer, bone)) {
            renderArcosianFifthFormShoulderBlades(
                    renderer, poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha
            );
            return;
        }

        if (Client.shouldRenderArcosianFifthFormArmDecoration(bone)) {
            renderArcosianFifthFormArmDecoration(
                    renderer, poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha
            );
            return;
        }

        boolean anchored = Client.pushCPMAccessoryAnchor(poseStack, renderer, bone);
        try {
            if (!Client.shouldSuppressDMZBaseGeometry(renderer, bone)) {
                renderer.renderCubesOfBone(
                        poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha
                );
            }
        } finally {
            if (anchored) {
                Client.popCPMAccessoryAnchor(poseStack);
            }
        }
    }

    private static void renderArcosianFifthFormShoulderBlades(
            GeoEntityRenderer<?> renderer,
            PoseStack poseStack,
            GeoBone bone,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        List<GeoCube> cubes = bone.getCubes();
        if (cubes.size() < 5) {
            return;
        }

        List<GeoCube> originalCubes = new ArrayList<>(cubes);
        List<GeoCube> shoulderBlades = List.of(originalCubes.get(3), originalCubes.get(4));
        try {
            cubes.clear();
            cubes.addAll(shoulderBlades);
            renderer.renderCubesOfBone(
                    poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha
            );
        } finally {
            cubes.clear();
            cubes.addAll(originalCubes);
        }
    }

    private static void renderArcosianFifthFormArmDecoration(
            GeoEntityRenderer<?> renderer,
            PoseStack poseStack,
            GeoBone bone,
            VertexConsumer buffer,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        List<GeoCube> cubes = bone.getCubes();
        if (cubes.size() != 4) {
            return;
        }

        boolean offset = Client.pushArcosianFifthFormArmBladeOffset(poseStack, bone);
        List<GeoCube> originalCubes = new ArrayList<>(cubes);
        List<GeoCube> decorations = List.of(originalCubes.get(3));
        try {
            cubes.clear();
            cubes.addAll(decorations);
            renderer.renderCubesOfBone(
                    poseStack, bone, buffer, packedLight, packedOverlay, red, green, blue, alpha
            );
        } finally {
            cubes.clear();
            cubes.addAll(originalCubes);
            if (offset) {
                Client.popCPMAccessoryAnchor(poseStack);
            }
        }
    }

    private void renderDefaultGeckoGeometry(
            PoseStack poseStack,
            GeoAnimatable animatable,
            BakedGeoModel model,
            RenderType renderType,
            MultiBufferSource bufferSource,
            VertexConsumer buffer,
            boolean isReRender,
            float partialTick,
            int packedLight,
            int packedOverlay,
            float red,
            float green,
            float blue,
            float alpha
    ) {
        ((GeoRendererFallback) this).renderWithGeckoLibDefault(
                poseStack, animatable, model, renderType, bufferSource, buffer,
                isReRender, partialTick, packedLight, packedOverlay, red, green, blue, alpha
        );
    }
}