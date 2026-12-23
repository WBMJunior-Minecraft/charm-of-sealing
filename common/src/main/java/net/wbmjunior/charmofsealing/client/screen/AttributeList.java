package net.wbmjunior.charmofsealing.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.wbmjunior.charmofsealing.client.compat.CompatWidget;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A scrolling list of stats, 14 pixels a row, with optional group headers that can't be selected. The
 * screen draws each row and decides what a click or Enter does; the list handles scrolling, the
 * scrollbar, the mouse and the arrow keys. Used twice: for the seals on the charm and for the stat picker.
 */
final class AttributeList extends CompatWidget {
    static final int ITEM_H = 14;
    private static final int BAR_W = 4;
    private static final int BAR_GUTTER = 7;
    // Named, never numbered: 26.3 changed the numbers behind every key.
    private static final int KEY_ENTER = InputConstants.KEY_RETURN;
    private static final int KEY_KP_ENTER = InputConstants.KEY_NUMPADENTER;
    private static final int KEY_DOWN = InputConstants.KEY_DOWN;
    private static final int KEY_UP = InputConstants.KEY_UP;
    private static final int KEY_PAGE_UP = InputConstants.KEY_PAGEUP;
    private static final int KEY_PAGE_DOWN = InputConstants.KEY_PAGEDOWN;
    private static final int KEY_HOME = InputConstants.KEY_HOME;
    private static final int KEY_END = InputConstants.KEY_END;

    /** What the screen does for the list. */
    interface Owner {
        void drawLine(GuiGraphicsExtractor g, AttributeList list, Line line, int left, int top, int right,
                      boolean hovered, boolean selected, int mouseX, int mouseY);

        /** The selection moved, by click or arrow key. */
        void onSelect(AttributeList list, Line line);

        /** A row was clicked, or Enter was pressed on it. */
        void onActivate(AttributeList list, Line line);
    }

    /** One row: a stat, or a group header. */
    record Line(SealingScreen.@Nullable Row row, @Nullable Component header) {
        static Line of(SealingScreen.Row row) {
            return new Line(row, null);
        }

        static Line header(Component text) {
            return new Line(null, text);
        }
    }

    private final Owner owner;
    private final List<Line> lines = new ArrayList<>();
    private double scroll;
    private int selectedIndex = -1;
    private boolean draggingBar;

    AttributeList(Owner owner, int x, int y, int width, int height, Component narration) {
        super(x, y, width, height, narration);
        this.owner = owner;
    }

