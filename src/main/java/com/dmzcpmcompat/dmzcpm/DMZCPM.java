package com.dmzcpmcompat.dmzcpm;

import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

@Mod(DMZCPM.MODID)
public class DMZCPM {
    public static final String MODID = "dmzcpm";

    public DMZCPM() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, Config.SPEC);
        OffsetSync.register();
    }
}