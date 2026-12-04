package com.dmzcpmcompat.dmzcpm.mixin;

import com.dmzcpmcompat.dmzcpm.Config;
import com.dragonminez.client.render.firstperson.dto.FirstPersonManager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = FirstPersonManager.class, remap = false)
public abstract class DMZFirstPersonManagerMixin {
    @Inject(method = "shouldRenderFirstPerson(Lnet/minecraft/world/entity/player/Player;)Z", at = @At("RETURN"), cancellable = true)
    private static void dmzcpm$useCPMForConfiguredItems(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (player != null && (Config.isCPMFirstPersonItem(player.getMainHandItem())
                || Config.isCPMFirstPersonItem(player.getOffhandItem()))) {
            cir.setReturnValue(false);
        }
    }
}