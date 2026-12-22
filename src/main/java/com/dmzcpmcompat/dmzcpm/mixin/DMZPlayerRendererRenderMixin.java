package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import com.dmzcpmcompat.dmzcpm.OffsetSync;
import com.dragonminez.client.render.DMZPlayerRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DMZPlayerRenderer.class, remap = false)
public abstract class DMZPlayerRendererRenderMixin {
    private static final ResourceLocation CARDBOARD_HELMET = ResourceLocation.tryParse("create:cardboard_helmet");
    private static final ResourceLocation CARDBOARD_CHESTPLATE = ResourceLocation.tryParse("create:cardboard_chestplate");
    private static final ResourceLocation CARDBOARD_LEGGINGS = ResourceLocation.tryParse("create:cardboard_leggings");
    private static final ResourceLocation CARDBOARD_BOOTS = ResourceLocation.tryParse("create:cardboard_boots");

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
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

        if (!isWearingSneakingCardboardSet(player)) {
            return;
        }

        if (!(Minecraft.getInstance().getEntityRenderDispatcher().getSkinMap()
                .get(player.getModelName()) instanceof PlayerRenderer renderer)) {
            return;
        }

        RenderPlayerEvent.Pre event = new RenderPlayerEvent.Pre(
                player, renderer, partialTick, poseStack, bufferSource, packedLight
        );
        MinecraftForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            Client.clearCPMHeadTransform();
            Client.endDMZPlayerRender();
            OffsetSync.endRenderingPlayer();
            ci.cancel();
        }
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

    private static boolean isWearingSneakingCardboardSet(AbstractClientPlayer player) {
        return player.isCrouching()
                && !player.isFallFlying()
                && hasItemInSlot(player, EquipmentSlot.HEAD, CARDBOARD_HELMET)
                && hasItemInSlot(player, EquipmentSlot.CHEST, CARDBOARD_CHESTPLATE)
                && hasItemInSlot(player, EquipmentSlot.LEGS, CARDBOARD_LEGGINGS)
                && hasItemInSlot(player, EquipmentSlot.FEET, CARDBOARD_BOOTS);
    }

    private static boolean hasItemInSlot(
            AbstractClientPlayer player,
            EquipmentSlot slot,
            ResourceLocation itemId
    ) {
        ItemStack stack = player.getItemBySlot(slot);
        return itemId.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }
}