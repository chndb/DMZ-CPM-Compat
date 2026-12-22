package com.dmzcpmcompat.dmzcpm;

import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DMZCPM.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE, value = Dist.CLIENT)
public final class OffsetConfigScreenEvents {
    private OffsetConfigScreenEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        while (ClientKeyMappings.OPEN_OFFSET_CONFIG.consumeClick()) {
            if (minecraft.player != null && minecraft.level != null && minecraft.screen == null) {
                minecraft.setScreen(new OffsetConfigScreen(null));
            }
        }
    }
}