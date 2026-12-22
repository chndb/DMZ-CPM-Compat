package com.dmzcpmcompat.dmzcpm;

import com.dmzcpmcompat.dmzcpm.mixin.CPMClientAccessor;
import com.dmzcpmcompat.dmzcpm.mixin.PlayerRendererLayersAccessor;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.tom.cpm.client.CustomPlayerModelsClient;
import com.tom.cpm.shared.definition.ModelDefinition;
import com.tom.cpm.shared.definition.ModelDefinitionLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.joml.Quaternionf;
import top.theillusivec4.curios.api.CuriosApi;

import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public final class CubeIdInspectorScreen extends Screen {
    private static final float PREVIEW_SCALE = 78.0F;
    private static final int PICK_PASSES = (Integer.SIZE + 6) / 7;
    private static final ByteBuffer PICK_PIXEL = BufferUtils.createByteBuffer(4);
    private static final int SUGGESTION_ROW_HEIGHT = 12;
    private static final int MAX_VISIBLE_SUGGESTIONS = 8;

    private final Screen parent;
    private boolean hasModel;
    private int rotationDegrees;
    private TextureTarget pickingTarget;
    private AbstractClientPlayer lastPickPlayer;
    private ModelDefinition lastPickDefinition;
    private int lastPickMouseX = Integer.MIN_VALUE;
    private int lastPickMouseY = Integer.MIN_VALUE;
    private int lastPickRotation = Integer.MIN_VALUE;
    private Set<Integer> lastPickGroupCubeIds = Set.of();
    private boolean lastPickHidesGroupCubes;
    private CubeHit lastPickResult;
    private boolean hasPickCache;
    private final List<GroupDraft> groupDrafts = new ArrayList<>();
    private int selectedGroupIndex = -1;
    private boolean groupDraftsLoaded;
    private boolean loadingGroupFields;
    private boolean groupSaveError;
    private String groupSaveStatus = "";
    private CubeHit currentHoveredCube;
    private int currentHoveredMouseX = Integer.MIN_VALUE;
    private int currentHoveredMouseY = Integer.MIN_VALUE;
    private EditBox groupNameField;
    private EditBox groupLogicField;
    private EditBox groupCubeIdsField;
    private Button previousGroupButton;
    private Button nextGroupButton;
    private Button deleteGroupButton;
    private Button groupCubeModeButton;
    private boolean hideGroupCubes;
    private List<String> logicSuggestions = List.of();
    private List<String> itemIdSuggestions;
    private List<String> itemTagSuggestions;
    private int selectedSuggestionIndex;
    private int suggestionScrollOffset;
    private int suggestionStart;
    private int suggestionEnd;
    private int suggestionLeft;
    private int suggestionWidth;
    private int suggestionTop;
    private int suggestionVisibleRows;

    public CubeIdInspectorScreen(Screen parent) {
        super(Component.translatable("screen.dmzcpm.cube_id_inspector"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int previewLeft = 18;
        int previewRight = width * 2 / 3 - 10;
        int sliderWidth = Math.max(80, previewRight - previewLeft - 20);
        int sliderLeft = previewLeft + (previewRight - previewLeft - sliderWidth) / 2;
        addRenderableWidget(new RotationSlider(sliderLeft, height - 51, sliderWidth, 20,
                rotationDegrees / 360.0 + 0.5));
        initGroupEditor();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);

        int previewLeft = 18;
        int previewTop = 42;
        int previewRight = width * 2 / 3 - 10;
        int previewBottom = height - 30;
        int previewCenterX = (previewLeft + previewRight) / 2;
        int previewAnchorY = previewBottom - 24;
        graphics.fill(previewLeft, previewTop, previewRight, previewBottom, 0xFF20252B);

        AbstractClientPlayer player = Minecraft.getInstance().player;
        PlayerRenderer previewRenderer = getPreviewRenderer(player);
        Set<Integer> groupCubeIds = getCurrentDraftCubeIds();
        CubeHit currentHoveredCube = findHoveredCube(graphics, player, previewRenderer, mouseX, mouseY,
                previewCenterX, previewAnchorY, previewLeft, previewTop, previewRight, previewBottom,
                groupCubeIds, hideGroupCubes);
        this.currentHoveredCube = currentHoveredCube;
        currentHoveredMouseX = mouseX;
        currentHoveredMouseY = mouseY;
        if (player != null && previewRenderer != null) {
            renderCPMPreview(graphics, player, previewRenderer, previewCenterX, previewAnchorY,
                    currentHoveredCube, groupCubeIds, hideGroupCubes);
        }

        graphics.drawString(font, Component.translatable("screen.dmzcpm.cube_id_inspector.groups"),
                getEditorLeft(), 39, 0xFFE070, false);
        if (groupDrafts.isEmpty()) {
            graphics.drawCenteredString(font, Component.translatable("screen.dmzcpm.cube_id_inspector.no_groups"),
                    getEditorLeft() + getEditorWidth() / 2, 75, 0xD0D0D0);
        } else {
            graphics.drawCenteredString(font, (selectedGroupIndex + 1) + "/" + groupDrafts.size(),
                    getEditorLeft() + getEditorWidth() / 2, 75, 0xFFFFFF);
        }
        drawGroupFieldLabels(graphics);
        if (!hasModel) {
            drawWrappedText(graphics,
                    Component.translatable("screen.dmzcpm.cube_id_inspector.no_model"),
                    previewLeft + 6, previewTop + 6, previewRight - previewLeft - 12, 0xFF7777);
        }

        graphics.drawCenteredString(font,
                Component.translatable("screen.dmzcpm.cube_id_inspector.close"),
                width / 2, height - 18, 0x909090);
        super.render(graphics, mouseX, mouseY, partialTick);
        if (hasModel) {
            renderCubeIdReadout(graphics, currentHoveredCube, previewLeft, previewTop);
        }
        updateLogicSuggestions();
        updateSuggestionPopupBounds();
        graphics.flush();
        renderLogicSuggestions(graphics, mouseX, mouseY);
        graphics.flush();
    }

    private void initGroupEditor() {
        if (!groupDraftsLoaded) {
            for (CubeHideGroup group : Config.getGroups()) {
                groupDrafts.add(new GroupDraft(group.name(), group.logic(),
                        CubeHideGroup.formatCubeIds(group.cubeIds())));
            }
            selectedGroupIndex = groupDrafts.isEmpty() ? -1 : 0;
            groupDraftsLoaded = true;
        }

        int editorLeft = getEditorLeft();
        int editorWidth = getEditorWidth();
        previousGroupButton = addRenderableWidget(Button.builder(Component.literal("<"),
                        button -> selectGroup(selectedGroupIndex - 1))
                .bounds(editorLeft, 69, 34, 18).build());
        nextGroupButton = addRenderableWidget(Button.builder(Component.literal(">"),
                        button -> selectGroup(selectedGroupIndex + 1))
                .bounds(editorLeft + editorWidth - 34, 69, 34, 18).build());

        int actionWidth = Math.max(34, (editorWidth - 3) / 2);
        addRenderableWidget(Button.builder(Component.translatable("screen.dmzcpm.cube_id_inspector.new_group"),
                        button -> createGroup())
                .bounds(editorLeft, 91, actionWidth, 18).build());
        deleteGroupButton = addRenderableWidget(Button.builder(
                        Component.translatable("screen.dmzcpm.cube_id_inspector.delete_group"),
                        button -> deleteGroup())
                .bounds(editorLeft + actionWidth + 3, 91, actionWidth, 18).build());
        groupCubeModeButton = addRenderableWidget(Button.builder(getGroupCubeModeLabel(),
                        button -> toggleGroupCubeMode())
                .bounds(editorLeft, 113, editorWidth, 18).build());

        int saveY = height - 25;
        int rowSpacing = Math.min(38, Math.max(30, (height - 145) / 3));
        int idsY = saveY - rowSpacing;
        int logicY = idsY - rowSpacing;
        int nameY = logicY - rowSpacing;
        groupNameField = createGroupField(editorLeft, nameY, editorWidth,
                Component.translatable("screen.dmzcpm.cube_id_inspector.group_name"), 48);
        groupLogicField = createGroupField(editorLeft, logicY, editorWidth,
                Component.translatable("screen.dmzcpm.cube_id_inspector.group_logic"), 512);
        groupCubeIdsField = createGroupField(editorLeft, idsY, editorWidth,
                Component.translatable("screen.dmzcpm.cube_id_inspector.group_cube_ids"), 8192);

        addRenderableWidget(Button.builder(Component.translatable("screen.dmzcpm.cube_id_inspector.save_groups"),
                        button -> saveGroups())
                .bounds(editorLeft, saveY, editorWidth, 20).build());
        refreshGroupEditor();
    }

    private EditBox createGroupField(int x, int y, int fieldWidth, Component hint, int maxLength) {
        EditBox field = new EditBox(font, x, y, fieldWidth, 20, hint);
        field.setMaxLength(maxLength);
        field.setHint(hint);
        field.setResponder(value -> {
            if (!loadingGroupFields) {
                captureCurrentDraft();
                groupSaveStatus = "";
            }
        });
        return addRenderableWidget(field);
    }

    private void drawGroupFieldLabels(GuiGraphics graphics) {
        int editorLeft = getEditorLeft();
        if (selectedGroupIndex >= 0) {
            graphics.drawString(font, Component.translatable("screen.dmzcpm.cube_id_inspector.group_name"),
                    editorLeft, groupNameField.getY() - 10, 0xD0D0D0, false);
            graphics.drawString(font, Component.translatable("screen.dmzcpm.cube_id_inspector.group_logic"),
                    editorLeft, groupLogicField.getY() - 10, 0xD0D0D0, false);
            graphics.drawString(font, Component.translatable("screen.dmzcpm.cube_id_inspector.group_cube_ids"),
                    editorLeft, groupCubeIdsField.getY() - 10, 0xD0D0D0, false);
        }
        if (!groupSaveStatus.isEmpty()) {
            graphics.drawString(font, Component.translatable(groupSaveStatus), editorLeft,
                    50, groupSaveError ? 0xFF5555 : 0x77DD77, false);
        } else {
            drawWrappedText(graphics, Component.translatable("screen.dmzcpm.cube_id_inspector.group_help"),
                    editorLeft, 50, getEditorWidth(), 0xA0A0A0);
        }
    }

    private void renderCubeIdReadout(GuiGraphics graphics, CubeHit hoveredCube, int x, int y) {
        String text = hoveredCube == null ?
                Component.translatable("screen.dmzcpm.cube_id_inspector.hover_model").getString() :
                "Cube ID: " + hoveredCube.id;
        int left = x + 6;
        int top = y + 6;
        graphics.fill(left - 3, top - 2, left + font.width(text) + 3, top + 11, 0xA0000000);
        graphics.drawString(font, text, left, top, hoveredCube == null ? 0xD0D0D0 : 0xFFE070, false);
    }

    private void updateLogicSuggestions() {
        if (groupLogicField == null || !groupLogicField.isFocused() || selectedGroupIndex < 0) {
            logicSuggestions = List.of();
            selectedSuggestionIndex = 0;
            suggestionScrollOffset = 0;
            return;
        }

        String value = groupLogicField.getValue();
        int cursor = Math.max(0, Math.min(value.length(), groupLogicField.getCursorPosition()));
        suggestionStart = cursor;
        while (suggestionStart > 0 && !isSuggestionDelimiter(value.charAt(suggestionStart - 1))) {
            suggestionStart--;
        }
        suggestionEnd = cursor;
        while (suggestionEnd < value.length() && !isSuggestionDelimiter(value.charAt(suggestionEnd))) {
            suggestionEnd++;
        }

        EquipmentLogicAutocomplete.Context context =
                EquipmentLogicAutocomplete.contextBefore(value.substring(0, suggestionStart));
        String prefix = value.substring(suggestionStart, cursor);
        List<String> candidates = context.position() == EquipmentLogicAutocomplete.Position.EXPECT_ITEM
                ? getItemSuggestions(prefix)
                : EquipmentLogicAutocomplete.suggestions(context, getSlotSuggestions());
        String normalizedPrefix = prefix.toLowerCase(Locale.ROOT);
        List<String> suggestions = candidates.stream()
                .filter(suggestion -> suggestion.toLowerCase(Locale.ROOT).startsWith(normalizedPrefix))
                .toList();
        if (!suggestions.equals(logicSuggestions)) {
            logicSuggestions = suggestions;
            selectedSuggestionIndex = 0;
            suggestionScrollOffset = 0;
        }
        if (selectedSuggestionIndex >= logicSuggestions.size()) {
            selectedSuggestionIndex = 0;
        }
    }

    private List<String> getSlotSuggestions() {
        return EquipmentLogicAutocomplete.slotSuggestions(getAvailableCuriosSlotIdentifiers());
    }

    private Set<String> getAvailableCuriosSlotIdentifiers() {
        AbstractClientPlayer player = Minecraft.getInstance().player;
        Set<String> slotIdentifiers = new HashSet<>();
        for (String identifier : player == null
                ? CuriosApi.getPlayerSlots().keySet()
                : CuriosApi.getPlayerSlots(player).keySet()) {
            if (identifier != null && !identifier.isBlank()) {
                slotIdentifiers.add(identifier);
            }
        }
        return Set.copyOf(slotIdentifiers);
    }


    private List<String> getItemSuggestions(String prefix) {
        String normalizedPrefix = prefix.toLowerCase(Locale.ROOT);
        if (normalizedPrefix.isEmpty() || normalizedPrefix.equals("*")) {
            return List.of("*");
        }

        boolean tags = normalizedPrefix.startsWith("#");
        String query = tags ? normalizedPrefix.substring(1) : normalizedPrefix;
        List<String> candidates;
        if (tags) {
            if (itemTagSuggestions == null) {
                var level = Minecraft.getInstance().level;
                itemTagSuggestions = level == null ? List.of() : level.registryAccess()
                        .registryOrThrow(Registries.ITEM).getTagNames()
                        .map(tag -> "#" + tag.location()).sorted().toList();
            }
            candidates = itemTagSuggestions;
        } else {
            if (itemIdSuggestions == null) {
                itemIdSuggestions = BuiltInRegistries.ITEM.keySet().stream()
                        .map(ResourceLocation::toString).sorted().toList();
            }
            candidates = itemIdSuggestions;
        }

        return candidates.stream().filter(candidate -> {
            String id = tags ? candidate.substring(1) : candidate;
            int namespaceSeparator = id.indexOf(':');
            String path = namespaceSeparator < 0 ? id : id.substring(namespaceSeparator + 1);
            return id.startsWith(query) || (!query.contains(":") && path.startsWith(query));
        }).toList();
    }

    private static boolean isSuggestionDelimiter(char character) {
        return Character.isWhitespace(character) || character == '(' || character == ')' || character == '=' ||
                character == '!';
    }


    private void renderLogicSuggestions(GuiGraphics graphics, int mouseX, int mouseY) {
        if (logicSuggestions.isEmpty() || suggestionVisibleRows == 0) {
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 100.0F);
        try {
            int boxHeight = suggestionVisibleRows * SUGGESTION_ROW_HEIGHT + 2;
            int right = suggestionLeft + suggestionWidth;
            graphics.fill(suggestionLeft, suggestionTop, right, suggestionTop + boxHeight, 0xFF000000);
            graphics.renderOutline(suggestionLeft, suggestionTop, suggestionWidth, boxHeight, 0xFF707070);
            graphics.flush();
            for (int row = 0; row < suggestionVisibleRows; row++) {
                int index = suggestionScrollOffset + row;
                int rowY = suggestionTop + 1 + row * SUGGESTION_ROW_HEIGHT;
                if (index == selectedSuggestionIndex || mouseX >= suggestionLeft && mouseX < right &&
                        mouseY >= rowY && mouseY < rowY + SUGGESTION_ROW_HEIGHT) {
                    graphics.fill(suggestionLeft + 1, rowY, right - 1, rowY + SUGGESTION_ROW_HEIGHT,
                            0xFF404060);
                }
                String suggestion = font.plainSubstrByWidth(logicSuggestions.get(index), suggestionWidth - 12);
                graphics.drawString(font, suggestion, suggestionLeft + 4, rowY + 2, 0xFFFFFF, false);
            }
            if (logicSuggestions.size() > suggestionVisibleRows) {
                int trackTop = suggestionTop + 1;
                int trackHeight = suggestionVisibleRows * SUGGESTION_ROW_HEIGHT;
                int trackLeft = right - 3;
                int thumbHeight = Math.max(8, trackHeight * suggestionVisibleRows / logicSuggestions.size());
                int maxScroll = logicSuggestions.size() - suggestionVisibleRows;
                int thumbTop = trackTop + (trackHeight - thumbHeight) * suggestionScrollOffset / maxScroll;
                graphics.fill(trackLeft, trackTop, right - 1, trackTop + trackHeight, 0xFF252525);
                graphics.fill(trackLeft, thumbTop, right - 1, thumbTop + thumbHeight, 0xFFB0B0B0);
            }
        } finally {
            graphics.pose().popPose();
        }
    }

    private void updateSuggestionPopupBounds() {
        if (logicSuggestions.isEmpty() || groupLogicField == null || !groupLogicField.isFocused()) {
            suggestionVisibleRows = 0;
            return;
        }

        suggestionLeft = getEditorLeft();
        suggestionWidth = getEditorWidth();
        int belowTop = groupLogicField.getY() + groupLogicField.getHeight() + 2;
        int spaceBelow = Math.max(0, height - 22 - belowTop);
        int spaceAbove = Math.max(0, groupLogicField.getY() - 4);
        boolean placeBelow = spaceBelow >= SUGGESTION_ROW_HEIGHT * 2 || spaceBelow >= spaceAbove;
        int availableSpace = placeBelow ? spaceBelow : spaceAbove;
        suggestionVisibleRows = Math.min(logicSuggestions.size(), Math.min(MAX_VISIBLE_SUGGESTIONS,
                Math.max(1, availableSpace / SUGGESTION_ROW_HEIGHT)));
        int boxHeight = suggestionVisibleRows * SUGGESTION_ROW_HEIGHT + 2;
        suggestionTop = placeBelow ? belowTop : groupLogicField.getY() - boxHeight - 2;
        suggestionTop = Math.max(4, Math.min(suggestionTop, height - boxHeight - 20));

        int maxScroll = logicSuggestions.size() - suggestionVisibleRows;
        suggestionScrollOffset = Math.max(0, Math.min(suggestionScrollOffset, maxScroll));
        keepSuggestionSelectionVisible();
    }

    private void keepSuggestionSelectionVisible() {
        if (selectedSuggestionIndex < suggestionScrollOffset) {
            suggestionScrollOffset = selectedSuggestionIndex;
        } else if (selectedSuggestionIndex >= suggestionScrollOffset + suggestionVisibleRows) {
            suggestionScrollOffset = selectedSuggestionIndex - suggestionVisibleRows + 1;
        }
    }

    private void acceptLogicSuggestion() {
        if (logicSuggestions.isEmpty() || groupLogicField == null) {
            return;
        }
        String value = groupLogicField.getValue();
        String suggestion = logicSuggestions.get(selectedSuggestionIndex);
        String completion = suggestion + (suggestionEnd < value.length() &&
                Character.isWhitespace(value.charAt(suggestionEnd)) ? "" : " ");
        groupLogicField.setValue(value.substring(0, suggestionStart) + completion + value.substring(suggestionEnd));
        groupLogicField.setCursorPosition(suggestionStart + completion.length());
        groupLogicField.setFocused(true);
        updateLogicSuggestions();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        updateLogicSuggestions();
        updateSuggestionPopupBounds();
        if (button == 0 && suggestionVisibleRows > 0) {
            int rowOffset = (int) (mouseY - suggestionTop - 1) / SUGGESTION_ROW_HEIGHT;
            if (mouseX >= suggestionLeft && mouseX < suggestionLeft + suggestionWidth &&
                    mouseY >= suggestionTop + 1 && rowOffset >= 0 && rowOffset < suggestionVisibleRows) {
                selectedSuggestionIndex = suggestionScrollOffset + rowOffset;
                acceptLogicSuggestion();
                return true;
            }
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        int clickX = (int) mouseX;
        int clickY = (int) mouseY;
        if (button == GLFW.GLFW_MOUSE_BUTTON_1 && selectedGroupIndex >= 0 && currentHoveredCube != null &&
                clickX == currentHoveredMouseX && clickY == currentHoveredMouseY) {
            toggleCubeInCurrentGroup(currentHoveredCube.id);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        updateLogicSuggestions();
        updateSuggestionPopupBounds();
        if (suggestionVisibleRows > 0 && mouseX >= suggestionLeft &&
                mouseX < suggestionLeft + suggestionWidth && mouseY >= suggestionTop &&
                mouseY < suggestionTop + suggestionVisibleRows * SUGGESTION_ROW_HEIGHT + 2 &&
                logicSuggestions.size() > suggestionVisibleRows) {
            int maxScroll = logicSuggestions.size() - suggestionVisibleRows;
            suggestionScrollOffset = Math.max(0, Math.min(maxScroll,
                    suggestionScrollOffset + (delta > 0 ? -1 : 1)));
            selectedSuggestionIndex = suggestionScrollOffset;
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        updateLogicSuggestions();
        updateSuggestionPopupBounds();
        if (!logicSuggestions.isEmpty()) {
            if (keyCode == GLFW.GLFW_KEY_DOWN || keyCode == GLFW.GLFW_KEY_UP) {
                int direction = keyCode == GLFW.GLFW_KEY_DOWN ? 1 : -1;
                selectedSuggestionIndex = Math.floorMod(selectedSuggestionIndex + direction, logicSuggestions.size());
                keepSuggestionSelectionVisible();
                return true;
            }
            if (keyCode == GLFW.GLFW_KEY_TAB || keyCode == GLFW.GLFW_KEY_ENTER) {
                acceptLogicSuggestion();
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void createGroup() {
        captureCurrentDraft();
        groupDrafts.add(new GroupDraft("", "", ""));
        selectedGroupIndex = groupDrafts.size() - 1;
        groupSaveStatus = "";
        refreshGroupEditor();
    }

    private void deleteGroup() {
        captureCurrentDraft();
        if (selectedGroupIndex < 0 || selectedGroupIndex >= groupDrafts.size()) {
            return;
        }
        groupDrafts.remove(selectedGroupIndex);
        selectedGroupIndex = groupDrafts.isEmpty() ? -1 : Math.min(selectedGroupIndex, groupDrafts.size() - 1);
        groupSaveStatus = "";
        refreshGroupEditor();
    }

    private Component getGroupCubeModeLabel() {
        return Component.translatable(hideGroupCubes
                ? "screen.dmzcpm.cube_id_inspector.highlight_group_cubes"
                : "screen.dmzcpm.cube_id_inspector.hide_group_cubes");
    }

    private void toggleGroupCubeMode() {
        hideGroupCubes = !hideGroupCubes;
        groupCubeModeButton.setMessage(getGroupCubeModeLabel());
        hasPickCache = false;
        currentHoveredCube = null;
    }

    private void selectGroup(int index) {
        captureCurrentDraft();
        if (index < 0 || index >= groupDrafts.size()) {
            return;
        }
        selectedGroupIndex = index;
        groupSaveStatus = "";
        refreshGroupEditor();
    }

    private void captureCurrentDraft() {
        if (loadingGroupFields || selectedGroupIndex < 0 || selectedGroupIndex >= groupDrafts.size() ||
                groupNameField == null || groupLogicField == null || groupCubeIdsField == null) {
            return;
        }
        GroupDraft draft = groupDrafts.get(selectedGroupIndex);
        draft.name = groupNameField.getValue();
        draft.logic = groupLogicField.getValue();
        draft.cubeIds = groupCubeIdsField.getValue();
    }

    private void refreshGroupEditor() {
        boolean hasSelection = selectedGroupIndex >= 0 && selectedGroupIndex < groupDrafts.size();
        loadingGroupFields = true;
        try {
            GroupDraft draft = hasSelection ? groupDrafts.get(selectedGroupIndex) : new GroupDraft("", "", "");
            groupNameField.setValue(draft.name);
            groupLogicField.setValue(draft.logic);
            groupCubeIdsField.setValue(draft.cubeIds);
            groupNameField.setVisible(hasSelection);
            groupLogicField.setVisible(hasSelection);
            groupCubeIdsField.setVisible(hasSelection);
            groupNameField.active = hasSelection;
            groupLogicField.active = hasSelection;
            groupCubeIdsField.active = hasSelection;
        } finally {
            loadingGroupFields = false;
        }
        previousGroupButton.active = selectedGroupIndex > 0;
        nextGroupButton.active = selectedGroupIndex >= 0 && selectedGroupIndex < groupDrafts.size() - 1;
        deleteGroupButton.active = hasSelection;
    }

    private void saveGroups() {
        captureCurrentDraft();
        List<CubeHideGroup> groups = new ArrayList<>();
        Set<String> curiosSlotIdentifiers = getAvailableCuriosSlotIdentifiers();
        try {
            for (GroupDraft draft : groupDrafts) {
                groups.add(new CubeHideGroup(draft.name.trim(), draft.logic.trim(),
                        CubeHideGroup.parseCubeIds(draft.cubeIds)));
            }
            if (!CubeHideGroup.isValidListForCuriosSlots(groups, curiosSlotIdentifiers)) {
                throw new IllegalArgumentException("Invalid or duplicate group names, logic, or cube IDs.");
            }
            Config.setGroups(groups, curiosSlotIdentifiers);
            if (Minecraft.getInstance().getConnection() != null) {
                OffsetSync.sendLocalGroups();
            }
            groupSaveStatus = "screen.dmzcpm.cube_id_inspector.groups_saved";
            groupSaveError = false;
            Minecraft.getInstance().setScreen(parent);
        } catch (IllegalArgumentException exception) {
            groupSaveStatus = "screen.dmzcpm.cube_id_inspector.groups_invalid";
            groupSaveError = true;
        } catch (IllegalStateException exception) {
            groupSaveStatus = "screen.dmzcpm.cube_id_inspector.groups_save_failed";
            groupSaveError = true;
        }
    }

    private void toggleCubeInCurrentGroup(int cubeId) {
        String value = groupCubeIdsField.getValue().trim();
        List<Integer> ids;
        try {
            ids = value.isEmpty() ? new ArrayList<>() : new ArrayList<>(CubeHideGroup.parseCubeIds(value));
            if (!ids.remove(Integer.valueOf(cubeId))) {
                ids.add(cubeId);
                CubeHideGroup.parseCubeIds(CubeHideGroup.formatCubeIds(ids));
            }
        } catch (IllegalArgumentException exception) {
            groupSaveStatus = "screen.dmzcpm.cube_id_inspector.groups_invalid";
            groupSaveError = true;
            return;
        }
        groupCubeIdsField.setValue(CubeHideGroup.formatCubeIds(ids));
        groupSaveStatus = "";
        groupSaveError = false;
    }

    private Set<Integer> getCurrentDraftCubeIds() {
        if (selectedGroupIndex < 0 || selectedGroupIndex >= groupDrafts.size()) {
            return Set.of();
        }
        String value = groupCubeIdsField == null ? groupDrafts.get(selectedGroupIndex).cubeIds :
                groupCubeIdsField.getValue();
        Set<Integer> ids = new HashSet<>();
        for (String part : value.split(",")) {
            try {
                ids.add(Integer.parseInt(part.trim()));
            } catch (NumberFormatException ignored) {
            }
        }
        return Set.copyOf(ids);
    }

    private int getEditorLeft() {
        return width * 2 / 3 + 4;
    }

    private int getEditorWidth() {
        return Math.max(64, width - getEditorLeft() - 8);
    }

    private static final class GroupDraft {
        private String name;
        private String logic;
        private String cubeIds;

        private GroupDraft(String name, String logic, String cubeIds) {
            this.name = name;
            this.logic = logic;
            this.cubeIds = cubeIds;
        }
    }

    private void drawWrappedText(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        List<FormattedCharSequence> lines = font.split(text, Math.max(1, maxWidth));
        for (int line = 0; line < lines.size(); line++) {
            graphics.drawString(font, lines.get(line), x, y + line * 10, color, false);
        }
    }

    private static PlayerRenderer getPreviewRenderer(AbstractClientPlayer player) {
        if (player == null) {
            return null;
        }
        var renderer = Minecraft.getInstance().getEntityRenderDispatcher().getSkinMap().get(player.getModelName());
        return renderer instanceof PlayerRenderer playerRenderer ? playerRenderer : null;
    }

    private void renderCPMPreview(GuiGraphics graphics, AbstractClientPlayer player, PlayerRenderer renderer,
                                  int centerX, int anchorY, CubeHit hoveredCube, Set<Integer> groupCubeIds,
                                  boolean hideGroupCubes) {
        renderCPMPlayer(graphics, player, renderer, centerX, anchorY,
                hoveredCube == null ? -1 : hoveredCube.id, -1, groupCubeIds, hideGroupCubes);
    }

    private boolean renderCPMPlayer(GuiGraphics graphics, AbstractClientPlayer player, PlayerRenderer renderer,
                                    int centerX, int anchorY, int cubeId, int pickPass,
                                    Set<Integer> groupCubeIds, boolean hideGroupCubes) {
        if (!(renderer instanceof PlayerRendererLayersAccessor layersAccessor)) {
            return false;
        }

        List<RenderLayer<?, ?>> layers = layersAccessor.dmzcpm$getLayers();
        List<RenderLayer<?, ?>> savedLayers = new ArrayList<>(layers);
        if (pickPass < 0) {
            Client.beginCPMInspectorPreview(player, cubeId, groupCubeIds, hideGroupCubes);
        } else {
            Client.beginCPMInspectorPickPass(player, pickPass, groupCubeIds, hideGroupCubes);
        }
        try {
            layers.clear();
            renderPlayerAtRotation(graphics, player, centerX, anchorY);
        } finally {
            try {
                layers.clear();
                layers.addAll(savedLayers);
            } finally {
                Client.endCPMInspectorPreview();
            }
        }
        return true;
    }

    private void renderPlayerAtRotation(GuiGraphics graphics, AbstractClientPlayer player, int centerX, int anchorY) {
        float bodyYaw = 180.0F;
        float headYaw = bodyYaw;
        float previousBodyYaw = player.yBodyRot;
        float previousBodyYawO = player.yBodyRotO;
        float previousYaw = player.getYRot();
        float previousYawO = player.yRotO;
        float previousPitch = player.getXRot();
        float previousPitchO = player.xRotO;
        float previousHeadYaw = player.yHeadRot;
        float previousHeadYawO = player.yHeadRotO;

        player.yBodyRot = bodyYaw;
        player.yBodyRotO = bodyYaw;
        player.setYRot(headYaw);
        player.yRotO = headYaw;
        player.setXRot(0.0F);
        player.xRotO = 0.0F;
        player.yHeadRot = headYaw;
        player.yHeadRotO = headYaw;
        try {
            InventoryScreen.renderEntityInInventory(
                    graphics,
                    centerX,
                    anchorY,
                    (int) PREVIEW_SCALE,
                    getPreviewRotation(),
                    new Quaternionf(),
                    player
            );
        } finally {
            player.yBodyRot = previousBodyYaw;
            player.yBodyRotO = previousBodyYawO;
            player.setYRot(previousYaw);
            player.yRotO = previousYawO;
            player.setXRot(previousPitch);
            player.xRotO = previousPitchO;
            player.yHeadRot = previousHeadYaw;
            player.yHeadRotO = previousHeadYawO;
        }
    }

    private Quaternionf getPreviewRotation() {
        return new Quaternionf().rotateY((float) Math.toRadians(rotationDegrees))
                .rotateZ((float) Math.PI);
    }

    private CubeHit findHoveredCube(GuiGraphics graphics, AbstractClientPlayer player, PlayerRenderer renderer,
                                    int mouseX, int mouseY, int centerX, int anchorY,
                                    int previewLeft, int previewTop, int previewRight, int previewBottom,
                                    Set<Integer> groupCubeIds, boolean hideGroupCubes) {
        hasModel = false;
        if (player == null || renderer == null
                || !(CustomPlayerModelsClient.INSTANCE instanceof CPMClientAccessor clientAccessor)) {
            return null;
        }

        var manager = clientAccessor.dmzcpm$getManager();
        if (manager == null) {
            return null;
        }

        var cpmPlayer = manager.loadPlayerProfile(
                player.getGameProfile(), player, ModelDefinitionLoader.PLAYER_UNIQUE
        );
        if (cpmPlayer == null || !cpmPlayer.isModel || !player.getUUID().equals(cpmPlayer.getUUID())) {
            return null;
        }

        ModelDefinition definition = cpmPlayer.getModelDefinition();
        if (definition == null || !definition.doRender()) {
            return null;
        }

        hasModel = true;
        if (mouseX < previewLeft || mouseX >= previewRight || mouseY < previewTop || mouseY >= previewBottom) {
            return null;
        }

        if (hasPickCache && lastPickPlayer == player && lastPickDefinition == definition
                && lastPickMouseX == mouseX && lastPickMouseY == mouseY
                && lastPickRotation == rotationDegrees && lastPickGroupCubeIds.equals(groupCubeIds)
                && lastPickHidesGroupCubes == hideGroupCubes) {
            return lastPickResult;
        }

        lastPickPlayer = player;
        lastPickDefinition = definition;
        lastPickMouseX = mouseX;
        lastPickMouseY = mouseY;
        lastPickRotation = rotationDegrees;
        lastPickGroupCubeIds = groupCubeIds;
        lastPickHidesGroupCubes = hideGroupCubes;
        lastPickResult = pickCubeAtPixel(graphics, player, renderer,
                mouseX, mouseY, centerX, anchorY, groupCubeIds, hideGroupCubes);
        hasPickCache = true;
        return lastPickResult;
    }

    private CubeHit pickCubeAtPixel(GuiGraphics graphics, AbstractClientPlayer player, PlayerRenderer renderer,
                                    int mouseX, int mouseY,
                                    int centerX, int anchorY, Set<Integer> groupCubeIds,
                                    boolean hideGroupCubes) {
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget mainTarget = minecraft.getMainRenderTarget();
        ensurePickingTarget(mainTarget.width, mainTarget.height);
        int pixelX = Math.min(pickingTarget.width - 1, mouseX * pickingTarget.width / width);
        int pixelY = pickingTarget.height - 1 - Math.min(pickingTarget.height - 1,
                mouseY * pickingTarget.height / height);
        int[] alphaBytes = new int[PICK_PASSES];

        graphics.flush();
        pickingTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        RenderSystem.depthMask(true);
        pickingTarget.clear(Minecraft.ON_OSX);
        pickingTarget.bindWrite(true);
        try {
            RenderSystem.enableDepthTest();
            if (!renderCPMPlayer(graphics, player, renderer, centerX, anchorY, -1, -1,
                    groupCubeIds, hideGroupCubes)) {
                return null;
            }
            graphics.flush();
        } finally {
            pickingTarget.unbindWrite();
            mainTarget.bindWrite(true);
        }

        for (int pass = 0; pass < PICK_PASSES; pass++) {
            pickingTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            RenderSystem.depthMask(true);
            pickingTarget.clear(Minecraft.ON_OSX);
            pickingTarget.bindWrite(true);
            try {
                RenderSystem.enableDepthTest();
                if (!renderCPMPlayer(graphics, player, renderer, centerX, anchorY,
                        -1, pass, groupCubeIds, hideGroupCubes)) {
                    return null;
                }
                graphics.flush();
                PICK_PIXEL.clear();
                RenderSystem.readPixels(pixelX, pixelY, 1, 1,
                        org.lwjgl.opengl.GL11.GL_RGBA, org.lwjgl.opengl.GL11.GL_UNSIGNED_BYTE, PICK_PIXEL);
                alphaBytes[pass] = Byte.toUnsignedInt(PICK_PIXEL.get(3));
            } finally {
                pickingTarget.unbindWrite();
                mainTarget.bindWrite(true);
            }
        }
        CubeHit decoded = decodePickId(alphaBytes, false);
        return decoded != null ? decoded : decodePickId(alphaBytes, true);
    }

    private static CubeHit decodePickId(int[] alphaBytes, boolean blendedAlpha) {
        int cubeId = 0;
        for (int pass = 0; pass < alphaBytes.length; pass++) {
            int alpha = alphaBytes[pass];
            if (blendedAlpha) {
                alpha = Math.round((float) Math.sqrt(alpha / 255.0) * 255.0F);
            }
            int encodedBits = alpha - 128;
            int firstBit = pass * 7;
            int bitsInPass = Math.min(7, Integer.SIZE - firstBit);
            if (encodedBits < 0 || encodedBits >= (1 << bitsInPass)) {
                return null;
            }
            cubeId |= encodedBits << firstBit;
        }
        return new CubeHit(cubeId);
    }

    private void ensurePickingTarget(int targetWidth, int targetHeight) {
        if (pickingTarget == null) {
            pickingTarget = new TextureTarget(targetWidth, targetHeight, true, Minecraft.ON_OSX);
        } else if (pickingTarget.width != targetWidth || pickingTarget.height != targetHeight) {
            pickingTarget.resize(targetWidth, targetHeight, Minecraft.ON_OSX);
        }
    }

    private record CubeHit(int id) {
    }

    private final class RotationSlider extends AbstractSliderButton {
        private RotationSlider(int x, int y, int width, int height, double value) {
            super(x, y, width, height,
                    Component.translatable("screen.dmzcpm.cube_id_inspector.rotation", rotationDegrees), value);
            updateMessage();
        }

        @Override
        protected void updateMessage() {
            setMessage(Component.translatable("screen.dmzcpm.cube_id_inspector.rotation", getRotationDegrees()));
        }

        @Override
        protected void applyValue() {
            rotationDegrees = getRotationDegrees();
        }

        private int getRotationDegrees() {
            return (int) Math.round(value * 360.0 - 180.0);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().setScreen(parent);
    }

    @Override
    public void removed() {
        if (pickingTarget != null) {
            pickingTarget.destroyBuffers();
            pickingTarget = null;
        }
        super.removed();
    }
}