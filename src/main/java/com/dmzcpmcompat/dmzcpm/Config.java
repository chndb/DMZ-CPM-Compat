package com.dmzcpmcompat.dmzcpm;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> CPM_FIRST_PERSON_ITEMS = BUILDER
            .comment("Namespaced item IDs rendered with CPM's first-person hands instead of DragonMineZ's animated first person.",
                    "Example: minecraft:filled_map or map_atlases:atlas")
            .defineListAllowEmpty("cpmFirstPersonItems",
                    List.of("minecraft:filled_map", "map_atlases:atlas"),
                    Config::isValidItemId);

    public static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    public static boolean isCPMFirstPersonItem(ItemStack stack) {
        if (stack.isEmpty()) {
            return false;
        }

        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return itemId != null && CPM_FIRST_PERSON_ITEMS.get().contains(itemId.toString());
    }

    private static boolean isValidItemId(Object value) {
        return value instanceof String itemId
                && itemId.contains(":")
                && ResourceLocation.tryParse(itemId) != null;
    }
}