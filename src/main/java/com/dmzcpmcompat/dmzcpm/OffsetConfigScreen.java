package com.dmzcpmcompat.dmzcpm;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class OffsetConfigScreen extends Screen {
    private static final int LIST_TOP = 48;
    private static final int LIST_BOTTOM_MARGIN = 40;
    private static final int SECTION_HEIGHT = 20;
    private static final int DESCRIPTION_LINE_HEIGHT = 9;
    private static final int ROW_BOTTOM_PADDING = 6;
    private static final int SCROLLBAR_WIDTH = 6;
    private static final int FIELD_WIDTH = 92;
    private final Screen parent;
    private final List<EditBox> offsetFields = new ArrayList<>();
    private final List<DisplayRow> displayRows = new ArrayList<>();
    private int[] offsetRowTops = new int[0];
    private int contentHeight;
    private double scrollOffset;
    private boolean draggingScrollBar;
    private double scrollBarDragOffset;
    private boolean saveError;
    private boolean previewStarted;
    private boolean preserveOffsetPreviewOnRemoval;

    private record DisplayRow(String sectionTitle, List<FormattedCharSequence> nameLines,
                              List<FormattedCharSequence> descriptionLines, String defaultText) {
        private int height() {
            if (sectionTitle != null) {
                return SECTION_HEIGHT;
            }
            return Math.max(20, nameLines.size() * DESCRIPTION_LINE_HEIGHT)
                    + descriptionLines.size() * DESCRIPTION_LINE_HEIGHT + ROW_BOTTOM_PADDING;
        }
    }

    public OffsetConfigScreen(Screen parent) {
        super(Component.literal("Edit Offsets"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        if (!previewStarted) {
            Config.beginOffsetPreview();
            previewStarted = true;
        }
        addRenderableWidget(Button.builder(Component.literal("Save"), button -> saveOffsets())
                .bounds(width / 2 - 100, height - 28, 200, 20)
                .build());
        addRenderableWidget(Button.builder(Component.translatable("screen.dmzcpm.offset_config.inspect_cubes"), button -> {
                    preserveOffsetPreviewOnRemoval = true;
                    minecraft.setScreen(new CubeIdInspectorScreen(this));
                })
                .bounds(width - 126, 8, 118, 20)
                .build());
        buildDisplayRows();
        offsetFields.clear();
        for (int index = 0; index < Config.OFFSET_VALUES.size(); index++) {
            EditBox field = new EditBox(font, 0, 0, getFieldWidth(), 20, Component.empty());
            field.setMaxLength(16);
            field.setFilter(this::isAllowedOffsetInput);
            field.setValue(String.format(Locale.ROOT, "%.2f", Config.getOffsetPreview(index)));
            int offsetIndex = index;
            field.setResponder(value -> updatePreviewOffset(offsetIndex, value));
            offsetFields.add(addRenderableWidget(field));
        }
        clampScrollOffset();
        updateFieldPositions();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
        graphics.drawCenteredString(font, saveError
                        ? "Enter a valid value from -128 to 128 for every offset"
                        : "Range -128.0 to 128.0; select Save to sync",
                width / 2, 30, saveError ? 0xFF5555 : 0xA0A0A0);

        int left = getListLeft();
        int listBottom = getListBottom();
        int contentWidth = getContentWidth();
        graphics.enableScissor(left, LIST_TOP, left + contentWidth, listBottom);
        int rowTop = LIST_TOP - (int) Math.floor(scrollOffset);
        int offsetIndex = 0;
        for (DisplayRow row : displayRows) {
            int rowHeight = row.height();
            if (rowTop + rowHeight > LIST_TOP && rowTop < listBottom) {
                if (row.sectionTitle() != null) {
                    graphics.drawString(font, row.sectionTitle(), left, rowTop + 4, 0xFFE070);
                } else {
                    boolean hovered = mouseX >= left && mouseX < left + contentWidth
                            && mouseY >= LIST_TOP && mouseY < listBottom
                            && mouseY >= rowTop && mouseY < rowTop + rowHeight;
                    int nameColor = offsetFields.get(offsetIndex).isFocused() ? 0xFFFF55
                            : hovered ? 0xD0D0D0 : 0xFFFFFF;
                    for (int line = 0; line < row.nameLines().size(); line++) {
                        graphics.drawString(font, row.nameLines().get(line), left,
                                rowTop + 3 + line * DESCRIPTION_LINE_HEIGHT, nameColor);
                    }
                    int defaultLeft = left + font.width(row.nameLines().get(row.nameLines().size() - 1)) + 4;
                    int defaultTop = rowTop + 3 + (row.nameLines().size() - 1) * DESCRIPTION_LINE_HEIGHT;
                    graphics.drawString(font, row.defaultText(), defaultLeft, defaultTop, 0x606060);
                    int descriptionTop = rowTop
                            + Math.max(20, row.nameLines().size() * DESCRIPTION_LINE_HEIGHT) + 2;
                    for (int line = 0; line < row.descriptionLines().size(); line++) {
                        graphics.drawString(font, row.descriptionLines().get(line), left,
                                descriptionTop + line * DESCRIPTION_LINE_HEIGHT, 0xA0A0A0);
                    }
                }
            }
            if (row.sectionTitle() == null) {
                offsetIndex++;
            }
            rowTop += rowHeight;
        }
        graphics.disableScissor();
        renderScrollBar(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void buildDisplayRows() {
        displayRows.clear();
        offsetRowTops = new int[Config.OFFSET_VALUES.size()];
        contentHeight = 0;
        String currentSection = null;
        for (int index = 0; index < Config.OFFSET_VALUES.size(); index++) {
            Config.OffsetMetadata metadata = Config.getOffsetMetadata(index);
            if (!metadata.section().equals(currentSection)) {
                DisplayRow sectionRow = new DisplayRow(metadata.section(), List.of(), List.of(), null);
                displayRows.add(sectionRow);
                contentHeight += sectionRow.height();
                currentSection = metadata.section();
            }

            String name = getOffsetName(index);
            String defaultText = String.format(Locale.ROOT, "Default: %.2f", metadata.defaultValue());
            int nameWidth = Math.max(1, getNameWidth() - font.width(defaultText) - 4);
            List<FormattedCharSequence> nameLines = font.split(Component.literal(name), nameWidth);
            List<FormattedCharSequence> descriptionLines = font.split(
                    Component.literal(metadata.description()), getContentWidth());
            DisplayRow offsetRow = new DisplayRow(null, nameLines, descriptionLines, defaultText);
            offsetRowTops[index] = contentHeight;
            displayRows.add(offsetRow);
            contentHeight += offsetRow.height();
        }
    }

    private void renderScrollBar(GuiGraphics graphics) {
        if (getMaxScroll() <= 0) {
            return;
        }

        int scrollbarX = getListLeft() + getAreaWidth() - SCROLLBAR_WIDTH;
        int listBottom = getListBottom();
        graphics.fill(scrollbarX, LIST_TOP, scrollbarX + SCROLLBAR_WIDTH, listBottom, 0xFF000000);
        int thumbTop = getScrollBarThumbTop();
        int thumbHeight = getScrollBarThumbHeight();
        graphics.fill(scrollbarX, thumbTop, scrollbarX + SCROLLBAR_WIDTH, thumbTop + thumbHeight, 0xFF808080);
        graphics.fill(scrollbarX + SCROLLBAR_WIDTH - 1, thumbTop, scrollbarX + SCROLLBAR_WIDTH,
                thumbTop + thumbHeight, 0xFF404040);
        graphics.fill(scrollbarX, thumbTop + thumbHeight - 1, scrollbarX + SCROLLBAR_WIDTH,
                thumbTop + thumbHeight, 0xFF404040);
    }

    private boolean isAllowedOffsetInput(String value) {
        if (!value.matches("-?\\d*(\\.\\d*)?")) {
            return false;
        }
        if (value.isEmpty() || value.equals("-") || value.equals(".") || value.equals("-.")) {
            return true;
        }

        double parsed;
        try {
            parsed = Double.parseDouble(value);
        } catch (NumberFormatException exception) {
            return false;
        }
        return Double.isFinite(parsed) && parsed >= -128.0D && parsed <= 128.0D;
    }

    private void saveOffsets() {
        double[] offsets = new double[offsetFields.size()];
        for (int index = 0; index < offsetFields.size(); index++) {
            try {
                double parsed = Double.parseDouble(offsetFields.get(index).getValue());
                if (!Double.isFinite(parsed) || parsed < -128.0D || parsed > 128.0D) {
                    saveError = true;
                    return;
                }
                offsets[index] = parsed;
            } catch (NumberFormatException exception) {
                saveError = true;
                return;
            }
        }

        Config.setOffsets(offsets);
        Config.clearOffsetPreview();
        if (Minecraft.getInstance().getConnection() != null) {
            OffsetSync.sendLocalOffsets();
        }
        onClose();
    }

    private void updatePreviewOffset(int index, String value) {
        saveError = false;
        if (value.isEmpty() || value.equals("-") || value.equals(".") || value.equals("-.")) {
            return;
        }

        try {
            double parsed = Double.parseDouble(value);
            if (Double.isFinite(parsed) && parsed >= -128.0D && parsed <= 128.0D) {
                Config.setOffsetPreview(index, parsed);
            }
        } catch (NumberFormatException ignored) {
        }
    }

    private String getOffsetName(int index) {
        var path = Config.OFFSET_VALUES.get(index).getPath();
        return path.get(path.size() - 1);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseY >= LIST_TOP && mouseY < getListBottom()) {
            scrollOffset -= delta * 24.0D;
            clampScrollOffset();
            updateFieldPositions();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && isOverScrollBar(mouseX, mouseY)) {
            int thumbTop = getScrollBarThumbTop();
            int thumbHeight = getScrollBarThumbHeight();
            if (mouseY >= thumbTop && mouseY < thumbTop + thumbHeight) {
                scrollBarDragOffset = mouseY - thumbTop;
            } else {
                scrollBarDragOffset = thumbHeight / 2.0D;
                updateScrollFromMouse(mouseY);
            }
            draggingScrollBar = true;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggingScrollBar && button == 0) {
            updateScrollFromMouse(mouseY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && draggingScrollBar) {
            draggingScrollBar = false;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean isPauseScreen() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.isLocalServer();
    }

    private boolean isOverScrollBar(double mouseX, double mouseY) {
        int scrollbarX = getListLeft() + getAreaWidth() - SCROLLBAR_WIDTH;
        return getMaxScroll() > 0 && mouseX >= scrollbarX && mouseX < scrollbarX + SCROLLBAR_WIDTH
                && mouseY >= LIST_TOP && mouseY < getListBottom();
    }

    private void updateScrollFromMouse(double mouseY) {
        int trackHeight = getListBottom() - LIST_TOP;
        int thumbHeight = getScrollBarThumbHeight();
        int thumbTravel = trackHeight - thumbHeight;
        if (thumbTravel <= 0) {
            return;
        }

        double thumbTop = Math.max(LIST_TOP,
                Math.min(LIST_TOP + thumbTravel, mouseY - scrollBarDragOffset));
        scrollOffset = (thumbTop - LIST_TOP) / thumbTravel * getMaxScroll();
        clampScrollOffset();
        updateFieldPositions();
    }

    private int getAreaWidth() {
        return Math.min(620, Math.max(150, width - 32));
    }

    private int getListLeft() {
        return (width - getAreaWidth()) / 2;
    }

    private int getContentWidth() {
        return Math.max(1, getAreaWidth() - SCROLLBAR_WIDTH - 6);
    }

    private int getFieldWidth() {
        return Math.min(FIELD_WIDTH, Math.max(40, getContentWidth() / 3));
    }

    private int getNameWidth() {
        return Math.max(1, getContentWidth() - getFieldWidth() - 12);
    }

    private int getListBottom() {
        return Math.max(LIST_TOP, height - LIST_BOTTOM_MARGIN);
    }

    private int getMaxScroll() {
        return Math.max(0, contentHeight - (getListBottom() - LIST_TOP));
    }

    private int getScrollBarThumbHeight() {
        int trackHeight = getListBottom() - LIST_TOP;
        if (contentHeight <= 0) {
            return trackHeight;
        }
        return Math.min(trackHeight, Math.max(16, trackHeight * trackHeight / contentHeight));
    }

    private int getScrollBarThumbTop() {
        int thumbTravel = getListBottom() - LIST_TOP - getScrollBarThumbHeight();
        if (thumbTravel <= 0 || getMaxScroll() <= 0) {
            return LIST_TOP;
        }
        return LIST_TOP + (int) Math.round(scrollOffset / getMaxScroll() * thumbTravel);
    }

    private void updateFieldPositions() {
        int left = getListLeft();
        int fieldX = left + getContentWidth() - getFieldWidth();
        int listBottom = getListBottom();
        for (int index = 0; index < offsetFields.size(); index++) {
            EditBox field = offsetFields.get(index);
            int fieldY = LIST_TOP + offsetRowTops[index] - (int) Math.floor(scrollOffset);
            boolean visible = fieldY >= LIST_TOP && fieldY + 20 <= listBottom;
            field.visible = visible;
            field.active = visible;
            if (!visible && field.isFocused()) {
                field.setFocused(false);
            }
            field.setPosition(fieldX, fieldY);
            field.setWidth(getFieldWidth());
        }
    }

    private void clampScrollOffset() {
        scrollOffset = Math.max(0.0D, Math.min(scrollOffset, getMaxScroll()));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        if (!preserveOffsetPreviewOnRemoval) {
            Config.clearOffsetPreview();
        }
        preserveOffsetPreviewOnRemoval = false;
        super.removed();
    }
}