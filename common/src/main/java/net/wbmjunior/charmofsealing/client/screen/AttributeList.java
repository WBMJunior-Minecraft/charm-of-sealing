package net.wbmjunior.charmofsealing.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.wbmjunior.charmofsealing.client.compat.CompatWidget;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.seal.CapabilitySeal;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The scrolling list of attributes (or presets) in the middle of the screen. Rows are 14 pixels high;
 * group headers can't be selected. A scrollbar on the right can be clicked and dragged.
 */
final class AttributeList extends CompatWidget {
    static final int ITEM_H = 14;
    private static final int BAR_W = 6;
    private static final int BAR_GUTTER = 10;
    private static final int HIT_SLACK = 3;
    private static final int KEY_ENTER = 257;
    private static final int KEY_KP_ENTER = 335;
    private static final int KEY_DOWN = 264;
    private static final int KEY_UP = 265;

    private final SealingScreen screen;
    private final Font font;
    private final List<Item> items = new ArrayList<>();
    private double scroll;
    @Nullable
    private Item selectedItem;
    private boolean draggingBar;

    AttributeList(SealingScreen screen, Font font, int x, int y, int width, int height) {
        super(x, y, width, height, Component.empty());
        this.screen = screen;
        this.font = font;
    }

    void rebuild(List<Line> lines, SealingScreen.@Nullable Row selectedRow, ScrollMode mode) {
        double keep = scroll;
        items.clear();
        selectedItem = null;
        Item reselect = null;
        for (Line line : lines) {
            Item item = new Item(line, items.size());
            items.add(item);
            if (line.row() != null && line.row() == selectedRow) reselect = item;
        }
        selectedItem = reselect;
        switch (mode) {
            case TOP -> setScrollAmount(0);
            case CENTER_SELECTED -> {
                if (reselect != null) centerOn(reselect);
                else setScrollAmount(0);
            }
            case KEEP -> {
                setScrollAmount(keep);
                if (reselect != null) ensureVisible(reselect);
            }
        }
    }

    @Nullable
    Item firstSelectable() {
        for (Item item : items) {
            if (item.header == null) return item;
        }
        return null;
    }

    @Nullable
    Item getSelected() {
        return selectedItem;
    }

    void setSelected(@Nullable Item item) {
        selectedItem = item;
        if (item != null) {
            ensureVisible(item);
            if (item.row != null) screen.onRowSelected(item.row);
        }
    }

    // ---- scrolling

    double getScrollAmount() {
        return scroll;
    }

    int getMaxScroll() {
        return Math.max(0, items.size() * ITEM_H - (height - 4));
    }

    void setScrollAmount(double value) {
        scroll = Clamp.of(value, 0, getMaxScroll());
    }

    void scrollBy(int pixels) {
        setScrollAmount(scroll + pixels);
    }

    private void centerOn(Item item) {
        setScrollAmount(item.index * ITEM_H + ITEM_H / 2.0 - (height - 4) / 2.0);
    }

    private void ensureVisible(Item item) {
        int top = item.index * ITEM_H;
        int visible = height - 4;
        if (top < scroll) setScrollAmount(top);
        else if (top + ITEM_H > scroll + visible) setScrollAmount(top + ITEM_H - visible);
    }

    private int rowTop(Item item) {
        return getY() + 2 + item.index * ITEM_H - (int) scroll;
    }

    private int rowLeft() {
        return getX() + 2;
    }

    private int paintRight() {
        return rowLeft() + width - 4 - BAR_GUTTER;
    }

    private int barX() {
        return getX() + width - 8;
    }

    private int thumbHeight() {
        int content = items.size() * ITEM_H + 4;
        return Clamp.of((int) ((float) height * height / content), 32, height - 8);
    }

    private int thumbTop() {
        int max = getMaxScroll();
        if (max <= 0) return getY();
        return (int) scroll * (height - thumbHeight()) / max + getY();
    }

    private boolean inBarZone(double mouseX) {
        int bar = barX();
        return mouseX >= bar - HIT_SLACK && mouseX < bar + BAR_W + HIT_SLACK;
    }

