package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Client;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "getRenderer", at = @At("HEAD"), cancellable = true)
    private <T extends Entity> void dmzcpm$useVanillaPlayerRendererForInspector(
            T entity,
            CallbackInfoReturnable<EntityRenderer<? super T>> cir
    ) {
        if (!Client.isCPMInspectorPreview() || !(entity instanceof AbstractClientPlayer player)) {
            return;
        }

        EntityRenderer<? extends Player> renderer = Minecraft.getInstance().getEntityRenderDispatcher()
                .getSkinMap().get(player.getModelName());
        if (renderer instanceof PlayerRenderer) {
            cir.setReturnValue((EntityRenderer<? super T>) renderer);
        }
    }
}