    /** Replaces the rows, keeping the row for this stat selected if it's still there. */
    void setLines(List<Line> newLines, SealingScreen.@Nullable Row keep, boolean toTop) {
        double before = scroll;
        lines.clear();
        lines.addAll(newLines);
        selectedIndex = -1;
        if (keep != null) {
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).row() == keep) selectedIndex = i;
            }
        }
        setScrollAmount(toTop ? 0 : before);
        if (selectedIndex >= 0) ensureVisible(selectedIndex);
    }

    boolean isEmpty() {
        for (Line line : lines) {
            if (line.row() != null) return false;
        }
        return true;
    }

    @Nullable
    Line selected() {
        return selectedIndex >= 0 && selectedIndex < lines.size() ? lines.get(selectedIndex) : null;
    }

    @Nullable
    Line firstRow() {
        for (Line line : lines) {
            if (line.row() != null) return line;
        }
        return null;
    }

    /** Selects this line without telling the screen. */
    void select(@Nullable Line line) {
        selectedIndex = line == null ? -1 : lines.indexOf(line);
        if (selectedIndex >= 0) ensureVisible(selectedIndex);
    }

    // ---- scrolling

    private int visibleHeight() {
        return height - 2;
    }

    int getMaxScroll() {
        return Math.max(0, lines.size() * ITEM_H - visibleHeight());
    }

    void setScrollAmount(double value) {
        scroll = Clamp.of(value, 0, getMaxScroll());
    }

    private void ensureVisible(int index) {
        int top = index * ITEM_H;
        if (top < scroll) setScrollAmount(top);
        else if (top + ITEM_H > scroll + visibleHeight()) setScrollAmount(top + ITEM_H - visibleHeight());
    }

    private int rowTop(int index) {
        return getY() + 1 + index * ITEM_H - (int) scroll;
    }

    private int paintRight() {
        return getX() + width - (getMaxScroll() > 0 ? BAR_GUTTER : 0);
    }

    private int barX() {
        return getX() + width - BAR_W - 1;
    }

    private int thumbHeight() {
        int content = lines.size() * ITEM_H;
        return Clamp.of((int) ((float) height * height / Math.max(1, content)), 16, height - 2);
    }

    private int thumbTop() {
        int max = getMaxScroll();
        if (max <= 0) return getY();
        return (int) (scroll * (height - thumbHeight()) / max) + getY();
    }

    private int indexAt(double mouseX, double mouseY) {
        if (mouseX < getX() || mouseX >= paintRight()) return -1;
        if (mouseY < getY() + 1 || mouseY >= getY() + height - 1) return -1;
        int index = (int) Math.floor((mouseY - getY() - 1 + scroll) / ITEM_H);
        return index >= 0 && index < lines.size() ? index : -1;
    }

    // ---- input

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!active || !GuiCompat.isVisible(this) || !isMouseOver(event.x(), event.y())) return false;
        if (!GuiCompat.isLeftClick(event)) return false;
        if (getMaxScroll() > 0 && event.x() >= barX() - 2) {
            int thumbH = thumbHeight();
            int top = thumbTop();
            if (event.y() < top || event.y() >= top + thumbH) {
                double frac = Clamp.of((event.y() - getY() - thumbH / 2.0) / (height - thumbH), 0.0, 1.0);
                setScrollAmount(frac * getMaxScroll());
            }
            draggingBar = true;
            return true;
        }
        int index = indexAt(event.x(), event.y());
        if (index < 0 || lines.get(index).row() == null) return true;
        selectedIndex = index;
        owner.onSelect(this, lines.get(index));
        owner.onActivate(this, lines.get(index));
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (!draggingBar || !GuiCompat.isLeftClick(event)) return false;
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
        if (!GuiCompat.isVisible(this)) return false;
        setScrollAmount(scroll - scrollY * ITEM_H * 2.0);
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        int page = Math.max(1, visibleHeight() / ITEM_H - 1);
        int target = switch (key) {
            case KEY_DOWN -> step(selectedIndex, 1, 1);
            case KEY_UP -> step(selectedIndex, -1, 1);
            case KEY_PAGE_DOWN -> step(selectedIndex, 1, page);
            case KEY_PAGE_UP -> step(selectedIndex, -1, page);
            case KEY_HOME -> step(-1, 1, 1);
            case KEY_END -> step(lines.size(), -1, 1);
            default -> -2;
        };
        if (target != -2) {
            if (target >= 0 && target != selectedIndex) {
                selectedIndex = target;
                ensureVisible(target);
                owner.onSelect(this, lines.get(target));
            }
            return true;
        }
        if ((key == KEY_ENTER || key == KEY_KP_ENTER) && selected() != null) {
            owner.onActivate(this, selected());
            return true;
        }
        return false;
    }

    /** The row {@code count} selectable rows away from {@code from} in this direction, stopping at the ends. */
    private int step(int from, int direction, int count) {
        int found = -1;
        int i = from;
        while (count > 0) {
            i += direction;
            if (i < 0 || i >= lines.size()) break;
            if (lines.get(i).row() != null) {
                found = i;
                count--;
            }
        }
        return found;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        Line line = selected();
        if (line != null && line.row() != null) output.add(NarratedElementType.TITLE, line.row().entry.displayName());
    }

    // ---- drawing

    @Override
    protected void draw(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = getX();
        int y = getY();
        int right = paintRight();
        boolean mouseInside = mouseX >= x && mouseX < right && mouseY >= y && mouseY < y + height;
        g.enableScissor(x, y + 1, x + width, y + height - 1);
        int first = Math.max(0, (int) (scroll / ITEM_H));
        int last = Math.min(lines.size() - 1, (int) ((scroll + height) / ITEM_H));
        for (int i = first; i <= last; i++) {
            int top = rowTop(i);
            boolean hovered = mouseInside && mouseY >= top && mouseY < top + ITEM_H;
            owner.drawLine(g, this, lines.get(i), x, top, right, hovered, i == selectedIndex, mouseX, mouseY);
        }
        g.disableScissor();
        if (getMaxScroll() > 0) {
            int bar = barX();
            int thumbH = thumbHeight();
            int thumb = thumbTop();
            g.fill(bar, y, bar + BAR_W, y + height, 0xFF111111);
            g.fill(bar, thumb, bar + BAR_W, thumb + thumbH, 0xFF6A6A6A);
        }
        if (isFocused()) g.outline(x, y, width, height, SealingScreen.COL_DIM);
    }
}