    @Nullable
    private Item itemAt(double mouseX, double mouseY) {
        if (mouseX < rowLeft() || mouseX >= paintRight()) return null;
        if (mouseY < getY() + 2 || mouseY >= getY() + height - 2) return null;
        int index = (int) Math.floor((mouseY - getY() - 2 + scroll) / ITEM_H);
        return index >= 0 && index < items.size() ? items.get(index) : null;
    }

    // ---- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!active || !GuiCompat.isVisible(this) || !isMouseOver(event.x(), event.y())) return false;
        if (event.button() != 0) return false;
        if (getMaxScroll() > 0 && inBarZone(event.x())) {
            int thumbH = thumbHeight();
            int top = thumbTop();
            if (event.y() < top || event.y() >= top + thumbH) {
                double frac = Clamp.of((event.y() - getY() - thumbH / 2.0) / (height - thumbH), 0.0, 1.0);
                setScrollAmount(frac * getMaxScroll());
            }
            draggingBar = true;
            return true;
        }
        Item item = itemAt(event.x(), event.y());
        if (item == null || item.header != null) return true;
        if (item.preset != null) {
            screen.applyPreset(item.preset);
        } else {
            setSelected(item);
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingBar || event.button() != 0) return false;
        int max = getMaxScroll();
        if (max <= 0) return true;
        double travel = Math.max(1, height - thumbHeight());
        setScrollAmount(scroll + dy * max / travel);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        draggingBar = false;
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        setScrollAmount(scroll - scrollY * ITEM_H * 3.0);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        if (key == KEY_DOWN || key == KEY_UP) {
            Item next = step(key == KEY_DOWN ? 1 : -1);
            if (next != null) setSelected(next);
            return true;
        }
        if ((key == KEY_ENTER || key == KEY_KP_ENTER) && selectedItem != null && selectedItem.preset != null) {
            screen.applyPreset(selectedItem.preset);
            return true;
        }
        return false;
    }

    @Nullable
    private Item step(int direction) {
        int from = selectedItem == null ? (direction > 0 ? -1 : items.size()) : selectedItem.index;
        for (int i = from + direction; i >= 0 && i < items.size(); i += direction) {
            if (items.get(i).header == null) return items.get(i);
        }
        return null;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        if (selectedItem != null) output.add(NarratedElementType.TITLE, selectedItem.narration());
    }

    // ---- drawing

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        boolean mouseInside = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        g.enableScissor(x, y + 2, x + width, y + height - 2);
        int first = Math.max(0, (int) (scroll / ITEM_H));
        int last = Math.min(items.size() - 1, (int) ((scroll + height) / ITEM_H));
        for (int i = first; i <= last; i++) {
            Item item = items.get(i);
            int top = rowTop(item);
            boolean hovering = mouseInside && mouseY >= top && mouseY < top + ITEM_H && mouseX >= rowLeft();
            item.draw(g, top, rowLeft(), mouseX, mouseY, hovering);
        }
        g.disableScissor();
        if (getMaxScroll() > 0) {
            int bar = barX();
            int thumbH = thumbHeight();
            int thumb = thumbTop();
            g.fill(bar, y, bar + BAR_W, y + height, 0xFF000000);
            g.fill(bar, thumb, bar + BAR_W, thumb + thumbH, 0xFF808080);
            g.fill(bar, thumb, bar + BAR_W - 1, thumb + thumbH - 1, 0xFFC0C0C0);
        }
    }

    private void tooltip(GuiGraphicsExtractor g, Component text, int mouseX, int mouseY) {
        g.setTooltipForNextFrame(font, Tooltip.splitTooltip(Minecraft.getInstance(), text), mouseX, mouseY);
    }

    final class Item {
        final SealingScreen.@Nullable Row row;
        @Nullable
        final CapabilitySeal preset;
        @Nullable
        final String header;
        final int index;

        Item(Line line, int index) {
            this.row = line.row();
            this.preset = line.preset();
            this.header = line.header();
            this.index = index;
        }

        Component narration() {
            if (header != null) return Component.literal(header);
            return preset != null ? preset.label() : row.entry.displayName();
        }

        void draw(GuiGraphicsExtractor g, int top, int left, int mouseX, int mouseY, boolean hovering) {
            int rowH = ITEM_H;
            int right = paintRight();
            int paintW = right - left;
            boolean hover = hovering && mouseX < right;
            int textY = top + 3;
            if (header != null) {
                g.fill(left, top, right, top + rowH, 0x18FFFFFF);
                g.text(font, header, left + 4, textY, SealingScreen.COL_BRASS, false);
                return;
            }
            if (hover) g.fill(left, top, right, top + rowH, 0x22FFFFFF);
            if (preset != null) {
                if (selectedItem == this) g.outline(left, top, paintW, rowH, SealingScreen.COL_BRASS);
                g.text(font, preset.label(), left + 6, textY, SealingScreen.COL_BRASS, false);
                String desc = font.plainSubstrByWidth(preset.description().getString(), paintW - 90);
                g.text(font, desc, right - 2 - font.width(desc), textY, SealingScreen.COL_MUTED, false);
                return;
            }
            if (index % 2 == 1) g.fill(left, top, right, top + rowH, 0x10FFFFFF);
            if (screen.selected == row) {
                g.fill(left, top, right, top + rowH, 0x33E8C27A);
                g.outline(left, top, paintW, rowH, SealingScreen.COL_BRASS);
            }
            g.fill(left + 1, top + 2, left + 3, top + rowH - 2, SealingScreen.tickColour(row.entry.category()));
            int limitRight = right - 2;
            int nowRight = limitRight - SealingScreen.LIMIT_W - 6;
            int nameRight = nowRight - SealingScreen.NOW_W - 6;
            int nameLeft = left + 5;
            String name = font.plainSubstrByWidth(row.name, Math.max(20, nameRight - nameLeft));
            boolean truncated = name.length() < row.name.length();
            g.text(font, name, nameLeft, textY, SealingScreen.COL_TEXT, false);
            int nsLeft = nameLeft + font.width(name) + 4;
            int nsRoom = nameRight - nsLeft;
            boolean nsShown = nsRoom >= 12;
            if (nsShown) {
                g.text(font, font.plainSubstrByWidth("·" + row.entry.id().getNamespace(), nsRoom), nsLeft, textY, SealingScreen.COL_MUTED, false);
            }
            SealEntry seal = screen.sealOf(row);
            boolean sealed = !seal.isEmpty();
            double normal = screen.unsealed(row);
            boolean binding = sealed && SealingScreen.isBinding(seal, normal);
            String now = font.plainSubstrByWidth(row.entry.formatted(normal).getString(), SealingScreen.NOW_W);
            g.text(font, now, nowRight - font.width(now), textY,
                    !sealed ? SealingScreen.COL_VALUE : (binding ? SealingScreen.COL_BRASS : SealingScreen.COL_DIM), false);
            if (sealed) {
                boolean pending = screen.isPending(row);
                String cell = font.plainSubstrByWidth(screen.limitCell(row, seal), SealingScreen.LIMIT_W);
                int colour = pending ? SealingScreen.COL_PENDING
                        : (seal.ceiling().isEmpty() && seal.ratio().isEmpty() ? SealingScreen.COL_MUTED : SealingScreen.COL_BRASS);
                g.text(font, cell, limitRight - font.width(cell), textY, colour, false);
                if (hover && mouseX >= limitRight - SealingScreen.LIMIT_W && mouseX <= limitRight) {
                    tooltip(g, screen.limitTooltip(row, seal, normal, pending), mouseX, mouseY);
                }
            }
            if (hover && (truncated || !nsShown) && mouseX >= nameLeft && mouseX < nameRight) {
                tooltip(g, Component.literal(row.name).append("\n")
                        .append(Component.literal(row.entry.id().toString()).withStyle(s -> s.withColor(SealingScreen.COL_DIM))), mouseX, mouseY);
            }
        }
    }

    record Line(SealingScreen.@Nullable Row row, @Nullable CapabilitySeal preset, @Nullable String header) {
        static Line row(SealingScreen.Row row) {
            return new Line(row, null, null);
        }

        static Line preset(CapabilitySeal preset) {
            return new Line(null, preset, null);
        }

        static Line header(String text) {
            return new Line(null, null, text);
        }
    }

    enum ScrollMode {
        TOP,
        CENTER_SELECTED,
        KEEP
    }
}
