package net.wbmjunior.charmofsealing.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.player.Inventory;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.compat.CompatScreen;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;
import net.wbmjunior.charmofsealing.config.CharmConfig;
import net.wbmjunior.charmofsealing.config.SealRules;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.data.SealProfile;
import net.wbmjunior.charmofsealing.event.SealingEnforcer;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.network.ToggleCharmPayload;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;
import net.wbmjunior.charmofsealing.seal.AttributeCatalog;
import net.wbmjunior.charmofsealing.seal.CapabilitySeal;
import net.wbmjunior.charmofsealing.seal.SealCategory;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;
import net.wbmjunior.charmofsealing.seal.SealText;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The charm's screen. It has two views in one panel.
 *
 * <p>The main view shows, top to bottom: the title with the charm's on/off switch, one line saying what
 * the charm is doing, the preset buttons, the list of seals on this charm with an "Add a seal" button,
 * the editor for the selected seal, and Save / Undo / Done.
 *
 * <p>"Add a seal" swaps the middle of the panel for the stat picker: a search box, group buttons and every
 * stat the player can seal, with a description of the highlighted one. Picking a stat adds a seal at the
 * player's current value and goes back to the main view with that seal ready to edit.
 *
 * <p>Changes stay on the screen until Save sends them to the server.
 */
public class SealingScreen extends CompatScreen implements MenuAccess<SealingMenu>, AttributeList.Owner {
    static final int ROW_H = AttributeList.ITEM_H;
    static final int COL_BRASS = 0xFFE8C27A;
    static final int COL_TEXT = 0xFFE6E6E6;
    static final int COL_DIM = 0xFF9A9A9A;
    static final int COL_MUTED = 0xFF6E6E6E;
    static final int COL_PENDING = 0xFF7FD4FF;
    static final int COL_RULE = 0xFF3C3C3C;
    static final int COL_WARN = 0xFFE8A050;
    static final int COL_ERR = 0xFFFF6060;
    static final int COL_ON = 0xFF7FDB8A;
    private static final int COL_ON_FILL = 0xFF1F3A24;
    private static final int COL_PANEL = 0xF0181818;
    private static final int COL_FRAME = 0xFF5A5A5A;
    private static final int COL_HEADER = 0xFF242424;
    private static final int COL_DOCK = 0xFF141414;
    private static final int COL_CONFIRM = 0xFFC04040;
    private static final int[] TICKS = {0xFF5A9BD4, 0xFFC85050, 0xFF5AB46E, 0xFFE0A03A, 0xFFD9D96F, 0xFF9A6FD9, 0xFF7A7A7A};
    private static final int PAD = 8;
    private static final int MIN_W = 236;
    private static final int MAX_W = 360;
    private static final int FLASH_TICKS = 70;
    // Named, never numbered: 26.3 changed the numbers behind every key.
    private static final int KEY_ESC = InputConstants.KEY_ESCAPE;
    private static final int KEY_ENTER = InputConstants.KEY_RETURN;
    private static final int KEY_TAB = InputConstants.KEY_TAB;
    private static final int KEY_DELETE = InputConstants.KEY_DELETE;
    private static final int KEY_DOWN = InputConstants.KEY_DOWN;
    private static final int KEY_KP_ENTER = InputConstants.KEY_NUMPADENTER;
    private static final int KEY_F = InputConstants.KEY_F;
    private static final int KEY_S = InputConstants.KEY_S;

    private final SealingMenu menu;
    private SealRules rules = SealRules.DEFAULT;
    private boolean showIds;
    private final List<Row> all = new ArrayList<>();
    private final Map<Identifier, Row> byId = new HashMap<>();
    private final Map<Identifier, SealEntry> working = new HashMap<>();
    private final Map<Identifier, SealEntry> lastSaved = new HashMap<>();
    /** Seals added on this screen that have no limit yet. They show in the list but aren't saved. */
    private final Set<Identifier> blank = new LinkedHashSet<>();
    private View view = View.MAIN;
    @Nullable
    private Row selected;
    @Nullable
    private Row picked;
    private Unit unit = Unit.VALUE;
    @Nullable
    private SealCategory category;
    private String query = "";
    private boolean confirmingClose;
    private boolean syncing;
    private boolean started;
    private boolean lastActive;
    @Nullable
    private Component flash;
    private int flashColour;
    private int flashTicks;
    @Nullable
    private GuiEventListener pendingFocus;

    private ChipButton toggleButton;
    private String toggleTipFor;
    private boolean savedBeforeTurningOn;
    /** What the server last said is on the charm. Every answer is a new object, also when nothing changed. */
    private SealProfile seen = SealProfile.EMPTY;
    /** How many seals the last save sent, until the server answers. -1 when no answer is due. */
    private int awaitedSeals = -1;
    private final List<ChipButton> presetChips = new ArrayList<>();
    private ChipButton addButton;
    private AttributeList sealList;
    private ChipButton removeButton;
    private FilteredEditBox ceilingBox;
    private FilteredEditBox floorBox;
    private ChipButton unitChip;
    private ChipButton currentButton;
    private ChipButton allowChip;
    private ChipButton blockChip;
    private ChipButton backButton;
    private FilteredEditBox search;
    private ChipButton allChip;
    private final EnumMap<SealCategory, ChipButton> catChips = new EnumMap<>(SealCategory.class);
    private AttributeList pickList;
    private ChipButton saveButton;
    private ChipButton undoButton;
    private ChipButton doneButton;
    private final List<AbstractWidget> mainWidgets = new ArrayList<>();
    private final List<AbstractWidget> pickWidgets = new ArrayList<>();

    private int panelW;
    private int panelH;
    private int left;
    private int top;
    private int presetsY;
    private int presetsLabelW;
    private int sectionY;
    private int dockY;
    private int dockH;
    private int footerY;
    private int editorNameRight;

    public SealingScreen(SealingMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
    }

