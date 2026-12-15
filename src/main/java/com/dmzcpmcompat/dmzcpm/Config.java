package com.dmzcpmcompat.dmzcpm;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> CPM_FIRST_PERSON_ITEMS = BUILDER
            .comment("Namespaced item IDs rendered with CPM's first-person hands instead of DragonMineZ's animated first person.",
                    "Default: minecraft:filled_map, map_atlases:atlas.")
            .defineListAllowEmpty("cpmFirstPersonItems",
                    List.of("minecraft:filled_map", "map_atlases:atlas"),
                    Config::isValidItemId);

    static {
        BUILDER.comment("Offsets are in model pixels on the vertical, front/back, or left/right axis.",
                        "Positive and negative values move in opposite directions. Valid range: -128 to 128.")
                .push("offsets");
    }

    public static final ForgeConfigSpec.ConfigValue<Double> BODY_ACCESSORY_HEIGHT_DROP_PIXELS =
            defineOffset("bodyAccessoryVertical", 2.0D, "Overall offsets",
                    "Moves waist-anchored accessories vertically relative to the body.");
    public static final ForgeConfigSpec.ConfigValue<Double> HEAD_ACCESSORY_OFFSET_PIXELS =
            defineOffset("headAccessoryVertical", 25.0D,
                    "Adjusts the vertical placement of head accessories for all races.");

    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_HEAD_TECH_DROP_PIXELS =
            defineOffset("HeadTechVertical", 25.0D, "Gear offsets (Curios)",
                    "Adjusts the vertical placement of DMZ head tech.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_WEIGHT_OUT_PIXELS =
            defineOffset("weightLeftRight", 7.0D,
                    "Offsets DMZ weights sideways from their limb anchors.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_WEIGHT_BACK_PIXELS =
            defineOffset("weightFrontBack", 2.0D,
                    "Offsets DMZ weights toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_EXTRA_OUT_PIXELS =
            defineOffset("weightArmLeftRight", -2.0D,
                    "Adds a sideways adjustment to arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_EXTRA_BACK_PIXELS =
            defineOffset("weightArmFrontBack", -2.0D,
                    "Adds a front/back adjustment to arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightArmVertical", -22.0D,
                    "Sets the vertical position of arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_INSET_PIXELS =
            defineOffset("weightLegLeftRight", 4.0D,
                    "Offsets leg weights sideways toward or away from the body.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_EXTRA_FORWARD_PIXELS =
            defineOffset("weightLegFrontBack", 2.0D,
                    "Adds a front/back adjustment to leg weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightLegVertical", 5.0D,
                    "Sets the vertical position of leg weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_BODY_WEIGHT_FORWARD_PIXELS =
            defineOffset("weightBodyFrontBack", 2.0D,
                    "Moves body weights toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_BODY_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightBodyVertical", 24.0D,
                    "Sets the vertical position of body weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_WEIGHT_CAPE_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightCapeVertical", 2.0D,
                    "Adjusts the vertical position of the weights cape.");

    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA3_INSET_PIXELS =
            defineOffset("arcosianFifthFormLeftHornLeftRight", 16.0D, "Arcosian offsets",
                    "Moves the left crown piece (when facing self) toward or away from the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA3_RAISE_PIXELS =
            defineOffset("arcosianFifthFormLeftHornVertical", 5.0D,
                    "Adjusts the vertical position of the left crown piece (when facing self).");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA4_INSET_PIXELS =
            defineOffset("arcosianFifthFormRightHornLeftRight", 21.0D,
                    "Moves the right crown piece (when facing self) toward or away from the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA4_RAISE_PIXELS =
            defineOffset("arcosianFifthFormRightHornVertical", 8.0D,
                    "Adjusts the vertical position of the right crown piece (when facing self).");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_ARM_SPIKE_RAISE_PIXELS =
            defineOffset("arcosianFifthFormArmSpikeVertical", -21.0D,
                    "Adjusts the vertical position of fifth-form arm spikes.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_ARM_SPIKE_INSET_PIXELS =
            defineOffset("arcosianFifthFormArmSpikeLeftRight", 6.0D,
                    "Moves fifth-form arm spikes sideways relative to the arms.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_METAL_CORE_CABLE_FORWARD_PIXELS =
            defineOffset("arcosianMetalCoreCableFrontBack", 1.0D,
                    "Offsets Metal Core cables toward the front or back.");

    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_CROSS_CENTER_PIXELS =
            defineOffset("bioAndroidXenoMaxCrownBranchCrossCenterLeftRight", 9.0D,
                    "Bio-Android offsets", "Moves Xeno Max crown branches across the centerline.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_OUTSET_PIXELS =
            defineOffset("bioAndroidXenoMaxCrownBranchOutsetLeftRight", 1.0D,
                    "Offsets the bone6 crown branch sideways.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_RAISE_PIXELS =
            defineOffset("bioAndroidXenoMaxCrownBranchVertical", 5.0D,
                    "Adjusts the vertical position of Xeno Max crown branches.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_ADDITIONAL_DROP_PIXELS =
            defineOffset("bioAndroidXenoMaxCrownBranchAdditionalVertical", 1.0D,
                    "Adds a vertical adjustment to bones 6 and 7.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_BONE7_EXTRA_DROP_PIXELS =
            defineOffset("bioAndroidXenoMaxCrownBranchBone7ExtraVertical", 1.0D,
                    "Adds a vertical adjustment to bone7.");

    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_DROP_PIXELS =
            defineOffset("chouShiyokenBonusArmVertical", 5.0D, "Human offsets",
                    "Adjusts the vertical position of Chou Shiyoken bonus arms.");
    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS =
            defineOffset("chouShiyokenBonusArmLeftRight", 30.0D,
                    "Moves Chou Shiyoken bonus arms sideways.");
    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_FORWARD_PIXELS =
            defineOffset("chouShiyokenBonusArmFrontBack", 17.0D,
                    "Moves Chou Shiyoken bonus arms toward the front or back.");

    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_ARM_SPIKE_INSET_PIXELS =
            defineOffset("glindTrueFormArmSpikeLeftRight", -2.0D, "Glind offsets",
                    "Moves true-form arm spikes sideways relative to the arms.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_ARM_SPIKE_BACK_PIXELS =
            defineOffset("glindTrueFormArmSpikeFrontBack", 0.0D,
                    "Offsets true-form arm spikes toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_BACK_PIXELS =
            defineOffset("glindTrueFormHornFrontBack", 30.0D,
                    "Moves true-form horns toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_FORWARD_PIXELS =
            defineOffset("glindTrueFormHornExtraFrontBack", 8.0D,
                    "Adds a front/back adjustment to true-form horns.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_RAISE_PIXELS =
            defineOffset("glindTrueFormHornVertical", 4.0D,
                    "Adjusts the vertical position of true-form horns.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_INSET_PIXELS =
            defineOffset("glindTrueFormHornLeftRight", 14.0D,
                    "Moves true-form horns sideways toward or away from the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_INSET_PIXELS =
            defineOffset("glindTrueFormHornNegativeXExtraLeftRight", 6.0D,
                    "Adds a sideways adjustment to the negative-X horn.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_RAISE_PIXELS =
            defineOffset("glindTrueFormHornNegativeXExtraVertical", 4.0D,
                    "Adds a vertical adjustment to the negative-X horn.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_BACK_PIXELS =
            defineOffset("glindTrueFormHornPositiveXExtraFrontBack", 6.0D,
                    "Adds a front/back adjustment to the positive-X horn.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_RAISE_PIXELS =
            defineOffset("glindTrueFormHornPositiveXExtraVertical", 4.0D,
                    "Adds a vertical adjustment to the positive-X horn.");

    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_SUPER_DEMON_CROWN_BACK_PIXELS =
            defineOffset("majinSuperDemonCrownFrontBack", 16.0D, "Majin offsets",
                    "Moves the Super Demon crown toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_SUPER_DEMON_CROWN_RAISE_PIXELS =
            defineOffset("majinSuperDemonCrownVertical", 3.0D,
                    "Adjusts the vertical position of the Super Demon crown.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_GIANT_INNOCENCE_DEMON_TAIL_FORWARD_PIXELS =
            defineOffset("majinGiantInnocenceDemonTailFrontBack", 4.0D,
                    "Moves the Giant Innocence Demon tail toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_GIANT_INNOCENCE_DEMON_TAIL_RAISE_PIXELS =
            defineOffset("majinGiantInnocenceDemonTailVertical", 6.0D,
                    "Adjusts the vertical position of the Giant Innocence Demon tail.");

    public static final List<ForgeConfigSpec.ConfigValue<Double>> OFFSET_VALUES = List.of(
            BODY_ACCESSORY_HEIGHT_DROP_PIXELS,
            HEAD_ACCESSORY_OFFSET_PIXELS,
            DMZ_HEAD_TECH_DROP_PIXELS,
            DMZ_WEIGHT_OUT_PIXELS,
            DMZ_WEIGHT_BACK_PIXELS,
            DMZ_ARM_WEIGHT_EXTRA_OUT_PIXELS,
            DMZ_ARM_WEIGHT_EXTRA_BACK_PIXELS,
            DMZ_ARM_WEIGHT_VERTICAL_OFFSET_PIXELS,
            DMZ_LEG_WEIGHT_INSET_PIXELS,
            DMZ_LEG_WEIGHT_EXTRA_FORWARD_PIXELS,
            DMZ_LEG_WEIGHT_VERTICAL_OFFSET_PIXELS,
            DMZ_BODY_WEIGHT_FORWARD_PIXELS,
            DMZ_BODY_WEIGHT_VERTICAL_OFFSET_PIXELS,
            DMZ_WEIGHT_CAPE_VERTICAL_OFFSET_PIXELS,
            ARCOSIAN_FIFTH_FORM_CABEZA3_INSET_PIXELS,
            ARCOSIAN_FIFTH_FORM_CABEZA3_RAISE_PIXELS,
            ARCOSIAN_FIFTH_FORM_CABEZA4_INSET_PIXELS,
            ARCOSIAN_FIFTH_FORM_CABEZA4_RAISE_PIXELS,
            ARCOSIAN_FIFTH_FORM_ARM_SPIKE_RAISE_PIXELS,
            ARCOSIAN_FIFTH_FORM_ARM_SPIKE_INSET_PIXELS,
            ARCOSIAN_METAL_CORE_CABLE_FORWARD_PIXELS,
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_CROSS_CENTER_PIXELS,
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_OUTSET_PIXELS,
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_RAISE_PIXELS,
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_ADDITIONAL_DROP_PIXELS,
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_BONE7_EXTRA_DROP_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_DROP_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_FORWARD_PIXELS,
            GLIND_TRUE_FORM_ARM_SPIKE_INSET_PIXELS,
            GLIND_TRUE_FORM_ARM_SPIKE_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_FORWARD_PIXELS,
            GLIND_TRUE_FORM_HORN_RAISE_PIXELS,
            GLIND_TRUE_FORM_HORN_INSET_PIXELS,
            GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_INSET_PIXELS,
            GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_RAISE_PIXELS,
            GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_RAISE_PIXELS,
            MAJIN_SUPER_DEMON_CROWN_BACK_PIXELS,
            MAJIN_SUPER_DEMON_CROWN_RAISE_PIXELS,
            MAJIN_GIANT_INNOCENCE_DEMON_TAIL_FORWARD_PIXELS,
            MAJIN_GIANT_INNOCENCE_DEMON_TAIL_RAISE_PIXELS
    );
    private static final Map<ForgeConfigSpec.ConfigValue<Double>, Integer> OFFSET_INDICES = new IdentityHashMap<>();

    static {
        for (int i = 0; i < OFFSET_VALUES.size(); i++) {
            OFFSET_INDICES.put(OFFSET_VALUES.get(i), i);
        }
        BUILDER.pop();
    }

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

    public static float getOffset(ForgeConfigSpec.ConfigValue<Double> offset) {
        Integer index = OFFSET_INDICES.get(offset);
        double localValue = offset.get();
        return index == null ? (float) localValue : (float) OffsetSync.getOffset(index, localValue);
    }

    public static double[] snapshotOffsets() {
        double[] offsets = new double[OFFSET_VALUES.size()];
        for (int i = 0; i < offsets.length; i++) {
            offsets[i] = OFFSET_VALUES.get(i).get();
        }
        return offsets;
    }

    private static boolean isValidItemId(Object value) {
        return value instanceof String itemId
                && itemId.contains(":")
                && ResourceLocation.tryParse(itemId) != null;
    }

    private static ForgeConfigSpec.ConfigValue<Double> defineOffset(
            String name,
            double defaultValue,
            String description
    ) {
        return BUILDER.comment(description, "Default: " + defaultValue + ".")
                .define(name, defaultValue, value -> value instanceof Double offset
                        && offset >= -128.0D && offset <= 128.0D);
    }

    private static ForgeConfigSpec.ConfigValue<Double> defineOffset(
            String name,
            double defaultValue,
            String section,
            String description
    ) {
        return BUILDER.comment("", "", section, description, "Default: " + defaultValue + ".")
                .define(name, defaultValue, value -> value instanceof Double offset
                        && offset >= -128.0D && offset <= 128.0D);
    }
}