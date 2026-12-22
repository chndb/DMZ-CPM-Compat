package com.dmzcpmcompat.dmzcpm.mixin;

import com.mojang.authlib.GameProfile;
import com.tom.cpm.client.ClientBase;
import com.tom.cpm.shared.model.RenderManager;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ClientBase.class, remap = false)
public interface CPMClientAccessor {
    @Accessor("manager")
    RenderManager<GameProfile, Player, Model, MultiBufferSource> dmzcpm$getManager();
}