package com.dmzcpmcompat.dmzcpm;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

final class EquipmentLogicAutocomplete {
    private static final List<String> VANILLA_SLOT_SUGGESTIONS = List.of(
            "weapon.mainhand", "weapon.offhand",
            "armor.head", "armor.chest", "armor.legs", "armor.feet"
    );

    private EquipmentLogicAutocomplete() {
    }

    static Context contextBefore(String expression) {
        Position position = Position.EXPECT_OPERAND;
        int parenthesisDepth = 0;
        int cursor = 0;
        while (cursor < expression.length()) {
            char character = expression.charAt(cursor);
            if (Character.isWhitespace(character)) {
                cursor++;
                continue;
            }
            if (character == '(') {
                if (position == Position.EXPECT_OPERAND) {
                    parenthesisDepth++;
                }
                cursor++;
                continue;
            }
            if (character == ')') {
                if (position == Position.EXPECT_OPERATOR && parenthesisDepth > 0) {
                    parenthesisDepth--;
                }
                cursor++;
                continue;
            }
            if (character == '=') {
                if (position == Position.EXPECT_EQUALS) {
                    position = Position.EXPECT_ITEM;
                }
                cursor++;
                if (cursor < expression.length() && expression.charAt(cursor) == '=') {
                    cursor++;
                }
                continue;
            }
            if (character == '!') {
                cursor++;
                continue;
            }
            if (character == '&' || character == '|') {
                char operator = character;
                cursor++;
                if (cursor < expression.length() && expression.charAt(cursor) == operator) {
                    cursor++;
                }
                if (position == Position.EXPECT_OPERATOR) {
                    position = Position.EXPECT_OPERAND;
                }
                continue;
            }

            int tokenStart = cursor;
            while (cursor < expression.length() && !isDelimiter(expression.charAt(cursor))) {
                cursor++;
            }
            String token = expression.substring(tokenStart, cursor).toLowerCase(Locale.ROOT);
            switch (position) {
                case EXPECT_OPERAND -> position = Position.EXPECT_EQUALS;
                case EXPECT_EQUALS -> position = Position.EXPECT_ITEM;
                case EXPECT_ITEM -> position = Position.EXPECT_OPERATOR;
                case EXPECT_OPERATOR -> {
                    if (token.equals("and") || token.equals("or")) {
                        position = Position.EXPECT_OPERAND;
                    }
                }
            }
        }
        return new Context(position, parenthesisDepth);
    }

    static List<String> suggestions(Context context, List<String> slotSuggestions) {
        return switch (context.position()) {
            case EXPECT_OPERAND -> {
                List<String> suggestions = new ArrayList<>(slotSuggestions.size() + 2);
                suggestions.add("(");
                suggestions.add("!");
                suggestions.addAll(slotSuggestions);
                yield List.copyOf(suggestions);
            }
            case EXPECT_EQUALS -> List.of("==");
            case EXPECT_ITEM -> List.of();
            case EXPECT_OPERATOR -> context.parenthesisDepth() > 0
                    ? List.of(")", "&&", "||") : List.of("&&", "||");
        };
    }

    static List<String> slotSuggestions(Iterable<String> curiosSlotIdentifiers) {
        TreeSet<String> suggestions = new TreeSet<>(VANILLA_SLOT_SUGGESTIONS);
        for (String identifier : curiosSlotIdentifiers) {
            if (identifier != null && !identifier.isBlank()) {
                suggestions.add(identifier);
            }
        }
        return List.copyOf(suggestions);
    }

    private static boolean isDelimiter(char character) {
        return Character.isWhitespace(character) || character == '(' || character == ')' || character == '=' ||
                character == '&' || character == '|' || character == '!';
    }

    enum Position {
        EXPECT_OPERAND,
        EXPECT_EQUALS,
        EXPECT_ITEM,
        EXPECT_OPERATOR
    }

    record Context(Position position, int parenthesisDepth) {
    }
}