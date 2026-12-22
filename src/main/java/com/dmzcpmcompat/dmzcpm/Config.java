package com.dmzcpmcompat.dmzcpm;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final Logger LOGGER = LoggerFactory.getLogger(Config.class);
    private static final Gson JSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    private static final String GROUPS_FILE_NAME = "dmzcpm_groups.json";
    private static final Map<ForgeConfigSpec.ConfigValue<Double>, OffsetMetadata> OFFSET_METADATA = new IdentityHashMap<>();
    private static volatile double[] OFFSET_PREVIEW;
    private static volatile List<CubeHideGroup> groupCache;
    private static volatile boolean groupsLoaded;
    private static String currentOffsetSection = "Offsets";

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
            defineOffset("weightLimbInward", 7.0D,
                    "Offsets DMZ weights inward.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_WEIGHT_BACK_PIXELS =
            defineOffset("weightLimbForward", 2.0D,
                    "Offsets DMZ weights toward the front.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_EXTRA_OUT_PIXELS =
            defineOffset("weightArmInward", -2.0D,
                    "Extra inward adjustment for arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_EXTRA_BACK_PIXELS =
            defineOffset("weightArmForward", -2.0D,
                    "Extra forward adjustment for arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_ARM_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightArmVertical", -22.0D,
                    "Sets the vertical position of arm weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_INSET_PIXELS =
            defineOffset("weightLegInward", 4.0D,
                    "Extra inward adjustment for leg weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_EXTRA_FORWARD_PIXELS =
            defineOffset("weightLegForward", 2.0D,
                    "Extra forward adjustment for leg weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_LEG_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightLegVertical", 5.0D,
                    "Sets the vertical position of leg weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_BODY_WEIGHT_FORWARD_PIXELS =
            defineOffset("weightBodyForward", 2.0D,
                    "Moves body weights toward the front or back.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_BODY_WEIGHT_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightBodyVertical", 24.0D,
                    "Sets the vertical position of body weights.");
    public static final ForgeConfigSpec.ConfigValue<Double> DMZ_WEIGHT_CAPE_VERTICAL_OFFSET_PIXELS =
            defineOffset("weightCapeVertical", 2.0D,
                    "Adjusts the vertical position of the weights cape.");

    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA3_INSET_PIXELS =
            defineOffset("fifthFormLeftCrownInward", 16.0D, "Arcosian offsets",
                    "Moves the left crown piece (when facing self) toward the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA3_RAISE_PIXELS =
            defineOffset("fifthFormLeftCrownVertical", 5.0D,
                    "Moves the left crown piece (when facing self) vertically");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA4_INSET_PIXELS =
            defineOffset("fifthFormRightCrownInward", 21.0D,
                    "Moves the right crown piece (when facing self) toward the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_CABEZA4_RAISE_PIXELS =
            defineOffset("fifthFormRightCrownVertical", 8.0D,
                    "Moves the right crown piece (when facing self) vertically.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_ARM_SPIKE_RAISE_PIXELS =
            defineOffset("fifthFormArmSpikeVertical", -21.0D,
                    "Adjusts the vertical position of fifth-form arm spikes.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_FIFTH_FORM_ARM_SPIKE_INSET_PIXELS =
            defineOffset("fifthFormArmSpikeInward", 6.0D,
                    "Moves the fifth-form arm spikes toward the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> ARCOSIAN_METAL_CORE_CABLE_FORWARD_PIXELS =
            defineOffset("metalCoreCableForward", 1.0D,
                    "Adjusts the Metal Core cables toward the front.");

    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_CROSS_CENTER_PIXELS =
            defineOffset("xenoMaxCrownInward", 9.0D,
                    "Bio-Android offsets", "Moves Xeno Max crown branches inward.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_OUTSET_PIXELS =
            defineOffset("xenoMaxLeftCrownInward", 1.0D,
                    "Moves the left crown piece (when facing self) toward the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_RAISE_PIXELS =
            defineOffset("xenoMaxCrownVertical", 4.0D,
                    "Adjusts the vertical position of Xeno Max crown branches.");
    public static final ForgeConfigSpec.ConfigValue<Double> BIO_ANDROID_XENO_MAX_CROWN_BRANCH_BONE7_EXTRA_DROP_PIXELS =
            defineOffset("xenoMaxCrownRightVertical", -1.0D,
                    "Moves the right crown piece (when facing self) upward");

    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_DROP_PIXELS =
            defineOffset("chouShiyokenArmVertical", 5.0D, "Human offsets",
                    "Adjusts the vertical position of Chou Shiyoken extra arms.");
    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS =
            defineOffset("chouShiyokenArmInward", 30.0D,
                    "Moves Chou Shiyoken extra arms inward.");
    public static final ForgeConfigSpec.ConfigValue<Double> CHOU_SHIYOKEN_BONUS_ARM_FORWARD_PIXELS =
            defineOffset("chouShiyokenArmForward", 17.0D,
                    "Moves Chou Shiyoken extra arms forward");

    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_ARM_SPIKE_INSET_PIXELS =
            defineOffset("trueFormArmSpikeInward", 2.0D, "Glind offsets",
                    "Moves true-form arm spikes inward.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_ARM_SPIKE_BACK_PIXELS =
            defineOffset("trueFormArmSpikeForward", 0.0D,
                    "Offsets true-form arm spikes forward.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_BACK_PIXELS =
            defineOffset("trueFormHornForward", -22.0D,
                    "Moves true-form horns forward.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_RAISE_PIXELS =
            defineOffset("trueFormHornVertical", 4.0D,
                    "Adjusts the vertical position of true-form horns.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_INSET_PIXELS =
            defineOffset("trueFormHornInward", 14.0D,
                    "Moves true-form horns inward.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_INSET_PIXELS =
            defineOffset("trueFormHornLeftInward", 6.0D,
                    "Moves the left horn (when facing self) toward the center.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_RAISE_PIXELS =
            defineOffset("trueFormHornLeftVertical", 4.0D,
                    "Moves the left horn (when facing self) vertically.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_BACK_PIXELS =
            defineOffset("trueFormHornRightForward", -6.0D,
                    "Moves the left horn (when facing self) forward.");
    public static final ForgeConfigSpec.ConfigValue<Double> GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_RAISE_PIXELS =
            defineOffset("trueFormHornRightVertical", 4.0D,
                    "Moves the left horn (when facing self) vertically.");

    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_GIANT_INNOCENCE_DEMON_TAIL_FORWARD_PIXELS =
            defineOffset("giantInnocenceDemonTailForward", 4.0D,  "Majin offsets",
                    "Moves the Giant Innocence Demon tail forward.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_GIANT_INNOCENCE_DEMON_TAIL_RAISE_PIXELS =
            defineOffset("giantInnocenceDemonTailVertical", 6.0D,
                    "Adjusts the vertical position of the Giant Innocence Demon tail.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_SUPER_DEMON_CROWN_BACK_PIXELS =
            defineOffset("superDemonCrownForward", -16.0D,
                    "Moves the Super Demon crown forward.");
    public static final ForgeConfigSpec.ConfigValue<Double> MAJIN_SUPER_DEMON_CROWN_RAISE_PIXELS =
            defineOffset("superDemonCrownVertical", 3.0D,
                    "Adjusts the vertical position of the Super Demon crown.");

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
            BIO_ANDROID_XENO_MAX_CROWN_BRANCH_BONE7_EXTRA_DROP_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_DROP_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_INSET_PIXELS,
            CHOU_SHIYOKEN_BONUS_ARM_FORWARD_PIXELS,
            GLIND_TRUE_FORM_ARM_SPIKE_INSET_PIXELS,
            GLIND_TRUE_FORM_ARM_SPIKE_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_RAISE_PIXELS,
            GLIND_TRUE_FORM_HORN_INSET_PIXELS,
            GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_INSET_PIXELS,
            GLIND_TRUE_FORM_HORN_NEGATIVE_X_EXTRA_RAISE_PIXELS,
            GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_BACK_PIXELS,
            GLIND_TRUE_FORM_HORN_POSITIVE_X_EXTRA_RAISE_PIXELS,
            MAJIN_GIANT_INNOCENCE_DEMON_TAIL_FORWARD_PIXELS,
            MAJIN_GIANT_INNOCENCE_DEMON_TAIL_RAISE_PIXELS,
            MAJIN_SUPER_DEMON_CROWN_BACK_PIXELS,
            MAJIN_SUPER_DEMON_CROWN_RAISE_PIXELS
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
        return index == null ? (float) localValue
                : (float) OffsetSync.getOffset(index, localValue, getOffsetPreview(index, localValue));
    }

    public static void beginOffsetPreview() {
        OFFSET_PREVIEW = snapshotOffsets();
    }

    public static double getOffsetPreview(int index) {
        double[] preview = OFFSET_PREVIEW;
        return preview == null ? OFFSET_VALUES.get(index).get() : preview[index];
    }

    public static double getOffsetPreview(int index, double fallback) {
        double[] preview = OFFSET_PREVIEW;
        return preview == null ? fallback : preview[index];
    }

    public static void setOffsetPreview(int index, double value) {
        if (index < 0 || index >= OFFSET_VALUES.size()) {
            throw new IndexOutOfBoundsException("Invalid offset index: " + index);
        }
        if (!Double.isFinite(value) || value < -128.0D || value > 128.0D) {
            throw new IllegalArgumentException("Offset must be between -128 and 128 pixels.");
        }

        double[] preview = OFFSET_PREVIEW;
        if (preview == null) {
            return;
        }
        double[] updatedPreview = preview.clone();
        updatedPreview[index] = value;
        OFFSET_PREVIEW = updatedPreview;
    }

    public static void clearOffsetPreview() {
        OFFSET_PREVIEW = null;
    }

    public static double[] snapshotOffsets() {
        double[] offsets = new double[OFFSET_VALUES.size()];
        for (int i = 0; i < offsets.length; i++) {
            offsets[i] = OFFSET_VALUES.get(i).get();
        }
        return offsets;
    }

    public static OffsetMetadata getOffsetMetadata(int index) {
        return OFFSET_METADATA.get(OFFSET_VALUES.get(index));
    }

    public static void setOffset(int index, double value) {
        if (index < 0 || index >= OFFSET_VALUES.size()) {
            throw new IndexOutOfBoundsException("Invalid offset index: " + index);
        }
        if (!Double.isFinite(value) || value < -128.0D || value > 128.0D) {
            throw new IllegalArgumentException("Offset must be between -128 and 128 pixels.");
        }

        OFFSET_VALUES.get(index).set(value);
        SPEC.save();
    }

    public static void setOffsets(double[] offsets) {
        if (offsets.length != OFFSET_VALUES.size()) {
            throw new IllegalArgumentException("Expected " + OFFSET_VALUES.size() + " offsets.");
        }
        for (double offset : offsets) {
            if (!Double.isFinite(offset) || offset < -128.0D || offset > 128.0D) {
                throw new IllegalArgumentException("Offsets must be between -128 and 128 pixels.");
            }
        }

        for (int index = 0; index < offsets.length; index++) {
            OFFSET_VALUES.get(index).set(offsets[index]);
        }
        SPEC.save();
    }

    public static List<CubeHideGroup> getGroups() {
        if (groupsLoaded) {
            return groupCache;
        }
        synchronized (Config.class) {
            if (groupsLoaded) {
                return groupCache;
            }
            Path file = getGroupsFile();
            try {
                List<CubeHideGroup> groups;
                if (Files.exists(file)) {
                    groups = readGroups(file);
                } else {
                    groups = List.of();
                    writeGroups(file, groups);
                }
                groupCache = List.copyOf(groups);
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Unable to load cube hide groups from {}", file, exception);
                groupCache = List.of();
            }
            groupsLoaded = true;
            return groupCache;
        }
    }

    public static void setGroups(List<CubeHideGroup> groups) {
        setGroups(groups, null);
    }

    static void setGroups(List<CubeHideGroup> groups, Set<String> curiosSlotIdentifiers) {
        boolean valid = curiosSlotIdentifiers == null
                ? CubeHideGroup.isValidList(groups)
                : CubeHideGroup.isValidListForCuriosSlots(groups, curiosSlotIdentifiers);
        if (!valid) {
            throw new IllegalArgumentException("Invalid cube hide groups.");
        }
        List<CubeHideGroup> savedGroups = List.copyOf(groups);
        Path file = getGroupsFile();
        try {
            writeGroups(file, savedGroups);
        } catch (IOException exception) {
            LOGGER.error("Unable to save cube hide groups to {}", file, exception);
            throw new IllegalStateException("Unable to save cube hide groups.", exception);
        }
        synchronized (Config.class) {
            groupCache = savedGroups;
            groupsLoaded = true;
        }
    }

    private static Path getGroupsFile() {
        return FMLPaths.CONFIGDIR.get().resolve(GROUPS_FILE_NAME);
    }

    private static List<CubeHideGroup> readGroups(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            JsonElement root = JsonParser.parseReader(reader);
            if (!root.isJsonObject() || !root.getAsJsonObject().has("groups") ||
                    !root.getAsJsonObject().get("groups").isJsonArray()) {
                throw new IllegalArgumentException("The groups JSON file must contain a groups array.");
            }
            JsonArray jsonGroups = root.getAsJsonObject().getAsJsonArray("groups");
            List<CubeHideGroup> groups = new ArrayList<>(jsonGroups.size());
            for (JsonElement element : jsonGroups) {
                groups.add(CubeHideGroup.fromSyncJson(element));
            }
            if (!CubeHideGroup.isValidSyncList(groups)) {
                throw new IllegalArgumentException("The groups JSON file contains invalid or duplicate groups.");
            }
            return List.copyOf(groups);
        }
    }

    private static void writeGroups(Path file, List<CubeHideGroup> groups) throws IOException {
        Files.createDirectories(file.getParent());
        String json = serializeGroups(groups);

        Path temporaryFile = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(temporaryFile)) {
                writer.write(json);
            }
            try {
                Files.move(temporaryFile, file, StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(temporaryFile, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(temporaryFile);
        }
    }

    static String serializeGroups(List<CubeHideGroup> groups) {
        JsonObject root = new JsonObject();
        JsonArray jsonGroups = new JsonArray();
        groups.forEach(group -> jsonGroups.add(group.toJsonObject()));
        root.add("groups", jsonGroups);
        return JSON.toJson(root);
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
        ForgeConfigSpec.ConfigValue<Double> value = BUILDER.comment(description, "Default: " + defaultValue + ".")
                .define(name, defaultValue, candidate -> candidate instanceof Double offset
                        && offset >= -128.0D && offset <= 128.0D);
        OFFSET_METADATA.put(value, new OffsetMetadata(currentOffsetSection, description, defaultValue));
        return value;
    }

    private static ForgeConfigSpec.ConfigValue<Double> defineOffset(
            String name,
            double defaultValue,
            String section,
            String description
    ) {
        currentOffsetSection = section;
        ForgeConfigSpec.ConfigValue<Double> value = BUILDER.comment("", "", section, description, "Default: " + defaultValue + ".")
                .define(name, defaultValue, candidate -> candidate instanceof Double offset
                        && offset >= -128.0D && offset <= 128.0D);
        OFFSET_METADATA.put(value, new OffsetMetadata(section, description, defaultValue));
        return value;
    }

    public record OffsetMetadata(String section, String description, double defaultValue) {
    }
}