    @Override
    public SealingMenu getMenu() {
        return menu;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean isInGameUi() {
        return true;
    }

    static int tickColour(SealCategory category) {
        return TICKS[category.ordinal() % TICKS.length];
    }

    // ---- building the screen

    @Override
    protected void init() {
        if (!started) {
            started = true;
            CharmConfig.refreshClient();
            loadStats();
            seen = menu.profile();
            working.putAll(menu.profile().seals());
            lastSaved.putAll(menu.profile().seals());
            lastActive = menu.profile().active();
        }
        rules = SealRules.client();
        showIds = CharmConfig.get().client.showStatIds;
        mainWidgets.clear();
        pickWidgets.clear();
        presetChips.clear();
        catChips.clear();

        panelW = Clamp.of(width - 8, MIN_W, MAX_W);
        int inner = panelW - 2 * PAD;
        dockH = rules.allowFloors() ? 78 : 62;
        presetsLabelW = font.width(Component.translatable("charmofsealing.screen.presets")) + 6;
        List<Component> presetLabels = new ArrayList<>();
        for (CapabilitySeal preset : SealDefinitions.ALL) presetLabels.add(preset.label());
        int presetRows = flowRows(presetLabels, inner - presetsLabelW);
        int fixed = 20 + 14 + presetRows * 16 + 4 + 16 + 4 + dockH + 4 + 22;
        int available = Math.min(height - 8, 300);
        int rows = Clamp.of((available - fixed) / ROW_H, 3, 12);
        panelH = fixed + rows * ROW_H + 2;
        left = (width - panelW) / 2;
        top = Math.max(2, (height - panelH) / 2);
        presetsY = top + 36;
        sectionY = presetsY + presetRows * 16 + 4;
        footerY = top + panelH - 20;
        dockY = footerY - 4 - dockH;
        int listTop = sectionY + 15;
        int listBottom = dockY - 4;
        int L = left + PAD;
        int R = left + panelW - PAD;

        // Header: the on/off switch.
        // The button says what pressing it does; the word beside it says what the charm is doing now.
        int toggleW = Math.max(ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.turn_on")),
                ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.turn_off")));
        toggleButton = addRenderableWidget(new ChipButton(R - toggleW, top + 3, toggleW, 14, toggleLabel(), b -> toggleCharm()));
        toggleTipFor = null;
        refreshToggle();

        // Main view: presets, the seals list, the editor.
        int x = L + presetsLabelW;
        int y = presetsY;
        for (CapabilitySeal preset : SealDefinitions.ALL) {
            int w = ChipButton.widthFor(font, preset.label());
            if (x + w > R && x > L + presetsLabelW) {
                x = L + presetsLabelW;
                y += 16;
            }
            ChipButton chip = main(new ChipButton(x, y, w, 14, preset.label(), b -> togglePreset(preset)));
            presetChips.add(chip);
            x += w + 3;
        }
        Component addLabel = Component.translatable("charmofsealing.screen.add");
        int addW = ChipButton.widthFor(font, addLabel);
        addButton = main(new ChipButton(R - addW, sectionY - 3, addW, 14, addLabel, b -> openPicker()));
        addButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.add.tip")));
        sealList = main(new AttributeList(this, L, listTop, inner, listBottom - listTop,
                Component.translatable("charmofsealing.screen.seals")));

        Component removeLabel = Component.translatable("charmofsealing.screen.remove");
        int removeW = ChipButton.widthFor(font, removeLabel);
        // The editor: inside the dock, 5 pixels in from its border.
        int innerL = L + 5;
        int innerR = R - 5;
        removeButton = main(new ChipButton(innerR - removeW, dockY + 3, removeW, 14, removeLabel, b -> removeSelected()));
        removeButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.remove.tip")));
        int labelW = Math.max(font.width(Component.translatable("charmofsealing.screen.ceiling")),
                font.width(Component.translatable("charmofsealing.screen.floor"))) + 5;
        int boxX = innerL + labelW;
        int boxW = 52;
        Component currentLabel = Component.translatable("charmofsealing.screen.current");
        int currentW = ChipButton.widthFor(font, currentLabel);
        int unitW = Math.max(ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.unit.percent")),
                ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.unit.value")));
        int controlsY = dockY + 30;
        int currentX;
        int currentY;
        if (boxX + boxW + 3 + unitW + 3 + currentW <= innerR) {
            // Wide: [box] [unit] ... [Current] on one row.
            currentX = innerR - currentW;
            currentY = controlsY;
        } else {
            // Narrow: Current moves up next to Remove, and the box gives up some width for the unit button.
            currentX = innerR - removeW - 3 - currentW;
            currentY = dockY + 3;
            boxW = Clamp.of(innerR - unitW - 3 - boxX, 34, 52);
            unitW = Math.max(20, Math.min(unitW, innerR - (boxX + boxW + 3)));
        }
        editorNameRight = Math.min(currentY == controlsY ? innerR : currentX, removeButton.getX()) - 6;
        ceilingBox = main(new FilteredEditBox(font, boxX, controlsY, boxW, 14, Component.translatable("charmofsealing.screen.ceiling")));
        ceilingBox.setMaxLength(12);
        ceilingBox.setFilteredResponder(this::onCeilingTyped);
        unitChip = main(new ChipButton(boxX + boxW + 3, controlsY, unitW, 14, Component.empty(), b -> switchUnit()));
        currentButton = main(new ChipButton(currentX, currentY, currentW, 14, currentLabel, b -> sealAtCurrent()));
        floorBox = main(new FilteredEditBox(font, boxX, controlsY + 16, boxW, 14, Component.translatable("charmofsealing.screen.floor")));
        floorBox.setMaxLength(12);
        floorBox.setInputFilter(SealingScreen::isNumberPrefix);
        floorBox.setFilteredResponder(this::onFloorTyped);
        floorBox.setHint(Component.translatable("charmofsealing.screen.box.none"));
        floorBox.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.floor.tip")));
        Component allowLabel = Component.translatable("charmofsealing.screen.allowed");
        Component blockLabel = Component.translatable("charmofsealing.screen.blocked");
        int allowW = ChipButton.widthFor(font, allowLabel);
        allowChip = main(new ChipButton(innerL, controlsY, allowW, 14, allowLabel, b -> setBlocked(false)));
        blockChip = main(new ChipButton(innerL + allowW + 3, controlsY, ChipButton.widthFor(font, blockLabel), 14, blockLabel, b -> setBlocked(true)));
        allowChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.allowed.tip")));
        blockChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.blocked.tip")));

        // Picker view: back, search, groups, every stat.
        Component backLabel = Component.translatable("charmofsealing.screen.back");
        int backW = ChipButton.widthFor(font, backLabel);
        backButton = pick(new ChipButton(R - backW, top + 21, backW, 14, backLabel, b -> showMain()));
        backButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.back.tip")));
        int searchY = top + 38;
        search = pick(new FilteredEditBox(font, L, searchY, inner, 14, Component.translatable("charmofsealing.screen.search")));
        search.setMaxLength(64);
        search.setHint(Component.translatable("charmofsealing.screen.search.hint"));
        search.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.search.tip")));
        syncing = true;
        search.setValue(query);
        syncing = false;
        search.setFilteredResponder(s -> {
            if (syncing) return;
            query = s;
            refreshPicker(true);
        });
        List<Component> catLabels = new ArrayList<>();
        catLabels.add(Component.translatable("charmofsealing.screen.all"));
        for (SealCategory c : SealCategory.values()) catLabels.add(c.label());
        x = L;
        y = searchY + 18;
        for (int i = 0; i < catLabels.size(); i++) {
            int w = ChipButton.widthFor(font, catLabels.get(i));
            if (x + w > R && x > L) {
                x = L;
                y += 16;
            }
            ChipButton chip;
            if (i == 0) {
                chip = pick(new ChipButton(x, y, w, 14, catLabels.get(i), b -> setCategory(null)));
                allChip = chip;
            } else {
                SealCategory c = SealCategory.values()[i - 1];
                chip = pick(new ChipButton(x, y, w, 14, catLabels.get(i), b -> setCategory(c)));
                catChips.put(c, chip);
            }
            x += w + 3;
        }
        int pickTop = y + 18;
        pickList = pick(new AttributeList(this, L, pickTop, inner, Math.max(ROW_H * 2 + 2, listBottom - pickTop),
                Component.translatable("charmofsealing.screen.picker")));

        // Footer.
        Component saveLabel = Component.translatable("charmofsealing.screen.save");
        Component undoLabel = Component.translatable("charmofsealing.screen.undo");
        int saveW = Math.max(48, ChipButton.widthFor(font, saveLabel));
        int undoW = Math.max(48, ChipButton.widthFor(font, undoLabel));
        int doneW = Math.max(48, Math.max(ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.done")),
                ChipButton.widthFor(font, Component.translatable("charmofsealing.screen.discard"))));
        saveButton = addRenderableWidget(new ChipButton(L, footerY, saveW, 16, saveLabel, b -> save()));
        saveButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.save.tip")));
        undoButton = addRenderableWidget(new ChipButton(L + saveW + 3, footerY, undoW, 16, undoLabel, b -> undo()));
        undoButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.undo.tip")));
        doneButton = addRenderableWidget(new ChipButton(R - doneW, footerY, doneW, 16, Component.empty(), b -> onClose()));

        applyView();
        refreshSeals(false);
        refreshPicker(false);
        syncEditor();
        if (view == View.PICK) {
            setInitialFocus(search);
        } else if (selected != null && GuiCompat.isVisible(ceilingBox)) {
            setInitialFocus(ceilingBox);
        } else {
            setInitialFocus(sealList);
        }
    }

    /** Lists the stats that can be sealed under the server's rules. */
    private void loadStats() {
        all.clear();
        byId.clear();
        for (AttributeCatalog.Entry e : AttributeCatalog.forPlayer(minecraft.player)) {
            Row row = new Row(e);
            all.add(row);
            byId.put(e.id(), row);
        }
    }

    private <T extends AbstractWidget> T main(T widget) {
        mainWidgets.add(widget);
        return addRenderableWidget(widget);
    }

    private <T extends AbstractWidget> T pick(T widget) {
        pickWidgets.add(widget);
        return addRenderableWidget(widget);
    }

    /** How many rows of 16 pixels these buttons need when they wrap at this width. */
    private int flowRows(List<Component> labels, int avail) {
        int rows = 1;
        int x = 0;
        for (Component label : labels) {
            int w = ChipButton.widthFor(font, label);
            if (x + w > avail && x > 0) {
                rows++;
                x = 0;
            }
            x += w + 3;
        }
        return rows;
    }

    private void applyView() {
        boolean main = view == View.MAIN;
        for (AbstractWidget w : mainWidgets) GuiCompat.setVisible(w, main);
        for (AbstractWidget w : pickWidgets) GuiCompat.setVisible(w, !main);
    }

    private void showMain() {
        view = View.MAIN;
        applyView();
        refreshSeals(false);
        syncEditor();
        focusLater(selected != null && GuiCompat.isVisible(ceilingBox) ? ceilingBox : sealList);
    }

    private void openPicker() {
        // A new search each time: typing would otherwise add to the last one and find nothing.
        search.setValue("");
        view = View.PICK;
        confirmingClose = false;
        applyView();
        refreshPicker(true);
        syncEditor();
        focusLater(search);
    }

    /** Focuses a widget now, and again after a mouse click finishes (the click would otherwise focus the button). */
    private void focusLater(GuiEventListener target) {
        setFocused(target);
        pendingFocus = target;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        pendingFocus = null;
        boolean handled = super.mouseClicked(event, doubleClick);
        if (pendingFocus != null) {
            setFocused(pendingFocus);
            pendingFocus = null;
        }
        return handled;
    }

    // ---- the seals list and the picker

    /** Rebuilds the seals list: every stat with a seal or a blank seal, by group then name. */
    private void refreshSeals(boolean toTop) {
        List<Row> rows = new ArrayList<>();
        for (Row r : all) {
            if (working.containsKey(r.entry.id()) || blank.contains(r.entry.id())) rows.add(r);
        }
        rows.sort(Comparator.<Row, Integer>comparing(r -> r.entry.category().ordinal()).thenComparing(r -> r.lowName));
        if (selected != null && !rows.contains(selected)) selected = null;
        List<AttributeList.Line> lines = new ArrayList<>();
        for (Row r : rows) lines.add(AttributeList.Line.of(r));
        sealList.setLines(lines, selected, toTop);
        updatePresetChips();
    }

    private void refreshPicker(boolean toTop) {
        String q = query.trim().toLowerCase(Locale.ROOT);
        String ns = null;
        boolean onlySealed = false;
        StringBuilder rest = new StringBuilder();
        for (String token : q.split("\\s+")) {
            if (token.startsWith("@") && token.length() > 1) ns = token.substring(1);
            else if (token.equals("!")) onlySealed = true;
            else if (!token.isEmpty()) rest.append(token).append(' ');
        }
        String words = rest.toString().trim();
        Map<SealCategory, List<Row>> groups = new EnumMap<>(SealCategory.class);
        int matches = 0;
        for (Row r : all) {
            if (category != null && r.entry.category() != category) continue;
            if (onlySealed && !isListed(r)) continue;
            if (ns != null && !r.lowNs.contains(ns) && !r.lowMod.contains(ns)) continue;
            if (!words.isEmpty() && !r.matches(words)) continue;
            groups.computeIfAbsent(r.entry.category(), c -> new ArrayList<>()).add(r);
            matches++;
        }
        List<AttributeList.Line> lines = new ArrayList<>();
        boolean headers = groups.size() > 1;
        for (Map.Entry<SealCategory, List<Row>> group : groups.entrySet()) {
            group.getValue().sort(Comparator.comparing(r -> r.lowName));
            if (headers) {
                lines.add(AttributeList.Line.header(Component.translatable("charmofsealing.screen.group",
                        group.getKey().label(), group.getValue().size())));
            }
            for (Row r : group.getValue()) lines.add(AttributeList.Line.of(r));
        }
        if (picked != null && !lines.contains(AttributeList.Line.of(picked))) picked = null;
        pickList.setLines(lines, picked, toTop);
        allChip.lit = category == null;
        for (SealCategory c : SealCategory.values()) {
            ChipButton chip = catChips.get(c);
            chip.lit = category == c;
            int count = 0;
            for (Row r : all) {
                if (r.entry.category() == c) count++;
            }
            chip.active = count > 0;
            chip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.group.tip", count, c.label())));
        }
        pickCount = matches;
    }

    private int pickCount;

    private void setCategory(@Nullable SealCategory c) {
        category = category == c ? null : c;
        refreshPicker(true);
    }

    private boolean isListed(Row r) {
        return working.containsKey(r.entry.id()) || blank.contains(r.entry.id());
    }

    @Override
    public void onSelect(AttributeList list, AttributeList.Line line) {
        if (line.row() == null) return;
        if (list == sealList) {
            if (line.row() != selected) {
                selected = line.row();
                unit = unitOf(selected);
                confirmingClose = false;
                syncEditor();
            }
        } else {
            picked = line.row();
        }
    }

    @Override
    public void onActivate(AttributeList list, AttributeList.Line line) {
        Row row = line.row();
        if (row == null) return;
        if (list == sealList) {
            if (GuiCompat.isVisible(ceilingBox)) focusLater(ceilingBox);
            return;
        }
        addSeal(row);
    }

    /** Adds a seal for this stat at the player's current value (or blocked, for an on/off ability) and edits it. */
    private void addSeal(Row row) {
        boolean existed = isListed(row);
        if (!existed) {
            if (row.entry.isBoolean()) {
                put(row, SealEntry.ofCeiling(0.0));
            } else {
                put(row, SealEntry.ofCeiling(round6(Clamp.of(unsealed(row), row.entry.min(), row.entry.max()))));
            }
            say(Component.translatable("charmofsealing.screen.flash.added", row.name), COL_PENDING);
        }
        selected = row;
        unit = unitOf(row);
        view = View.MAIN;
        applyView();
        refreshSeals(false);
        syncEditor();
        focusLater(GuiCompat.isVisible(ceilingBox) ? ceilingBox : sealList);
    }

    @Override
    public void drawLine(GuiGraphicsExtractor g, AttributeList list, AttributeList.Line line, int x, int top, int right,
                         boolean hovered, boolean isSelected, int mouseX, int mouseY) {
        int textY = top + 3;
        if (line.header() != null) {
            g.fill(x, top, right, top + ROW_H, 0x14FFFFFF);
            g.text(font, font.plainSubstrByWidth(line.header().getString(), right - x - 8), x + 4, textY, COL_BRASS, false);
            return;
        }
        Row row = line.row();
        if (row == null) return;
        if (isSelected) {
            g.fill(x, top, right, top + ROW_H, 0x30E8C27A);
            g.outline(x, top, right - x, ROW_H, COL_BRASS);
        } else if (hovered) {
            g.fill(x, top, right, top + ROW_H, 0x1CFFFFFF);
        }
        g.fill(x + 1, top + 2, x + 3, top + ROW_H - 2, tickColour(row.entry.category()));
        String rightText;
        int rightColour;
        Component tip = null;
        if (list == sealList) {
            SealEntry seal = sealOf(row);
            boolean pending = isPending(row);
            if (seal.isEmpty()) {
                rightText = Component.translatable("charmofsealing.screen.no_limit").getString();
                rightColour = COL_WARN;
            } else {
                rightText = SealText.rule(seal, row.entry.isBoolean()).getString();
                rightColour = isHolding(row) ? COL_BRASS : COL_DIM;
            }
            if (pending) {
                rightText = "• " + rightText;
                rightColour = COL_PENDING;
            }
            if (hovered) tip = outcome(row).text;
        } else {
            if (isListed(row)) {
                rightText = Component.translatable("charmofsealing.screen.sealed").getString();
                rightColour = COL_BRASS;
            } else {
                rightText = row.entry.isBoolean() ? "" : SealText.number(unsealed(row));
                rightColour = COL_DIM;
            }
        }
        int maxRight = Math.max(24, (right - x) / 2);
        rightText = font.plainSubstrByWidth(rightText, maxRight);
        int rightW = font.width(rightText);
        g.text(font, rightText, right - 4 - rightW, textY, rightColour, false);
        int nameLeft = x + 6;
        int nameRoom = right - 4 - rightW - 6 - nameLeft;
        String name = font.plainSubstrByWidth(row.name, Math.max(10, nameRoom));
        g.text(font, name, nameLeft, textY, COL_TEXT, false);
        boolean cut = name.length() < row.name.length();
        if (showIds) {
            int idLeft = nameLeft + font.width(name) + 5;
            int idRoom = right - 4 - rightW - 6 - idLeft;
            if (idRoom >= 20) g.text(font, font.plainSubstrByWidth(row.entry.id().toString(), idRoom), idLeft, textY, COL_MUTED, false);
        }
        if (hovered && cut && tip == null) tip = Component.literal(row.name);
        if (tip != null) tooltip(g, tip, mouseX, mouseY);
    }

    // ---- presets

    private List<Row> rowsOf(CapabilitySeal preset) {
        List<Row> out = new ArrayList<>();
        for (Identifier id : preset.attributes()) {
            Row r = byId.get(id);
            if (r != null) out.add(r);
        }
        return out;
    }

    /** Whether every one of the preset's stats has a seal. One stat on its own doesn't count. */
    private boolean presetSealed(CapabilitySeal preset) {
        List<Row> rows = rowsOf(preset);
        if (rows.isEmpty()) return false;
        for (Row r : rows) {
            if (!isListed(r)) return false;
        }
        return true;
    }

    private int presetListed(CapabilitySeal preset) {
        int n = 0;
        for (Row r : rowsOf(preset)) {
            if (isListed(r)) n++;
        }
        return n;
    }

    private void updatePresetChips() {
        for (int i = 0; i < presetChips.size(); i++) {
            CapabilitySeal preset = SealDefinitions.ALL.get(i);
            ChipButton chip = presetChips.get(i);
            List<Row> rows = rowsOf(preset);
            boolean sealed = presetSealed(preset);
            chip.lit = sealed;
            chip.active = !rows.isEmpty();
            MutableComponent tip = preset.description().copy();
            if (rows.isEmpty()) {
                tip.append("\n").append(Component.translatable("charmofsealing.screen.preset.none"));
            } else if (sealed) {
                tip.append("\n").append(Component.translatable("charmofsealing.screen.preset.remove"));
            } else {
                int listed = presetListed(preset);
                tip.append("\n").append(listed == 0
                        ? Component.translatable("charmofsealing.screen.preset.add")
                        : Component.translatable("charmofsealing.screen.preset.partial", listed, rows.size()));
            }
            chip.setTooltip(Tooltip.create(tip));
        }
    }

    /** Seals a preset's stats at the player's base values, or removes them when the preset is already sealed. */
    private void togglePreset(CapabilitySeal preset) {
        List<Row> rows = rowsOf(preset);
        if (rows.isEmpty()) return;
        confirmingClose = false;
        if (presetSealed(preset)) {
            for (Row r : rows) {
                working.remove(r.entry.id());
                blank.remove(r.entry.id());
            }
            recomputeDirty();
            refreshSeals(false);
            syncEditor();
            say(Component.translatable("charmofsealing.screen.flash.preset_removed", preset.label()), COL_PENDING);
            return;
        }
        int added = 0;
        for (Row r : rows) {
            // Keep a seal already set on one of the preset's stats; only fill in the missing ones.
            if (isListed(r)) continue;
            added++;
            AttributeInstance inst = minecraft.player.getAttribute(r.entry.holder());
            double base = inst == null ? 0.0 : inst.getBaseValue();
            double cap = r.entry.isBoolean() ? 0.0 : Clamp.of(base, r.entry.min(), r.entry.max());
            working.put(r.entry.id(), SealEntry.ofCeiling(cap));
            blank.remove(r.entry.id());
        }
        selected = rows.get(0);
        unit = unitOf(selected);
        recomputeDirty();
        refreshSeals(false);
        syncEditor();
        say(Component.translatable("charmofsealing.screen.flash.preset_added", preset.label(), added), COL_PENDING);
    }

    // ---- values

    SealEntry sealOf(Row row) {
        return working.getOrDefault(row.entry.id(), SealEntry.EMPTY);
    }

    boolean isPending(Row row) {
        return !Objects.equals(working.get(row.entry.id()), lastSaved.get(row.entry.id())) || blank.contains(row.entry.id());
    }

    /** The stat's value without this charm's seal. */
    double unsealed(Row row) {
        AttributeInstance inst = minecraft.player.getAttribute(row.entry.holder());
        return inst == null ? 0.0 : SealingEnforcer.withoutSeal(inst, row.entry.id()).getValue();
    }

    /** Whether the seal changes the stat right now: the charm is on and the value is past the limit. */
    private boolean isHolding(Row row) {
        return menu.profile().active() && target(row, sealOf(row)).isPresent();
    }

    /** The value the seal pulls the stat to, if it's past the limit now. */
    private Optional<Double> target(Row row, SealEntry seal) {
        return seal.target(unsealed(row));
    }

    private static double round6(double v) {
        return Double.isFinite(v) ? Double.parseDouble(SealText.number(v)) : v;
    }

    private void put(Row row, SealEntry entry) {
        Identifier id = row.entry.id();
        if (entry.isEmpty()) {
            working.remove(id);
            blank.add(id);
        } else {
            working.put(id, entry);
            blank.remove(id);
        }
        confirmingClose = false;
        recomputeDirty();
        refreshSeals(false);
    }

    private boolean dirty() {
        return !working.equals(lastSaved);
    }

    private int unsavedCount() {
        Set<Identifier> ids = new HashSet<>(working.keySet());
        ids.addAll(lastSaved.keySet());
        int n = 0;
        for (Identifier id : ids) {
            if (!Objects.equals(working.get(id), lastSaved.get(id))) n++;
        }
        return n;
    }

    private void recomputeDirty() {
        if (saveButton == null) return;
        boolean dirty = dirty();
        saveButton.active = dirty;
        saveButton.lit = dirty;
        undoButton.active = dirty || !blank.isEmpty();
    }

    // ---- the editor

    private Unit unitOf(Row row) {
        return sealOf(row).ratio().isPresent() ? Unit.PERCENT : Unit.VALUE;
    }

    private void syncEditor() {
        boolean has = view == View.MAIN && selected != null && !confirmingClose;
        boolean bool = has && selected.entry.isBoolean();
        boolean numeric = has && !bool;
        GuiCompat.setVisible(removeButton, has);
        GuiCompat.setVisible(ceilingBox, numeric);
        GuiCompat.setVisible(unitChip, numeric);
        GuiCompat.setVisible(currentButton, numeric);
        GuiCompat.setVisible(floorBox, numeric && rules.allowFloors());
        GuiCompat.setVisible(allowChip, bool);
        GuiCompat.setVisible(blockChip, bool);
        recomputeDirty();
        doneButton.setMessage(Component.translatable(confirmingClose ? "charmofsealing.screen.discard" : "charmofsealing.screen.done"));
        doneButton.lit = confirmingClose;
        doneButton.setTooltip(Tooltip.create(Component.translatable(confirmingClose
                ? "charmofsealing.screen.discard.tip" : "charmofsealing.screen.done.tip")));
        if (!has) return;
        SealEntry seal = sealOf(selected);
        if (bool) {
            boolean blocked = seal.ceiling().isPresent();
            allowChip.lit = !blocked;
            blockChip.lit = blocked;
            return;
        }
        double u = unsealed(selected);
        unitChip.setMessage(Component.translatable(unit == Unit.VALUE ? "charmofsealing.screen.unit.value" : "charmofsealing.screen.unit.percent"));
        unitChip.setTooltip(Tooltip.create(Component.translatable(unit == Unit.VALUE
                ? "charmofsealing.screen.unit.value.tip" : "charmofsealing.screen.unit.percent.tip")));
        currentButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.current.tip", SealText.number(u))));
        syncing = true;
        if (unit == Unit.VALUE) {
            ceilingBox.setInputFilter(SealingScreen::isNumberPrefix);
            ceilingBox.setHint(Component.translatable("charmofsealing.screen.box.none"));
            ceilingBox.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.ceiling.tip")));
            ceilingBox.setValue(seal.ceiling().map(SealText::number).orElse(""));
        } else {
            ceilingBox.setInputFilter(s -> s.isEmpty() || s.matches("\\d{0,3}(\\.\\d{0,2})?"));
            ceilingBox.setHint(Component.translatable("charmofsealing.screen.box.percent"));
            ceilingBox.setTooltip(Tooltip.create(Component.translatable("charmofsealing.screen.ceiling.percent.tip")));
            ceilingBox.setValue(seal.ratio().map(SealText::percent).orElse(""));
        }
        ceilingBox.setTextColor(COL_TEXT);
        floorBox.setValue(seal.floor().map(SealText::number).orElse(""));
        floorBox.setTextColor(COL_TEXT);
        syncing = false;
    }

    private static boolean isNumberPrefix(String s) {
        return s.isEmpty() || s.equals("-") || s.matches("-?\\d*\\.?\\d*");
    }

    private static boolean isBlankNumber(String s) {
        return s.isEmpty() || s.equals("-") || s.equals(".") || s.equals("-.");
    }

    private static Optional<Double> parse(String s) {
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? Optional.of(v) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }

    private void onCeilingTyped(String text) {
        if (syncing || selected == null || selected.entry.isBoolean()) return;
        SealEntry seal = sealOf(selected);
        if (unit == Unit.VALUE) {
            if (isBlankNumber(text)) {
                put(selected, seal.withCeiling(Optional.empty()).withRatio(Optional.empty()));
                ceilingBox.setTextColor(COL_TEXT);
                return;
            }
            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) return;
            double v = Clamp.of(parsed.get(), selected.entry.min(), selected.entry.max());
            put(selected, seal.withCeiling(Optional.of(v)).withRatio(Optional.empty()));
            ceilingBox.setTextColor(v == parsed.get() ? COL_TEXT : COL_WARN);
        } else {
            if (text.isEmpty()) {
                put(selected, seal.withCeiling(Optional.empty()).withRatio(Optional.empty()));
                ceilingBox.setTextColor(COL_TEXT);
                return;
            }
            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) return;
            double pct = parsed.get();
            if (pct >= 1.0 && pct <= 100.0) {
                put(selected, seal.withRatio(Optional.of(pct / 100.0)).withCeiling(Optional.empty()));
                ceilingBox.setTextColor(COL_TEXT);
            } else {
                ceilingBox.setTextColor(COL_ERR);
            }
        }
    }

    private void onFloorTyped(String text) {
        if (syncing || selected == null || selected.entry.isBoolean() || !rules.allowFloors()) return;
        SealEntry seal = sealOf(selected);
        if (isBlankNumber(text)) {
            put(selected, seal.withFloor(Optional.empty()));
            floorBox.setTextColor(COL_TEXT);
            return;
        }
        Optional<Double> parsed = parse(text);
        if (parsed.isEmpty()) return;
        double v = Clamp.of(parsed.get(), selected.entry.min(), selected.entry.max());
        put(selected, seal.withFloor(Optional.of(v)));
        floorBox.setTextColor(v == parsed.get() ? COL_TEXT : COL_WARN);
    }

    /** Switches between an exact value and a percentage of normal, converting the limit with today's normal value. */
    private void switchUnit() {
        if (selected == null || selected.entry.isBoolean()) return;
        Unit target = unit == Unit.VALUE ? Unit.PERCENT : Unit.VALUE;
        SealEntry seal = sealOf(selected);
        double u = unsealed(selected);
        Optional<Double> cap = seal.effectiveCeiling(u);
        if (cap.isPresent()) {
            if (u <= 0.0) {
                say(Component.translatable("charmofsealing.screen.flash.cannot_convert", SealText.number(u)), COL_WARN);
                return;
            }
            if (target == Unit.PERCENT) {
                double pct = Clamp.of(Math.round(cap.get() / u * 1000.0) / 10.0, 1.0, 100.0);
                put(selected, seal.withRatio(Optional.of(pct / 100.0)).withCeiling(Optional.empty()));
            } else {
                put(selected, seal.withCeiling(Optional.of(round6(cap.get()))).withRatio(Optional.empty()));
            }
        }
        unit = target;
        syncEditor();
    }

    private void sealAtCurrent() {
        if (selected == null || selected.entry.isBoolean()) return;
        unit = Unit.VALUE;
        double u = round6(Clamp.of(unsealed(selected), selected.entry.min(), selected.entry.max()));
        put(selected, sealOf(selected).withCeiling(Optional.of(u)).withRatio(Optional.empty()));
        syncEditor();
    }

    private void setBlocked(boolean blocked) {
        if (selected == null) return;
        put(selected, blocked ? SealEntry.ofCeiling(0.0) : SealEntry.EMPTY);
        syncEditor();
    }

    private void removeSelected() {
        if (selected == null) return;
        Row row = selected;
        working.remove(row.entry.id());
        blank.remove(row.entry.id());
        selected = null;
        confirmingClose = false;
        recomputeDirty();
        refreshSeals(false);
        syncEditor();
        say(Component.translatable("charmofsealing.screen.flash.removed", row.name), COL_PENDING);
        focusLater(sealList);
    }

    // ---- saving and the switch

    private void save() {
        if (!dirty()) {
            if (!blank.isEmpty()) {
                blank.clear();
                refreshSeals(false);
                syncEditor();
            }
            return;
        }
        CharmOfSealing.platform.sendToServer(new UpdateSealsPayload(menu.hand(), new HashMap<>(working)));
        lastSaved.clear();
        lastSaved.putAll(working);
        awaitedSeals = working.size();
        int dropped = blank.size();
        blank.clear();
        confirmingClose = false;
        refreshSeals(false);
        syncEditor();
        Component msg = Component.translatable("charmofsealing.screen.flash.saved", working.size());
        if (dropped > 0) msg = msg.copy().append(" ").append(Component.translatable("charmofsealing.screen.flash.saved_blank", dropped));
        say(msg, COL_ON);
    }

    /**
     * Takes over what the server has on the charm. It can differ from what was sent: the server leaves out
     * stats its config doesn't allow. Changes made here since the last save stay.
     */
    private void followCharm() {
        seen = menu.profile();
        Map<Identifier, SealEntry> onCharm = seen.seals();
        Set<Identifier> ids = new HashSet<>(lastSaved.keySet());
        ids.addAll(onCharm.keySet());
        for (Identifier id : ids) {
            if (!Objects.equals(working.get(id), lastSaved.get(id))) continue;
            if (onCharm.containsKey(id)) working.put(id, onCharm.get(id));
            else working.remove(id);
        }
        boolean changed = !lastSaved.equals(onCharm);
        lastSaved.clear();
        lastSaved.putAll(onCharm);
        if (awaitedSeals >= 0 && awaitedSeals != onCharm.size()) {
            say(Component.translatable("charmofsealing.screen.flash.saved", onCharm.size()), COL_WARN);
        }
        awaitedSeals = -1;
        if (!changed) return;
        refreshSeals(false);
        syncEditor();
    }

    /** The server's config was reloaded while the screen is open: list the stats it allows now and lay the screen out again. */
    private void followRules() {
        loadStats();
        selected = selected == null ? null : byId.get(selected.entry.id());
        picked = picked == null ? null : byId.get(picked.entry.id());
        rebuildWidgets();
    }

    private void undo() {
        working.clear();
        working.putAll(lastSaved);
        blank.clear();
        confirmingClose = false;
        recomputeDirty();
        refreshSeals(false);
        if (selected != null) unit = unitOf(selected);
        syncEditor();
        say(Component.translatable("charmofsealing.screen.flash.undone"), COL_DIM);
    }

    private void toggleCharm() {
        // Turning the charm on means "use these seals", so any unsaved changes are saved first.
        if (!menu.profile().active() && dirty()) {
            save();
            savedBeforeTurningOn = true;
        }
        CharmOfSealing.platform.sendToServer(new ToggleCharmPayload(menu.hand()));
    }

    private Component toggleLabel() {
        return Component.translatable(menu.profile().active() ? "charmofsealing.screen.turn_off" : "charmofsealing.screen.turn_on");
    }

    private Component stateLabel() {
        return Component.translatable(menu.profile().active() ? "charmofsealing.screen.on" : "charmofsealing.screen.off");
    }

    /** Keeps the on/off button's words and tooltip in step with the charm and the unsaved changes. */
    private void refreshToggle() {
        if (toggleButton == null) return;
        boolean active = menu.profile().active();
        toggleButton.setMessage(toggleLabel());
        String tipKey = active ? "charmofsealing.screen.toggle.tip.on"
                : dirty() ? "charmofsealing.screen.toggle.tip.off_unsaved" : "charmofsealing.screen.toggle.tip.off";
        if (!tipKey.equals(toggleTipFor)) {
            toggleTipFor = tipKey;
            toggleButton.setTooltip(Tooltip.create(Component.translatable(tipKey)));
        }
    }

    private void say(Component message, int colour) {
        flash = message;
        flashColour = colour;
        flashTicks = FLASH_TICKS;
    }

    // ---- screen lifecycle

    @Override
    public void tick() {
        super.tick();
        if (!minecraft.player.isAlive() || minecraft.player.isRemoved()) {
            minecraft.player.closeContainer();
            return;
        }
        if (flashTicks > 0 && --flashTicks == 0) flash = null;
        if (!SealRules.client().equals(rules)) followRules();
        if (menu.profile() != seen) followCharm();
        boolean active = menu.profile().active();
        if (active != lastActive) {
            lastActive = active;
            String key = !active ? "charmofsealing.screen.flash.off"
                    : savedBeforeTurningOn ? "charmofsealing.screen.flash.saved_on" : "charmofsealing.screen.flash.on";
            savedBeforeTurningOn = false;
            say(Component.translatable(key), active ? COL_ON : COL_DIM);
        }
        refreshToggle();
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void onClose() {
        if (dirty() && !confirmingClose) {
            confirmingClose = true;
            if (view == View.PICK) {
                view = View.MAIN;
                applyView();
            }
            syncEditor();
            setFocused(saveButton);
            return;
        }
        minecraft.player.closeContainer();
        super.onClose();
    }

    @Override
    public void removed() {
        super.removed();
        if (minecraft.player != null) menu.removed(minecraft.player);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int key = event.key();
        boolean inBox = getFocused() instanceof EditBox b && b.canConsumeInput();
        if (key == KEY_ESC) {
            if (confirmingClose) {
                confirmingClose = false;
                syncEditor();
                return true;
            }
            if (view == View.PICK) {
                showMain();
                return true;
            }
            if (inBox) {
                setFocused(sealList);
                return true;
            }
            onClose();
            return true;
        }
        if (key == KEY_S && event.hasControlDown()) {
            save();
            return true;
        }
        if (key == KEY_F && event.hasControlDown()) {
            openPicker();
            return true;
        }
        if (view == View.PICK && getFocused() == search && (key == KEY_ENTER || key == KEY_KP_ENTER)) {
            AttributeList.Line first = pickList.firstRow();
            if (first != null && first.row() != null) addSeal(first.row());
            return true;
        }
        if (view == View.PICK && getFocused() == search && key == KEY_DOWN) {
            setFocused(pickList);
            if (pickList.selected() == null) {
                AttributeList.Line first = pickList.firstRow();
                if (first != null) {
                    pickList.select(first);
                    onSelect(pickList, first);
                }
            }
            return true;
        }
        if (view == View.MAIN && getFocused() == ceilingBox && (key == KEY_ENTER || key == KEY_KP_ENTER)) {
            setFocused(sealList);
            return true;
        }
        if (!inBox && key == KEY_DELETE && view == View.MAIN && selected != null) {
            removeSelected();
            return true;
        }
        if (!inBox) {
            if (super.keyPressed(event)) return true;
            if (minecraft.options.keyInventory.matches(event)) {
                onClose();
                return true;
            }
            return false;
        }
        if (key == KEY_TAB) return super.keyPressed(event);
        EditBox box = (EditBox) getFocused();
        return box.keyPressed(event) || box.canConsumeInput();
    }

    // ---- drawing

    @Override
    protected void drawBackground(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = left;
        int y = top;
        int W = panelW;
        g.fill(x, y, x + W, y + panelH, COL_PANEL);
        g.outline(x, y, W, panelH, COL_FRAME);
        g.fill(x + 1, y + 1, x + W - 1, y + 20, COL_HEADER);
        g.fill(x + 1, y + 20, x + W - 1, y + 21, COL_RULE);
        g.fill(x + PAD, dockY, x + W - PAD, dockY + dockH, COL_DOCK);
        g.outline(x + PAD, dockY, W - 2 * PAD, dockH, confirmingClose ? COL_CONFIRM : COL_RULE);
        g.fill(x + 1, footerY - 3, x + W - 1, footerY - 2, COL_RULE);
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int L = left + PAD;
        int R = left + panelW - PAD;
        Component state = stateLabel();
        int stateX = toggleButton.getX() - 6 - font.width(state);
        g.text(font, state, stateX, top + 7, menu.profile().active() ? COL_ON : COL_DIM, false);
        g.text(font, font.plainSubstrByWidth(title.getString(), stateX - L - 8), L, top + 7, COL_BRASS, false);
        if (view == View.MAIN) {
            drawStatus(g, L, R, mouseX, mouseY);
            g.text(font, Component.translatable("charmofsealing.screen.presets"), L, presetsY + 3, COL_MUTED, false);
            int count = 0;
            for (Row r : all) {
                if (isListed(r)) count++;
            }
            String heading = Component.translatable("charmofsealing.screen.seals_heading", count).getString();
            g.text(font, font.plainSubstrByWidth(heading, addButton.getX() - L - 6), L, sectionY, COL_TEXT, false);
            if (sealList.isEmpty()) {
                int cy = sealList.getY() + sealList.getHeight() / 2 - 9;
                centered(g, Component.translatable("charmofsealing.screen.empty1"), cy, COL_DIM);
                centered(g, Component.translatable("charmofsealing.screen.empty2"), cy + 11, COL_MUTED);
            }
            drawEditor(g, L, R, mouseX, mouseY);
        } else {
            g.text(font, font.plainSubstrByWidth(Component.translatable("charmofsealing.screen.pick_title").getString(), backButton.getX() - L - 6),
                    L, top + 24, COL_TEXT, false);
            if (pickList.isEmpty()) {
                centered(g, Component.translatable("charmofsealing.screen.pick_empty"), pickList.getY() + pickList.getHeight() / 2 - 4, COL_DIM);
            }
            drawPickInfo(g, L, R, mouseX, mouseY);
        }
        drawFooter(g, mouseX, mouseY);
    }

    private void drawStatus(GuiGraphicsExtractor g, int L, int R, int mouseX, int mouseY) {
        boolean active = menu.profile().active();
        int saved = lastSaved.size();
        int holding = 0;
        for (Row r : all) {
            if (lastSaved.containsKey(r.entry.id()) && active && target(r, lastSaved.get(r.entry.id())).isPresent()) holding++;
        }
        Component text;
        if (!active) {
            text = Component.translatable("charmofsealing.screen.status.off");
        } else if (saved == 0) {
            text = Component.translatable("charmofsealing.screen.status.on_empty");
        } else {
            text = Component.translatable("charmofsealing.screen.status.on", holding, saved);
        }
        MutableComponent tip = Component.translatable(active ? "charmofsealing.screen.status.on.tip" : "charmofsealing.screen.status.off.tip");
        if (rules.charmSlotOnly()) {
            tip.append("\n").append(Component.translatable("charmofsealing.screen.status.slot_only"));
        }
        String line = text.getString();
        if (rules.charmSlotOnly()) {
            String withSlot = line + " " + Component.translatable("charmofsealing.screen.status.slot_short").getString();
            if (font.width(withSlot) <= R - L) line = withSlot;
        }
        trimmed(g, line, L, top + 24, R - L, active ? COL_ON : COL_DIM, mouseX, mouseY, tip);
    }

    private void drawEditor(GuiGraphicsExtractor g, int L, int R, int mouseX, int mouseY) {
        int y = dockY;
        int innerL = L + 5;
        int innerR = R - 5;
        if (confirmingClose) {
            g.text(font, Component.translatable("charmofsealing.screen.confirm1"), innerL, y + 8, 0xFFFFC0C0, false);
            trimmed(g, Component.translatable("charmofsealing.screen.confirm2").getString(), innerL, y + 22, innerR - innerL, COL_DIM, mouseX, mouseY, null);
            trimmed(g, Component.translatable("charmofsealing.screen.confirm3").getString(), innerL, y + 34, innerR - innerL, COL_MUTED, mouseX, mouseY, null);
            return;
        }
        if (selected == null) {
            trimmed(g, Component.translatable("charmofsealing.screen.editor.empty1").getString(), innerL, y + 8, innerR - innerL, COL_DIM, mouseX, mouseY, null);
            trimmed(g, Component.translatable("charmofsealing.screen.editor.empty2").getString(), innerL, y + 20, innerR - innerL, COL_MUTED, mouseX, mouseY, null);
            trimmed(g, Component.translatable("charmofsealing.screen.editor.empty3").getString(), innerL, y + 32, innerR - innerL, COL_MUTED, mouseX, mouseY, null);
            return;
        }
        Row row = selected;
        int nameRight = editorNameRight;
        String name = font.plainSubstrByWidth(row.name, nameRight - innerL);
        g.text(font, name, innerL, y + 6, COL_BRASS, false);
        if (showIds) {
            int idLeft = innerL + font.width(name) + 5;
            if (nameRight - idLeft >= 20) {
                g.text(font, font.plainSubstrByWidth(row.entry.id().toString(), nameRight - idLeft), idLeft, y + 6, COL_MUTED, false);
            }
        }
        trimmed(g, row.entry.description().getString(), innerL, y + 18, innerR - innerL, COL_DIM, mouseX, mouseY, row.entry.description());
        if (!row.entry.isBoolean()) {
            g.text(font, Component.translatable("charmofsealing.screen.ceiling"), innerL, y + 33, COL_TEXT, false);
            if (rules.allowFloors()) {
                g.text(font, Component.translatable("charmofsealing.screen.floor"), innerL, y + 49, COL_TEXT, false);
            }
        }
        Outcome outcome = outcome(row);
        int resultY = y + dockH - 13;
        trimmed(g, outcome.text.getString(), innerL, resultY, innerR - innerL, outcome.colour, mouseX, mouseY, outcome.detail);
    }

    private void drawPickInfo(GuiGraphicsExtractor g, int L, int R, int mouseX, int mouseY) {
        int y = dockY;
        int innerL = L + 5;
        int innerR = R - 5;
        Row row = picked;
        if (row == null) {
            trimmed(g, Component.translatable("charmofsealing.screen.pick.info1", pickCount).getString(), innerL, y + 8, innerR - innerL, COL_DIM, mouseX, mouseY, null);
            trimmed(g, Component.translatable("charmofsealing.screen.pick.info2").getString(), innerL, y + 20, innerR - innerL, COL_MUTED, mouseX, mouseY, null);
            trimmed(g, Component.translatable("charmofsealing.screen.pick.info3").getString(), innerL, y + 32, innerR - innerL, COL_MUTED, mouseX, mouseY, null);
            return;
        }
        String name = font.plainSubstrByWidth(row.name, innerR - innerL);
        g.text(font, name, innerL, y + 6, COL_BRASS, false);
        if (showIds) {
            int idLeft = innerL + font.width(name) + 5;
            if (innerR - idLeft >= 20) g.text(font, font.plainSubstrByWidth(row.entry.id().toString(), innerR - idLeft), idLeft, y + 6, COL_MUTED, false);
        }
        trimmed(g, row.entry.description().getString(), innerL, y + 18, innerR - innerL, COL_DIM, mouseX, mouseY, row.entry.description());
        String now = row.entry.isBoolean()
                ? Component.translatable("charmofsealing.screen.pick.ability").getString()
                : Component.translatable("charmofsealing.screen.pick.now", SealText.number(unsealed(row))).getString();
        trimmed(g, now, innerL, y + 30, innerR - innerL, COL_TEXT, mouseX, mouseY, null);
        String action = Component.translatable(isListed(row) ? "charmofsealing.screen.pick.edit" : "charmofsealing.screen.pick.add").getString();
        trimmed(g, action, innerL, y + dockH - 13, innerR - innerL, COL_PENDING, mouseX, mouseY, null);
    }

    private void drawFooter(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int from = undoButton.getX() + undoButton.getWidth() + 6;
        int to = doneButton.getX() - 6;
        if (to - from < 16) return;
        Component text;
        int colour;
        if (confirmingClose) {
            text = Component.translatable("charmofsealing.screen.unsaved_confirm");
            colour = 0xFFFFC0C0;
        } else if (flash != null) {
            text = flash;
            colour = flashColour;
        } else if (dirty()) {
            text = Component.translatable("charmofsealing.screen.unsaved", unsavedCount());
            colour = COL_PENDING;
        } else {
            return;
        }
        String s = text.getString();
        String cut = font.plainSubstrByWidth(s, to - from);
        int x = from + (to - from - font.width(cut)) / 2;
        g.text(font, cut, x, footerY + 4, colour, false);
        if (!cut.equals(s) && mouseX >= from && mouseX < to && mouseY >= footerY && mouseY < footerY + 16) {
            tooltip(g, text, mouseX, mouseY);
        }
    }

    /** What the selected seal does, in a sentence, with the player's current value. */
    private Outcome outcome(Row row) {
        SealEntry seal = sealOf(row);
        boolean active = menu.profile().active();
        double u = unsealed(row);
        String now = SealText.number(u);
        if (row.entry.isBoolean()) {
            if (seal.ceiling().isPresent()) {
                return new Outcome(Component.translatable(active ? "charmofsealing.screen.does.blocked" : "charmofsealing.screen.does.blocked_off"),
                        active ? COL_BRASS : COL_DIM, null);
            }
            return new Outcome(Component.translatable("charmofsealing.screen.does.allowed"), COL_WARN, null);
        }
        if (seal.isEmpty()) {
            return new Outcome(Component.translatable("charmofsealing.screen.does.nothing", now), COL_WARN, null);
        }
        MutableComponent detail = Component.translatable("charmofsealing.screen.does.detail", SealText.rule(seal, false), now);
        String shownNow = row.entry.formatted(u).getString();
        if (!shownNow.equals(now)) detail.append("\n").append(Component.translatable("charmofsealing.screen.does.in_game", shownNow));
        if (seal.floor().isPresent() && !rules.allowFloors()) {
            detail.append("\n").append(Component.translatable("charmofsealing.screen.does.old_floor", SealText.number(seal.floor().get())));
        }
        if (seal.ceiling().isPresent() && seal.ratio().isPresent()) {
            detail.append("\n").append(Component.translatable("charmofsealing.screen.does.both", SealText.number(seal.ceiling().get())));
        }
        Optional<Double> target = target(row, seal);
        if (target.isEmpty()) {
            return new Outcome(Component.translatable("charmofsealing.screen.does.free", now), COL_DIM, detail);
        }
        String t = SealText.number(target.get());
        boolean raising = seal.floor().isPresent() && target.get() > u;
        String key = raising
                ? (active ? "charmofsealing.screen.does.raising" : "charmofsealing.screen.does.raising_off")
                : (active ? "charmofsealing.screen.does.holding" : "charmofsealing.screen.does.holding_off");
        return new Outcome(Component.translatable(key, t, now), active ? COL_BRASS : COL_DIM, detail);
    }

    private record Outcome(Component text, int colour, @Nullable Component detail) {}

    /** Draws one line cut to fit; hovering it shows the tooltip, or the whole line when it was cut. */
    private void trimmed(GuiGraphicsExtractor g, String text, int x, int y, int maxW, int colour, int mouseX, int mouseY, @Nullable Component tip) {
        String cut = font.plainSubstrByWidth(text, Math.max(0, maxW));
        g.text(font, cut, x, y, colour, false);
        boolean over = mouseX >= x && mouseX < x + Math.max(font.width(cut), 1) && mouseY >= y - 1 && mouseY < y + 9;
        if (!over) return;
        if (tip != null) {
            tooltip(g, tip, mouseX, mouseY);
        } else if (!cut.equals(text)) {
            tooltip(g, Component.literal(text), mouseX, mouseY);
        }
    }

    private void centered(GuiGraphicsExtractor g, Component text, int y, int colour) {
        int L = left + PAD;
        int R = left + panelW - PAD;
        String cut = font.plainSubstrByWidth(text.getString(), R - L);
        g.text(font, cut, L + (R - L - font.width(cut)) / 2, y, colour, false);
    }

    private void tooltip(GuiGraphicsExtractor g, Component text, int mouseX, int mouseY) {
        g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, text), mouseX, mouseY);
    }

