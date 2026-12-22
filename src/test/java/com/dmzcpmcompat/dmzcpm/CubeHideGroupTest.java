package com.dmzcpmcompat.dmzcpm;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CubeHideGroupTest {
    @Test
    void acceptsSlotIdsTagsAndNestedBooleanExpressions() {
        assertTrue(EquipmentLogic.isValid(
                "armor.head==minecraft:iron_helmet and (armor.chest==#forge:ores or !weapon.offhand==minecraft:dirt)"
        ));
        assertTrue(EquipmentLogic.isValidForSync("ring==minecraft:dirt"));
        assertTrue(EquipmentLogic.isValid("4==minecraft:iron_helmet || 5==#forge:ores"));
        assertTrue(EquipmentLogic.isValid("4==minecraft:iron_helmet && 5==#forge:ores"));
        assertTrue(EquipmentLogic.isValid("0==* and 1==* and 2==* and 3==*"));
        assertTrue(EquipmentLogic.isValid(
                "weapon.mainhand==* and weapon.offhand==* and armor.head==* and armor.chest==* " +
                        "and armor.legs==* and armor.feet==*"
        ));
    }

    @Test
    void rejectsMalformedExpressionsAndUnknownSlots() {
        assertFalse(EquipmentLogic.isValid("armor.head==minecraft:iron_helmet and (armor.chest==#forge:ores"));
        assertFalse(EquipmentLogic.isValid("armor.head=minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid("mod:head==minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid("head==minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid("invalid slot==*"));
        assertFalse(EquipmentLogic.isValid("helmet==minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid("minecraft:head==minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid("chestplate==minecraft:iron_chestplate"));
        assertFalse(EquipmentLogic.isValid("all==minecraft:dirt"));
        assertFalse(EquipmentLogic.isValid("6==minecraft:dirt"));
        assertFalse(EquipmentLogic.isValid("armor.head=="));
        assertFalse(EquipmentLogic.isValid("not armor.head==minecraft:iron_helmet"));
        assertFalse(EquipmentLogic.isValid(""));
    }

    @Test
    void autocompleteContextTracksValidOperatorsAndParentheses() {
        assertEquals(EquipmentLogicAutocomplete.Position.EXPECT_OPERAND,
                EquipmentLogicAutocomplete.contextBefore("! (").position());
        assertEquals(1, EquipmentLogicAutocomplete.contextBefore("! (").parenthesisDepth());
        assertEquals(EquipmentLogicAutocomplete.Position.EXPECT_EQUALS,
                EquipmentLogicAutocomplete.contextBefore("armor.chest ").position());
        assertEquals(EquipmentLogicAutocomplete.Position.EXPECT_ITEM,
                EquipmentLogicAutocomplete.contextBefore("armor.chest==").position());
        assertEquals(List.of("=="), EquipmentLogicAutocomplete.suggestions(
                EquipmentLogicAutocomplete.contextBefore("armor.chest "), List.of()));
        assertEquals(EquipmentLogicAutocomplete.Position.EXPECT_OPERATOR,
                EquipmentLogicAutocomplete.contextBefore("(armor.chest==* )").position());
        assertEquals(0, EquipmentLogicAutocomplete.contextBefore("(armor.chest==* )").parenthesisDepth());
        assertEquals(EquipmentLogicAutocomplete.Position.EXPECT_OPERAND,
                EquipmentLogicAutocomplete.contextBefore("armor.chest==* and ").position());
    }

    @Test
    void autocompleteSuggestsGroupingAndSymbolicOperatorsAtExpressionBoundaries() {
        assertEquals(List.of("(", "!", "weapon.mainhand"),
                EquipmentLogicAutocomplete.suggestions(
                        EquipmentLogicAutocomplete.contextBefore(""), List.of("weapon.mainhand")));
        assertEquals(List.of(")", "&&", "||"),
                EquipmentLogicAutocomplete.suggestions(
                        EquipmentLogicAutocomplete.contextBefore("(armor.chest==*"), List.of()));
        assertEquals(List.of("&&", "||"),
                EquipmentLogicAutocomplete.suggestions(
                        EquipmentLogicAutocomplete.contextBefore("armor.chest==*"), List.of()));
    }

    @Test
    void autocompleteListsCuriosSlotsProvidedForTheCurrentPlayer() {
        assertEquals(List.of(
                        "armor.chest", "armor.feet", "armor.head", "armor.legs",
                        "head_tech", "ring", "weapon.mainhand", "weapon.offhand"
                ), EquipmentLogicAutocomplete.slotSuggestions(List.of("ring", "head_tech", "ring")));
    }

    @Test
    void groupValidationUsesTheCurrentPlayersCuriosSlots() {
        CubeHideGroup group = new CubeHideGroup("Player slot", "head_tech==*", List.of(14));

        assertTrue(CubeHideGroup.isValidListForCuriosSlots(List.of(group), Set.of("head_tech")));
        assertFalse(CubeHideGroup.isValidListForCuriosSlots(List.of(group), Set.of("ring")));
        assertTrue(EquipmentLogic.isValidForCuriosSlots("head_tech==*", Set.of("head_tech")));
    }

    @Test
    void groupJsonRoundTripsAndPreservesSignedIds() {
        CubeHideGroup group = new CubeHideGroup(
                "Armor set", "armor.head==minecraft:iron_helmet", List.of(14, -3, 39)
        );
        CubeHideGroup curiosGroup = new CubeHideGroup(
                "Curio set", "armor.chest==*||head_tech==*", List.of(14)
        );

        assertEquals(group, CubeHideGroup.fromJson(group.toJson()));
        assertEquals(group, CubeHideGroup.fromJson(group.toJsonObject()));
        assertTrue(CubeHideGroup.isValidJson(group.toJson()));
        assertTrue(EquipmentLogic.isValidForSync(curiosGroup.logic()));
        assertTrue(EquipmentLogic.isValidForRuntime(curiosGroup.logic()));
        assertEquals(curiosGroup, CubeHideGroup.fromSyncJson(curiosGroup.toJsonObject()));
        assertEquals(curiosGroup, CubeHideGroup.fromSyncJson(curiosGroup.toJson()));
        assertTrue(CubeHideGroup.isValidSyncList(List.of(curiosGroup)));
    }

    @Test
    void savedGroupJsonLeavesEqualsReadable() {
        CubeHideGroup group = new CubeHideGroup(
                "Armor set", "armor.chest==minecraft:iron_chestplate", List.of(14)
        );

        String json = Config.serializeGroups(List.of(group));

        assertTrue(json.contains("armor.chest==minecraft:iron_chestplate"));
        assertFalse(json.contains("\\u003d"));
    }

    @Test
    void cubeIdInputRequiresUniqueCommaSeparatedIntegers() {
        assertEquals(List.of(14, -3, 39), CubeHideGroup.parseCubeIds("14, -3, 39"));
        assertThrows(IllegalArgumentException.class, () -> CubeHideGroup.parseCubeIds("14, nope"));
        assertThrows(IllegalArgumentException.class, () -> CubeHideGroup.parseCubeIds("14, 14"));
    }
}