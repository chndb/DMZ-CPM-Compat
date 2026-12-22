package com.dmzcpmcompat.dmzcpm;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public record CubeHideGroup(String name, String logic, List<Integer> cubeIds) {
    private static final int MAX_GROUPS = 128;
    private static final int MAX_CUBE_IDS = 512;

    public CubeHideGroup {
        if (name == null || logic == null || cubeIds == null) {
            throw new IllegalArgumentException("Group fields cannot be null.");
        }
        cubeIds = List.copyOf(cubeIds);
    }

    public boolean shouldHide(LivingEntity entity, int cubeId) {
        return cubeIds.contains(cubeId) && EquipmentLogic.matches(logic, entity);
    }

    public String toJson() {
        return toJsonObject().toString();
    }

    public JsonObject toJsonObject() {
        JsonObject object = new JsonObject();
        object.addProperty("name", name);
        object.addProperty("logic", logic);
        JsonArray ids = new JsonArray();
        cubeIds.forEach(ids::add);
        object.add("cubeIds", ids);
        return object;
    }

    public static CubeHideGroup fromJson(String json) {
        return fromJson(JsonParser.parseString(json));
    }

    public static CubeHideGroup fromJson(JsonElement element) {
        return fromJson(element, false);
    }

    static CubeHideGroup fromSyncJson(String json) {
        return fromSyncJson(JsonParser.parseString(json));
    }

    static CubeHideGroup fromSyncJson(JsonElement element) {
        return fromJson(element, true);
    }

    private static CubeHideGroup fromJson(JsonElement element, boolean allowUnregisteredCuriosSlots) {
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("A group must be a JSON object.");
        }
        JsonObject object = element.getAsJsonObject();
        if (!object.has("name") || !object.get("name").isJsonPrimitive() ||
                !object.getAsJsonPrimitive("name").isString() ||
                !object.has("logic") || !object.get("logic").isJsonPrimitive() ||
                !object.getAsJsonPrimitive("logic").isString() ||
                !object.has("cubeIds") || !object.get("cubeIds").isJsonArray()) {
            throw new IllegalArgumentException("A group needs name, logic, and cubeIds fields.");
        }

        List<Integer> ids = new ArrayList<>();
        JsonArray jsonIds = object.getAsJsonArray("cubeIds");
        if (jsonIds.size() > MAX_CUBE_IDS) {
            throw new IllegalArgumentException("Too many cube IDs in group.");
        }
        for (JsonElement id : jsonIds) {
            if (!id.isJsonPrimitive() || !id.getAsJsonPrimitive().isNumber()) {
                throw new IllegalArgumentException("Cube IDs must be integers.");
            }
            try {
                ids.add(id.getAsJsonPrimitive().getAsBigDecimal().intValueExact());
            } catch (NumberFormatException | ArithmeticException exception) {
                throw new IllegalArgumentException("Cube IDs must be integers.", exception);
            }
        }

        CubeHideGroup group = new CubeHideGroup(
                object.get("name").getAsString(), object.get("logic").getAsString(), ids
        );
        if (!isValid(group, allowUnregisteredCuriosSlots, null)) {
            throw new IllegalArgumentException("Invalid cube hide group.");
        }
        return group;
    }

    public static boolean isValidJson(Object value) {
        if (!(value instanceof String json)) {
            return false;
        }
        try {
            fromJson(json);
            return true;
        } catch (RuntimeException exception) {
            return false;
        }
    }

    public static boolean isValidList(List<CubeHideGroup> groups) {
        return isValidList(groups, false, null);
    }

    static boolean isValidListForCuriosSlots(List<CubeHideGroup> groups, Set<String> curiosSlotIdentifiers) {
        return isValidList(groups, false, curiosSlotIdentifiers);
    }

    static boolean isValidSyncList(List<CubeHideGroup> groups) {
        return isValidList(groups, true, null);
    }

    private static boolean isValidList(List<CubeHideGroup> groups, boolean allowUnregisteredCuriosSlots,
                                       Set<String> curiosSlotIdentifiers) {
        if (groups == null || groups.size() > MAX_GROUPS) {
            return false;
        }
        Set<String> names = new HashSet<>();
        for (CubeHideGroup group : groups) {
            if (!isValid(group, allowUnregisteredCuriosSlots, curiosSlotIdentifiers) ||
                    !names.add(group.name().toLowerCase(Locale.ROOT))) {
                return false;
            }
        }
        return true;
    }

    public static List<Integer> parseCubeIds(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Enter at least one cube ID.");
        }
        String[] parts = value.split(",", -1);
        if (parts.length > MAX_CUBE_IDS) {
            throw new IllegalArgumentException("Too many cube IDs.");
        }
        List<Integer> ids = new ArrayList<>(parts.length);
        Set<Integer> uniqueIds = new HashSet<>();
        for (String part : parts) {
            try {
                int id = Integer.parseInt(part.trim());
                if (!uniqueIds.add(id)) {
                    throw new IllegalArgumentException("Cube IDs must not be repeated.");
                }
                ids.add(id);
            } catch (NumberFormatException exception) {
                throw new IllegalArgumentException("Cube IDs must be comma-separated integers.", exception);
            }
        }
        return ids;
    }

    public static String formatCubeIds(List<Integer> ids) {
        return String.join(", ", ids.stream().map(String::valueOf).toList());
    }

    private static boolean isValid(CubeHideGroup group, boolean allowUnregisteredCuriosSlots,
                                   Set<String> curiosSlotIdentifiers) {
        if (group == null) {
            return false;
        }
        boolean validLogic = allowUnregisteredCuriosSlots
                ? EquipmentLogic.isValidForSync(group.logic())
                : curiosSlotIdentifiers == null
                ? EquipmentLogic.isValid(group.logic())
                : EquipmentLogic.isValidForCuriosSlots(group.logic(), curiosSlotIdentifiers);
        if (group.name().isBlank() || group.name().length() > 48 ||
                group.logic().length() > 512 ||
                !validLogic ||
                group.cubeIds().isEmpty() || group.cubeIds().size() > MAX_CUBE_IDS) {
            return false;
        }
        return new HashSet<>(group.cubeIds()).size() == group.cubeIds().size();
    }
}