    enum View {
        MAIN,
        PICK
    }

    enum Unit {
        VALUE,
        PERCENT
    }

    static final class Row {
        final AttributeCatalog.Entry entry;
        final String name;
        final String lowName;
        final String lowId;
        final String lowPath;
        final String lowNs;
        final String lowMod;
        final String lowCategory;

        Row(AttributeCatalog.Entry entry) {
            this.entry = entry;
            this.name = entry.displayName().getString();
            this.lowName = name.toLowerCase(Locale.ROOT);
            this.lowId = entry.id().toString().toLowerCase(Locale.ROOT);
            this.lowPath = entry.id().getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
            this.lowNs = entry.id().getNamespace().toLowerCase(Locale.ROOT);
            this.lowMod = AttributeCatalog.modName(entry.id().getNamespace()).toLowerCase(Locale.ROOT);
            this.lowCategory = entry.category().label().getString().toLowerCase(Locale.ROOT);
        }

        /** Every word of the search appears in the name, id, mod or group. */
        boolean matches(String words) {
            for (String word : words.split(" ")) {
                if (!lowName.contains(word) && !lowId.contains(word) && !lowPath.contains(word)
                        && !lowMod.contains(word) && !lowCategory.contains(word)) {
                    return false;
                }
            }
            return true;
        }
    }
}
