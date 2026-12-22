package com.dmzcpmcompat.dmzcpm;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class EquipmentLogic {
    private static final Map<CacheKey, Optional<Expression>> CACHE = new ConcurrentHashMap<>();

    private EquipmentLogic() {
    }

    public static boolean isValid(String expression) {
        return compile(expression, normalizeSlotIdentifiers(CuriosApi.getSlots().keySet())).isPresent();
    }

    static boolean isValidForCuriosSlots(String expression, Set<String> curiosSlotIdentifiers) {
        return compile(expression, normalizeSlotIdentifiers(curiosSlotIdentifiers)).isPresent();
    }

    static boolean isValidForSync(String expression) {
        return compile(expression, null).isPresent();
    }

    static boolean isValidForRuntime(String expression) {
        return compileForRuntime(expression).isPresent();
    }

    public static boolean matches(String expression, LivingEntity entity) {
        if (entity == null) {
            return false;
        }
        return compileForRuntime(expression).map(rule -> rule.test(entity)).orElse(false);
    }

    private static Optional<Expression> compileForRuntime(String expression) {
        return compile(expression, null);
    }

    private static Optional<Expression> compile(String expression, Set<String> registeredCuriosSlots) {
        if (expression == null || expression.isBlank() || expression.length() > 512) {
            return Optional.empty();
        }
        CacheKey key = new CacheKey(expression,
                registeredCuriosSlots == null ? null : Set.copyOf(registeredCuriosSlots));
        return CACHE.computeIfAbsent(key, cacheKey -> {
            try {
                Parser parser = new Parser(cacheKey.expression(), cacheKey.registeredCuriosSlots());
                Expression parsed = parser.parse();
                return Optional.of(parsed);
            } catch (IllegalArgumentException exception) {
                return Optional.empty();
            }
        });
    }

    private static Set<String> normalizeSlotIdentifiers(Set<String> curiosSlotIdentifiers) {
        if (curiosSlotIdentifiers == null || curiosSlotIdentifiers.isEmpty()) {
            return Set.of();
        }
        Set<String> normalized = new HashSet<>();
        for (String identifier : curiosSlotIdentifiers) {
            if (identifier != null) {
                normalized.add(identifier.toLowerCase(Locale.ROOT));
            }
        }
        return Set.copyOf(normalized);
    }

    private static boolean matchesStack(ItemStack stack, ItemMatcher matcher) {
        return !stack.isEmpty() && matcher.matches(stack);
    }

    @FunctionalInterface
    private interface Expression {
        boolean test(LivingEntity entity);
    }

    private static final class Parser {
        private final String input;
        private final Set<String> registeredCuriosSlots;
        private int cursor;

        private Parser(String input, Set<String> registeredCuriosSlots) {
            this.input = input;
            this.registeredCuriosSlots = registeredCuriosSlots;
        }

        private Expression parse() {
            Expression expression = parseOr();
            skipWhitespace();
            if (cursor != input.length()) {
                throw error();
            }
            return expression;
        }

        private Expression parseOr() {
            Expression left = parseAnd();
            while (true) {
                if (consumeWord("or") || consume("||")) {
                    Expression previous = left;
                    Expression right = parseAnd();
                    left = entity -> previous.test(entity) || right.test(entity);
                } else {
                    return left;
                }
            }
        }

        private Expression parseAnd() {
            Expression left = parseNot();
            while (true) {
                if (consumeWord("and") || consume("&&")) {
                    Expression previous = left;
                    Expression right = parseNot();
                    left = entity -> previous.test(entity) && right.test(entity);
                } else {
                    return left;
                }
            }
        }

        private Expression parseNot() {
            if (consume("!")) {
                Expression expression = parseNot();
                return entity -> !expression.test(entity);
            }
            return parsePrimary();
        }

        private Expression parsePrimary() {
            if (consume("(")) {
                Expression expression = parseOr();
                if (!consume(")")) {
                    throw error();
                }
                return expression;
            }

            String slotName = readAtom();
            SlotMatcher slotMatcher = parseSlot(slotName);
            if (slotMatcher == null || !consume("==")) {
                throw error();
            }

            String itemName = readAtom();
            ItemMatcher matcher = parseItem(itemName);
            return entity -> slotMatcher.matches(entity, matcher);
        }

        private String readAtom() {
            skipWhitespace();
            int start = cursor;
            while (cursor < input.length()) {
                char character = input.charAt(cursor);
                if (Character.isWhitespace(character) || character == '(' || character == ')' ||
                        character == '=' || character == '&' || character == '|' || character == '!') {
                    break;
                }
                cursor++;
            }
            if (start == cursor) {
                throw error();
            }
            return input.substring(start, cursor);
        }

        private SlotMatcher parseSlot(String slotName) {
            String normalized = slotName.toLowerCase(Locale.ROOT);
            try {
                int index = Integer.parseInt(normalized);
                for (EquipmentSlot slot : EquipmentSlot.values()) {
                    if (slot.getFilterFlag() == index) {
                        return equipmentSlotMatcher(slot);
                    }
                }
                return null;
            } catch (NumberFormatException ignored) {
            }

            EquipmentSlot equipmentSlot = switch (normalized) {
                case "weapon.mainhand" -> EquipmentSlot.MAINHAND;
                case "weapon.offhand" -> EquipmentSlot.OFFHAND;
                case "armor.head" -> EquipmentSlot.HEAD;
                case "armor.chest" -> EquipmentSlot.CHEST;
                case "armor.legs" -> EquipmentSlot.LEGS;
                case "armor.feet" -> EquipmentSlot.FEET;
                default -> null;
            };
            if (equipmentSlot != null) {
                return equipmentSlotMatcher(equipmentSlot);
            }

            if (!normalized.matches("[a-z0-9_.:-]+")) {
                return null;
            }
            if (registeredCuriosSlots != null && !registeredCuriosSlots.contains(normalized)) {
                return null;
            }
            return (entity, matcher) -> CuriosApi.getCuriosInventory(entity)
                    .map(handler -> handler.getStacksHandler(normalized).map(stacks -> {
                        for (int index = 0; index < stacks.getStacks().getSlots(); index++) {
                            if (matchesStack(stacks.getStacks().getStackInSlot(index), matcher)) {
                                return true;
                            }
                        }
                        return false;
                    }).orElse(false))
                    .orElse(false);
        }

        private SlotMatcher equipmentSlotMatcher(EquipmentSlot slot) {
            return (entity, matcher) -> matchesStack(entity.getItemBySlot(slot), matcher);
        }

        private ItemMatcher parseItem(String itemName) {
            if (itemName.equals("*")) {
                return stack -> !stack.isEmpty();
            }
            boolean tag = itemName.startsWith("#");
            String value = tag ? itemName.substring(1) : itemName;
            ResourceLocation id = ResourceLocation.tryParse(value);
            if (id == null) {
                throw error();
            }
            if (tag) {
                return stack -> stack.is(TagKey.create(Registries.ITEM, id));
            }
            return stack -> id.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }

        private boolean consumeWord(String word) {
            skipWhitespace();
            if (!input.regionMatches(true, cursor, word, 0, word.length())) {
                return false;
            }
            int end = cursor + word.length();
            if (end < input.length()) {
                char next = input.charAt(end);
                if (!Character.isWhitespace(next) && next != '(' && next != ')') {
                    return false;
                }
            }
            cursor = end;
            return true;
        }

        private boolean consume(String value) {
            skipWhitespace();
            if (!input.startsWith(value, cursor)) {
                return false;
            }
            cursor += value.length();
            return true;
        }

        private void skipWhitespace() {
            while (cursor < input.length() && Character.isWhitespace(input.charAt(cursor))) {
                cursor++;
            }
        }

        private IllegalArgumentException error() {
            return new IllegalArgumentException("Invalid equipment logic at position " + cursor);
        }
    }

    @FunctionalInterface
    private interface ItemMatcher {
        boolean matches(ItemStack stack);
    }

    @FunctionalInterface
    private interface SlotMatcher {
        boolean matches(LivingEntity entity, ItemMatcher matcher);
    }

    private record CacheKey(String expression, Set<String> registeredCuriosSlots) {
    }
}