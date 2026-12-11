package net.wbmjunior.charmofsealing.client.screen;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.wbmjunior.charmofsealing.CharmOfSealing;
import net.wbmjunior.charmofsealing.client.compat.CompatScreen;
import net.wbmjunior.charmofsealing.client.compat.GuiCompat;
import net.wbmjunior.charmofsealing.data.SealEntry;
import net.wbmjunior.charmofsealing.event.SealingEnforcer;
import net.wbmjunior.charmofsealing.menu.SealingMenu;
import net.wbmjunior.charmofsealing.network.ToggleCharmPayload;
import net.wbmjunior.charmofsealing.network.UpdateSealsPayload;
import net.wbmjunior.charmofsealing.seal.AttributeCatalog;
import net.wbmjunior.charmofsealing.seal.CapabilitySeal;
import net.wbmjunior.charmofsealing.seal.SealCategory;
import net.wbmjunior.charmofsealing.seal.SealDefinitions;
import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The charm's settings screen: a filterable list of every attribute the player has, an editor dock
 * for the selected attribute's limit, presets, and save/revert. Changes stay on the screen until
 * Save sends them to the server.
 */
public class SealingScreen extends CompatScreen implements MenuAccess<SealingMenu> {
    static final int ROW_H = AttributeList.ITEM_H;
    private static final int CHROME_H = 130;
    private static final int MIN_W = 312;
    private static final int MAX_W = 440;
    private static final int MIN_ROWS = 7;
    private static final int MAX_ROWS = 24;
    private static final int DOCK_H = 40;
    static final int NOW_W = 52;
    static final int LIMIT_W = 80;
    static final int COL_BRASS = 0xFFE8C27A;
    static final int COL_TEXT = 0xFFE6E6E6;
    static final int COL_DIM = 0xFF8C8C8C;
    static final int COL_MUTED = 0xFF6A6A6A;
    static final int COL_PENDING = 0xFF7FD4FF;
    static final int COL_RULE = 0xFF3C3C3C;
    static final int COL_WARN = 0xFFE8A050;
    static final int COL_ERR = 0xFFFF6060;
    static final int COL_VALUE = 0xFFBEBEBE;
    private static final int COL_COUNT = 0xFF565656;
    private static final int COL_CONFIRM = 0xFFC04040;
    private static final int COL_CONFIRM_TEXT = 0xFFFFC0C0;
    private static final int COL_PANEL = 0xF01A1A1A;
    private static final int COL_FRAME = 0xFF5A5A5A;
    private static final int COL_HEADER = 0xFF262626;
    private static final int COL_DOCK = 0xFF171717;
    private static final int[] TICKS = {0xFFC85050, 0xFFE07A3A, 0xFF5AB46E, 0xFF9A6FD9, 0xFF5A9BD4, 0xFF6A6A6A};
    private static final double EPS = 1.0E-9;
    private static final int KEY_ESC = 256;
    private static final int KEY_ENTER = 257;
    private static final int KEY_TAB = 258;
    private static final int KEY_DELETE = 261;
    private static final int KEY_DOWN = 264;
    private static final int KEY_PAGE_UP = 266;
    private static final int KEY_PAGE_DOWN = 267;
    private static final int KEY_HOME = 268;
    private static final int KEY_END = 269;
    private static final int KEY_KP_ENTER = 335;
    private static final int KEY_F = 70;
    private static final int KEY_S = 83;

    private final SealingMenu menu;
    private final Map<Identifier, SealEntry> working = new HashMap<>();
    private final Map<Identifier, SealEntry> lastSaved = new HashMap<>();
    private final List<Row> all = new ArrayList<>();
    private List<Row> filtered = new ArrayList<>();
    private final EnumMap<SealCategory, Integer> catTotal = new EnumMap<>(SealCategory.class);
    private final EnumMap<SealCategory, Integer> catSealed = new EnumMap<>(SealCategory.class);
    private int baseCount;
    private final EnumSet<SealCategory> cats = EnumSet.noneOf(SealCategory.class);
    private boolean sealedOnly;
    private Sort sort = Sort.NAME;
    private boolean presetMode;
    @Nullable
    Row selected;
    private boolean selectedVisible;
    private Mode mode = Mode.VALUE;
    private Mode lastMode = Mode.VALUE;
    private boolean dirty;
    private int unsavedCount;
    private boolean confirmingClose;
    private boolean syncing;
    @Nullable
    private Component note;
    private Button presetsButton;
    private Button toggleButton;
    private ChipButton allChip;
    private final EnumMap<SealCategory, ChipButton> catChips = new EnumMap<>(SealCategory.class);
    private boolean chipCounts;
    private FilteredEditBox search;
    private Button clearSearch;
    private ChipButton sealedChip;
    private Button sortButton;
    private AttributeList list;
    private ChipButton valueChip;
    private ChipButton percentChip;
    private FilteredEditBox box;
    private Button sealHereButton;
    private Button clearButton;
    private ChipButton allowChip;
    private ChipButton forbidChip;
    private Button saveButton;
    private Button revertButton;
    private Button closeButton;
    private int imageWidth;
    private int imageHeight;
    private int leftPos;
    private int topPos;
    private int rows;
    private int dockY;
    private int footerY;

    public SealingScreen(SealingMenu menu, Inventory inventory, Component title) {
        super(title);
        this.menu = menu;
        for (SealCategory c : SealCategory.values()) {
            catTotal.put(c, 0);
            catSealed.put(c, 0);
        }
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

    @Override
    protected void init() {
        imageWidth = Clamp.of(width - 8, MIN_W, MAX_W);
        int available = Math.min(height - 8, 480);
        rows = Clamp.of((available - CHROME_H) / ROW_H, MIN_ROWS, MAX_ROWS);
        imageHeight = CHROME_H + rows * ROW_H;
        leftPos = (width - imageWidth) / 2;
        topPos = (height - imageHeight) / 2;
        if (all.isEmpty()) {
            for (AttributeCatalog.Entry e : AttributeCatalog.forPlayer(minecraft.player)) {
                all.add(new Row(e));
            }
            working.putAll(menu.profile().seals());
            lastSaved.putAll(menu.profile().seals());
        }

        int W = imageWidth;
        int L = leftPos + 8;
        int listH = rows * ROW_H + 4;
        dockY = 64 + listH + 2;
        footerY = imageHeight - 18;

        presetsButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.presets"), b -> togglePresets())
                .bounds(leftPos + W - 152, topPos + 3, 56, 14).build());
        presetsButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.presets")));
        toggleButton = addRenderableWidget(Button.builder(toggleLabel(), b -> {
            CharmOfSealing.platform.sendToServer(new ToggleCharmPayload(menu.hand()));
            b.setMessage(toggleLabel());
        }).bounds(leftPos + W - 92, topPos + 3, 84, 14).build());
        toggleButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.toggle")));

        buildChips(L, topPos + 22, W - 16);

        int fy = topPos + 38;
        search = new FilteredEditBox(font, L, fy, W - 179, 14, Component.translatable("charmofsealing.search"));
        search.setHint(Component.translatable("charmofsealing.search.hint"));
        search.setMaxLength(64);
        search.setFilteredResponder(s -> {
            if (!syncing) refilter(AttributeList.ScrollMode.TOP);
        });
        search.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.search")));
        addRenderableWidget(search);
        setInitialFocus(search);
        clearSearch = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.clear_search"), b -> {
            search.setValue("");
            setFocused(search);
        }).bounds(leftPos + W - 169, fy, 14, 14).build());
        sealedChip = addRenderableWidget(new ChipButton(leftPos + W - 153, fy, 45, 14, Component.translatable("charmofsealing.chip.sealed"), b -> {
            sealedOnly = !sealedOnly;
            refilter(AttributeList.ScrollMode.CENTER_SELECTED);
        }));
        sortButton = addRenderableWidget(Button.builder(Component.translatable(sort.key), b -> {
            sort = sort.next();
            b.setMessage(Component.translatable(sort.key));
            refilter(AttributeList.ScrollMode.CENTER_SELECTED);
        }).bounds(leftPos + W - 104, fy, 96, 14).build());
        sortButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.sort")));

        list = addRenderableWidget(new AttributeList(this, font, leftPos + 6, topPos + 64, W - 12, listH));

        int ey = topPos + dockY + 14;
        valueChip = addRenderableWidget(new ChipButton(L, ey, 39, 14, Component.translatable("charmofsealing.mode.value"), b -> switchMode(Mode.VALUE)));
        percentChip = addRenderableWidget(new ChipButton(L + 41, ey, 70, 14, Component.translatable("charmofsealing.mode.percent"), b -> switchMode(Mode.PERCENT)));
        box = new FilteredEditBox(font, L + 115, ey, W - 239, 14, Component.translatable("charmofsealing.box"));
        box.setMaxLength(12);
        box.setFilteredResponder(this::onLimitTyped);
        addRenderableWidget(box);
        sealHereButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.seal_here"), b -> sealHere())
                .bounds(leftPos + W - 112, ey, 60, 14).build());
        sealHereButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.seal_here")));
        clearButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.clear"), b -> clearSeal())
                .bounds(leftPos + W - 48, ey, 40, 14).build());
        clearButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.clear")));
        allowChip = addRenderableWidget(new ChipButton(L, ey, 36, 14, Component.translatable("charmofsealing.bool.allow"), b -> setBoolean(false)));
        forbidChip = addRenderableWidget(new ChipButton(L + 38, ey, 44, 14, Component.translatable("charmofsealing.bool.forbid"), b -> setBoolean(true)));

        int fyAbs = topPos + footerY;
        saveButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.save"), b -> save())
                .bounds(L, fyAbs, 60, 16).build());
        saveButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.save")));
        revertButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.revert"), b -> revert())
                .bounds(L + 64, fyAbs, 60, 16).build());
        revertButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.revert")));
        closeButton = addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.close"), b -> onClose())
                .bounds(leftPos + W - 68, fyAbs, 60, 16).build());

        recomputeDirty();
        refilter(AttributeList.ScrollMode.CENTER_SELECTED);
        syncEditor();
    }

    private void buildChips(int x0, int y, int avail) {
        catChips.clear();
        List<Component> labels = new ArrayList<>();
        labels.add(Component.translatable("charmofsealing.chip.all"));
        for (SealCategory c : SealCategory.values()) labels.add(c.label());
        int base = 2 * (labels.size() - 1);
        for (Component c : labels) base += font.width(c) + 12;
        int countW = font.width(" " + all.size());
        chipCounts = (avail - base) / labels.size() >= countW;
        int reserve = chipCounts ? countW : 0;
        base += reserve * labels.size();
        int pad = Clamp.of((avail - base) / labels.size(), 0, 20);
        int x = x0;
        for (int i = 0; i < labels.size(); i++) {
            int w = font.width(labels.get(i)) + 12 + pad + reserve;
            ChipButton chip;
            if (i == 0) {
                chip = new ChipButton(x, y, w, 14, labels.get(i), b -> {
                    cats.clear();
                    refilter(AttributeList.ScrollMode.CENTER_SELECTED);
                });
                allChip = chip;
            } else {
                SealCategory cat = SealCategory.values()[i - 1];
                chip = new ChipButton(x, y, w, 14, labels.get(i), b -> onCategoryChip(cat));
                catChips.put(cat, chip);
            }
            addRenderableWidget(chip);
            x += w + 2;
        }
    }

    private void onCategoryChip(SealCategory cat) {
        if (!minecraft.hasControlDown() && !minecraft.hasShiftDown()) {
            if (cats.size() == 1 && cats.contains(cat)) {
                cats.clear();
            } else {
                cats.clear();
                cats.add(cat);
            }
        } else if (!cats.remove(cat)) {
            cats.add(cat);
        }
        refilter(AttributeList.ScrollMode.CENTER_SELECTED);
    }

    private Component toggleLabel() {
        return Component.translatable(menu.profile().active() ? "charmofsealing.button.deactivate" : "charmofsealing.button.activate");
    }

    static int tickColour(SealCategory category) {
        return TICKS[category.ordinal() % TICKS.length];
    }

    // ---- filtering

    private void refilter(AttributeList.ScrollMode scroll) {
        String raw = search == null ? "" : search.getValue().trim().toLowerCase(Locale.ROOT);
        String ns = null;
        boolean onlySealed = sealedOnly;
        StringBuilder rest = new StringBuilder();
        for (String token : raw.split("\\s+")) {
            if (token.startsWith("@") && token.length() > 1) {
                ns = token.substring(1);
            } else if (token.equals("!")) {
                onlySealed = true;
            } else if (!token.isEmpty()) {
                rest.append(token).append(' ');
            }
        }
        String q = rest.toString().trim();
        List<Row> base = new ArrayList<>();
        for (Row r : all) {
            if (passesNonCategory(r, onlySealed, ns) && (q.isEmpty() || r.lowName.contains(q) || r.lowId.contains(q) || r.lowPath.contains(q))) {
                base.add(r);
            }
        }
        if (base.isEmpty() && !q.isEmpty()) {
            for (Row r : all) {
                if (passesNonCategory(r, onlySealed, ns) && (initials(r.lowName).startsWith(q) || initials(r.lowPath).startsWith(q))) {
                    base.add(r);
                }
            }
        }
        for (SealCategory c : SealCategory.values()) {
            catTotal.put(c, 0);
            catSealed.put(c, 0);
        }
        for (Row r : base) {
            catTotal.merge(r.entry.category(), 1, Integer::sum);
            if (isSealed(r)) catSealed.merge(r.entry.category(), 1, Integer::sum);
        }
        baseCount = base.size();
        List<Row> out = new ArrayList<>();
        for (Row r : base) {
            if (cats.isEmpty() || cats.contains(r.entry.category())) out.add(r);
        }
        out.sort(comparator());
        filtered = out;
        selectedVisible = selected != null && filtered.contains(selected);
        updateChips();
        if (list != null) list.rebuild(buildLines(), selected, scroll);
    }

    private boolean passesNonCategory(Row r, boolean onlySealed, @Nullable String ns) {
        if (onlySealed && !isSealed(r)) return false;
        return ns == null || r.lowNs.contains(ns);
    }

    private Comparator<Row> comparator() {
        Comparator<Row> byName = Comparator.<Row, String>comparing(r -> r.lowName).thenComparing(r -> r.lowId);
        return sort == Sort.MOD ? Comparator.<Row, String>comparing(r -> r.lowNs).thenComparing(byName) : byName;
    }

    private List<AttributeList.Line> buildLines() {
        List<AttributeList.Line> out = new ArrayList<>();
        if (presetMode) {
            for (CapabilitySeal preset : SealDefinitions.ALL) out.add(AttributeList.Line.preset(preset));
            return out;
        }
        List<List<Row>> groups = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        List<Row> pool = filtered;
        if (sort == Sort.SEALED) {
            List<Row> sealed = new ArrayList<>();
            List<Row> unsealed = new ArrayList<>();
            for (Row r : pool) (isSealed(r) ? sealed : unsealed).add(r);
            if (!sealed.isEmpty()) {
                groups.add(sealed);
                labels.add(Component.translatable("charmofsealing.group.sealed").getString());
            }
            pool = unsealed;
        }
        for (SealCategory c : SealCategory.values()) {
            List<Row> group = new ArrayList<>();
            for (Row r : pool) {
                if (r.entry.category() == c) group.add(r);
            }
            if (!group.isEmpty()) {
                groups.add(group);
                labels.add(c.label().getString().toUpperCase(Locale.ROOT));
            }
        }
        boolean headers = groups.size() > 1;
        for (int i = 0; i < groups.size(); i++) {
            if (headers) {
                out.add(AttributeList.Line.header(Component.translatable("charmofsealing.group.header", labels.get(i), groups.get(i).size()).getString()));
            }
            for (Row r : groups.get(i)) out.add(AttributeList.Line.row(r));
        }
        return out;
    }

    private void updateChips() {
        boolean enabled = !presetMode;
        allChip.lit = cats.isEmpty();
        allChip.active = enabled;
        allChip.setMessage(chipLabel(Component.translatable("charmofsealing.chip.all"), baseCount));
        allChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.chip.all")
                .append("\n")
                .append(Component.translatable("charmofsealing.tooltip.chip.counts", baseCount, working.size()))));
        for (SealCategory c : SealCategory.values()) {
            ChipButton chip = catChips.get(c);
            chip.lit = cats.contains(c);
            chip.active = enabled;
            chip.setMessage(chipLabel(c.label(), catTotal.get(c)));
            chip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.chip.counts", catTotal.get(c), catSealed.get(c))
                    .append("\n")
                    .append(Component.translatable("charmofsealing.tooltip.chip.category"))));
        }
        sealedChip.lit = sealedOnly;
        sealedChip.active = enabled;
        sealedChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.chip.sealed", working.size())));
        search.active = enabled;
        search.setEditable(enabled);
        clearSearch.active = enabled;
        sortButton.active = enabled;
    }

    private Component chipLabel(Component label, int count) {
        return chipCounts ? label.copy().append(" " + count) : label;
    }

    private static String initials(String text) {
        StringBuilder sb = new StringBuilder();
        boolean boundary = true;
        for (char c : text.toCharArray()) {
            if (c != ' ' && c != '_' && c != '.' && c != ':') {
                if (boundary) sb.append(c);
                boundary = false;
            } else {
                boundary = true;
            }
        }
        return sb.toString();
    }

    // ---- values

    SealEntry sealOf(Row row) {
        return working.getOrDefault(row.entry.id(), SealEntry.EMPTY);
    }

    boolean isSealed(Row row) {
        return working.containsKey(row.entry.id());
    }

    boolean isPending(Row row) {
        return !Objects.equals(working.get(row.entry.id()), lastSaved.get(row.entry.id()));
    }

    /** The attribute's value without this charm's seal. */
    double unsealed(Row row) {
        AttributeInstance inst = minecraft.player.getAttribute(row.entry.holder());
        if (inst == null) return 0.0;
        Identifier ours = SealingEnforcer.modifierIdFor(row.entry.id());
        if (!inst.hasModifier(ours)) return inst.getValue();
        AttributeInstance scratch = new AttributeInstance(row.entry.holder(), i -> {});
        scratch.setBaseValue(inst.getBaseValue());
        for (AttributeModifier m : inst.getModifiers()) {
            if (!m.id().equals(ours)) scratch.addTransientModifier(m);
        }
        return scratch.getValue();
    }

    static boolean isBinding(SealEntry seal, double unsealed) {
        return seal.effectiveCeiling(unsealed).map(c -> unsealed > c + EPS).orElse(false)
                || seal.floor().map(f -> unsealed < f - EPS).orElse(false);
    }

    static String fmt(double v) {
        return !Double.isFinite(v) ? String.valueOf(v) : BigDecimal.valueOf(v).round(new MathContext(6)).stripTrailingZeros().toPlainString();
    }

    private static String shown(Row row, double v) {
        return row.entry.formatted(v).getString();
    }

    String limitCell(Row row, SealEntry seal) {
        String text;
        if (row.entry.isBoolean() && seal.ceiling().isPresent()) {
            text = Component.translatable("charmofsealing.cell.forbidden").getString();
        } else if (seal.ratio().isPresent() && seal.ceiling().isPresent()) {
            text = Component.translatable("charmofsealing.cell.both", fmt(seal.ratio().get() * 100.0), fmt(seal.ceiling().get())).getString();
        } else if (seal.ratio().isPresent()) {
            text = Component.translatable("charmofsealing.cell.percent", fmt(seal.ratio().get() * 100.0)).getString();
        } else if (seal.ceiling().isPresent()) {
            text = Component.translatable("charmofsealing.cell.value", fmt(seal.ceiling().get())).getString();
        } else {
            return Component.translatable("charmofsealing.cell.legacy_floor", fmt(seal.floor().orElse(0.0))).getString();
        }
        return seal.floor().isPresent() ? text + "*" : text;
    }

    Component limitTooltip(Row row, SealEntry seal, double unsealed, boolean pending) {
        MutableComponent out = Component.empty();
        if (row.entry.isBoolean() && seal.ceiling().isPresent()) {
            out.append(Component.translatable("charmofsealing.tip.forbidden"));
        } else {
            if (seal.ratio().isPresent()) {
                double cap = seal.ratio().get() * unsealed;
                out.append(Component.translatable("charmofsealing.tip.percent", fmt(seal.ratio().get() * 100.0), fmt(cap), shown(row, cap)));
            }
            if (seal.ceiling().isPresent()) {
                if (!out.getString().isEmpty()) out.append("\n");
                out.append(Component.translatable("charmofsealing.tip.value", fmt(seal.ceiling().get()), shown(row, seal.ceiling().get())));
            }
        }
        if (seal.floor().isPresent()) {
            if (!out.getString().isEmpty()) out.append("\n");
            out.append(Component.translatable("charmofsealing.tip.legacy_floor", fmt(seal.floor().get()), shown(row, seal.floor().get()))
                    .withStyle(s -> s.withColor(COL_WARN)));
        }
        if (pending) {
            out.append("\n").append(Component.translatable("charmofsealing.tip.unsaved").withStyle(s -> s.withColor(COL_PENDING)));
        }
        return out;
    }

    // ---- editing

    void onRowSelected(Row row) {
        selectedVisible = true;
        if (row != selected) {
            selected = row;
            note = null;
            mode = modeOf(row);
            syncEditor();
        }
    }

    private Mode modeOf(Row row) {
        SealEntry seal = sealOf(row);
        if (seal.ratio().isPresent()) return Mode.PERCENT;
        return seal.ceiling().isPresent() ? Mode.VALUE : lastMode;
    }

    private void put(Row row, SealEntry entry) {
        if (entry.isEmpty()) {
            working.remove(row.entry.id());
        } else {
            working.put(row.entry.id(), entry);
        }
        note = null;
        recomputeDirty();
        refilter(AttributeList.ScrollMode.KEEP);
    }

    private void recomputeDirty() {
        dirty = !working.equals(lastSaved);
        Set<Identifier> ids = new HashSet<>(working.keySet());
        ids.addAll(lastSaved.keySet());
        int n = 0;
        for (Identifier id : ids) {
            if (!Objects.equals(working.get(id), lastSaved.get(id))) n++;
        }
        unsavedCount = n;
        if (saveButton != null) {
            saveButton.active = dirty;
            revertButton.active = dirty;
        }
    }

    private void syncEditor() {
        boolean has = selected != null && !presetMode && !confirmingClose;
        boolean bool = has && selected.entry.isBoolean();
        boolean numeric = has && !bool;
        GuiCompat.setVisible(valueChip, numeric);
        GuiCompat.setVisible(percentChip, numeric);
        GuiCompat.setVisible(box, numeric);
        GuiCompat.setVisible(sealHereButton, numeric);
        GuiCompat.setVisible(allowChip, bool);
        GuiCompat.setVisible(forbidChip, bool);
        GuiCompat.setVisible(clearButton, has);
        saveButton.active = dirty;
        revertButton.active = dirty;
        closeButton.setMessage(Component.translatable(confirmingClose ? "charmofsealing.button.discard" : "charmofsealing.button.close"));
        updateChips();
        if (!has) return;
        SealEntry seal = sealOf(selected);
        if (bool) {
            boolean forbidden = seal.ceiling().isPresent();
            allowChip.lit = !forbidden;
            forbidChip.lit = forbidden;
            return;
        }
        valueChip.lit = mode == Mode.VALUE;
        percentChip.lit = mode == Mode.PERCENT;
        valueChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.mode.value")
                .append(mode == Mode.VALUE ? Component.empty() : Component.literal("\n").append(Component.translatable("charmofsealing.tooltip.mode.switch")))));
        percentChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.mode.percent")
                .append(mode == Mode.PERCENT ? Component.empty() : Component.literal("\n").append(Component.translatable("charmofsealing.tooltip.mode.switch")))));
        syncing = true;
        if (mode == Mode.VALUE) {
            box.setInputFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d*\\.?\\d*"));
            box.setHint(Component.translatable("charmofsealing.box.hint.value"));
            box.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.box.value")));
            box.setValue(seal.ceiling().map(SealingScreen::fmt).orElse(""));
        } else {
            box.setInputFilter(s -> s.isEmpty() || s.matches("\\d{0,3}(\\.\\d{0,2})?"));
            box.setHint(Component.translatable("charmofsealing.box.hint.percent"));
            box.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.box.percent")));
            box.setValue(seal.ratio().map(r -> fmt(r * 100.0)).orElse(""));
        }
        box.setTextColor(COL_TEXT);
        syncing = false;
    }

    private void onLimitTyped(String text) {
        if (syncing || selected == null || selected.entry.isBoolean()) return;
        if (mode == Mode.VALUE) {
            if (isBlankNumber(text)) {
                put(selected, SealEntry.EMPTY);
                box.setTextColor(COL_TEXT);
                return;
            }
            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) return;
            double v = Clamp.of(parsed.get(), selected.entry.min(), selected.entry.max());
            put(selected, SealEntry.ofCeiling(v));
            box.setTextColor(COL_TEXT);
        } else {
            if (text.isEmpty()) {
                put(selected, SealEntry.EMPTY);
                box.setTextColor(COL_TEXT);
                return;
            }
            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) return;
            double pct = parsed.get();
            if (pct >= 1.0 && pct <= 100.0) {
                put(selected, SealEntry.ofRatio(pct / 100.0));
                box.setTextColor(COL_TEXT);
            } else {
                box.setTextColor(COL_ERR);
            }
        }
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

    private void switchMode(Mode target) {
        if (selected == null || mode == target || selected.entry.isBoolean()) return;
        SealEntry seal = sealOf(selected);
        if (!seal.isEmpty()) {
            double u = unsealed(selected);
            Optional<Double> cap = seal.effectiveCeiling(u);
            if (u <= 0.0 || cap.isEmpty()) {
                note = Component.translatable("charmofsealing.hint.cannot_convert", shown(selected, u));
                return;
            }
            if (target == Mode.PERCENT) {
                double pct = Clamp.of(Math.round(cap.get() / u * 1000.0) / 10.0, 1.0, 100.0);
                put(selected, SealEntry.ofRatio(pct / 100.0));
            } else {
                put(selected, SealEntry.ofCeiling(round6(cap.get())));
            }
        }
        mode = target;
        lastMode = target;
        syncEditor();
    }

    private static double round6(double v) {
        return Double.isFinite(v) ? BigDecimal.valueOf(v).round(new MathContext(6)).doubleValue() : v;
    }

    private void sealHere() {
        if (selected == null || selected.entry.isBoolean()) return;
        mode = Mode.VALUE;
        lastMode = Mode.VALUE;
        double u = Clamp.of(unsealed(selected), selected.entry.min(), selected.entry.max());
        put(selected, SealEntry.ofCeiling(u));
        syncEditor();
    }

    private void clearSeal() {
        if (selected == null) return;
        put(selected, SealEntry.EMPTY);
        syncEditor();
    }

    private void setBoolean(boolean forbid) {
        if (selected == null) return;
        put(selected, forbid ? SealEntry.ofCeiling(0.0) : SealEntry.EMPTY);
        syncEditor();
    }

    private void togglePresets() {
        presetMode = !presetMode;
        note = null;
        refilter(presetMode ? AttributeList.ScrollMode.TOP : AttributeList.ScrollMode.CENTER_SELECTED);
        syncEditor();
    }

    /** Seals every attribute of the preset that this player has at its base value. */
    void applyPreset(CapabilitySeal preset) {
        Row first = null;
        for (Identifier id : preset.attributes()) {
            for (Row r : all) {
                if (!r.entry.id().equals(id)) continue;
                AttributeInstance inst = minecraft.player.getAttribute(r.entry.holder());
                double base = inst == null ? 0.0 : inst.getBaseValue();
                double cap = r.entry.isBoolean() ? 0.0 : Clamp.of(base, r.entry.min(), r.entry.max());
                working.put(r.entry.id(), SealEntry.ofCeiling(cap));
                if (first == null) first = r;
            }
        }
        presetMode = false;
        note = null;
        recomputeDirty();
        if (first != null) {
            selected = first;
            mode = modeOf(first);
        }
        refilter(AttributeList.ScrollMode.CENTER_SELECTED);
        syncEditor();
    }

    private void save() {
        CharmOfSealing.platform.sendToServer(new UpdateSealsPayload(menu.hand(), new HashMap<>(working)));
        lastSaved.clear();
        lastSaved.putAll(working);
        confirmingClose = false;
        recomputeDirty();
        if (selected != null) mode = modeOf(selected);
        syncEditor();
    }

    private void revert() {
        working.clear();
        working.putAll(lastSaved);
        confirmingClose = false;
        note = null;
        recomputeDirty();
        refilter(AttributeList.ScrollMode.KEEP);
        if (selected != null) mode = modeOf(selected);
        syncEditor();
    }

    // ---- screen lifecycle

    @Override
    public void tick() {
        super.tick();
        if (!minecraft.player.isAlive() || minecraft.player.isRemoved()) {
            minecraft.player.closeContainer();
            return;
        }
        if (toggleButton != null) toggleButton.setMessage(toggleLabel());
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    @Override
    public void onClose() {
        if (dirty && !confirmingClose) {
            confirmingClose = true;
            syncEditor();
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
        if (confirmingClose && key == KEY_ESC) {
            confirmingClose = false;
            syncEditor();
            return true;
        }
        if (key == KEY_S && event.hasControlDown()) {
            if (dirty) save();
            return true;
        }
        if (key == KEY_F && event.hasControlDown()) {
            if (search.active) setFocused(search);
            return true;
        }
        if (key == KEY_PAGE_UP) {
            list.scrollBy(-(rows - 1) * ROW_H);
            return true;
        }
        if (key == KEY_PAGE_DOWN) {
            list.scrollBy((rows - 1) * ROW_H);
            return true;
        }
        if (!inBox && key == KEY_HOME) {
            list.setScrollAmount(0.0);
            return true;
        }
        if (!inBox && key == KEY_END) {
            list.setScrollAmount(list.getMaxScroll());
            return true;
        }
        if (getFocused() == search && (key == KEY_ENTER || key == KEY_KP_ENTER)) {
            selectFirst(true);
            return true;
        }
        if (getFocused() == search && key == KEY_DOWN) {
            setFocused(list);
            if (list.getSelected() == null) selectFirst(false);
            return true;
        }
        if (getFocused() == list && (key == KEY_ENTER || key == KEY_KP_ENTER) && GuiCompat.isVisible(box)) {
            focusBox();
            return true;
        }
        if (!inBox && key == KEY_DELETE && selected != null && !presetMode && !confirmingClose) {
            clearSeal();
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
        EditBox focusedBox = (EditBox) getFocused();
        if (key == KEY_ESC) {
            setFocused(null);
            return true;
        }
        if (key == KEY_TAB) return super.keyPressed(event);
        return focusedBox.keyPressed(event) || focusedBox.canConsumeInput();
    }

    private void selectFirst(boolean thenBox) {
        AttributeList.Item first = list.firstSelectable();
        if (first == null) return;
        if (first.row != null) list.setSelected(first);
        if (thenBox && GuiCompat.isVisible(box)) {
            focusBox();
        } else {
            setFocused(list);
        }
    }

    private void focusBox() {
        setFocused(box);
        box.moveCursorToEnd(false);
        box.setHighlightPos(0);
    }

    @Override
    public void resize(int w, int h) {
        String query = search == null ? "" : search.getValue();
        super.resize(w, h);
        syncing = true;
        search.setValue(query);
        syncing = false;
        refilter(AttributeList.ScrollMode.CENTER_SELECTED);
        syncEditor();
    }

    // ---- drawing

    @Override
    protected void drawBackground(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        int W = imageWidth;
        g.fill(x, y, x + W, y + imageHeight, COL_PANEL);
        g.outline(x, y, W, imageHeight, COL_FRAME);
        g.fill(x + 1, y + 1, x + W - 1, y + 19, COL_HEADER);
        g.fill(x + 1, y + 19, x + W - 1, y + 20, COL_RULE);
        g.fill(x + 6, y + 63, x + W - 6, y + 64, COL_RULE);
        g.fill(x + 6, y + dockY - 1, x + W - 6, y + dockY, COL_RULE);
        g.fill(x + 6, y + dockY, x + W - 6, y + dockY + DOCK_H, COL_DOCK);
        g.outline(x + 6, y + dockY, W - 12, DOCK_H, confirmingClose ? COL_CONFIRM : COL_RULE);
    }

    @Override
    protected void drawForeground(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        int W = imageWidth;
        g.text(font, font.plainSubstrByWidth(title.getString(), 140), x + 8, y + 6, COL_BRASS, false);
        int limitRight = x + W - 20;
        int nowRight = limitRight - LIMIT_W - 6;
        int nameRight = nowRight - NOW_W - 6;
        if (presetMode) {
            g.text(font, Component.translatable("charmofsealing.column.preset"), x + 12, y + 55, COL_MUTED, false);
            drawRight(g, Component.translatable("charmofsealing.column.preset_desc").getString(), limitRight, y + 55, COL_MUTED);
        } else {
            g.text(font, Component.translatable("charmofsealing.column.attribute"), x + 12, y + 55, COL_MUTED, false);
            drawRight(g, Component.translatable("charmofsealing.count", filtered.size(), all.size()).getString(), nameRight, y + 55, COL_COUNT);
            drawRight(g, Component.translatable("charmofsealing.column.now").getString(), nowRight, y + 55, COL_MUTED);
            drawRight(g, Component.translatable("charmofsealing.column.limit").getString(), limitRight, y + 55, COL_MUTED);
            if (mouseY >= y + 53 && mouseY < y + 63 && mouseX >= nowRight - NOW_W && mouseX <= nowRight) {
                g.setTooltipForNextFrame(font, Tooltip.splitTooltip(minecraft, Component.translatable("charmofsealing.tooltip.column.now")), mouseX, mouseY);
            }
        }
        drawEditor(g, x, y, W);
        if (dirty && !confirmingClose) {
            g.text(font, Component.translatable("charmofsealing.unsaved", unsavedCount), x + 140, y + footerY + 4, COL_PENDING, false);
        }
    }

    private void drawEditor(GuiGraphicsExtractor g, int x, int y, int W) {
        int y1 = y + dockY + 3;
        int y3 = y + dockY + 30;
        int avail = W - 16;
        if (confirmingClose) {
            g.text(font, Component.translatable("charmofsealing.confirm.title"), x + 8, y1, COL_CONFIRM_TEXT, false);
            g.text(font, Component.translatable("charmofsealing.confirm.body1"), x + 8, y + dockY + 16, COL_DIM, false);
            g.text(font, Component.translatable("charmofsealing.confirm.body2"), x + 8, y3, COL_DIM, false);
        } else if (presetMode) {
            g.text(font, Component.translatable("charmofsealing.editor.presets"), x + 8, y1, COL_MUTED, false);
            g.text(font, Component.translatable("charmofsealing.editor.presets2"), x + 8, y3, COL_MUTED, false);
        } else if (selected == null) {
            g.text(font, Component.translatable("charmofsealing.editor.empty"), x + 8, y1, COL_MUTED, false);
        } else {
            String name = font.plainSubstrByWidth(selected.name, avail * 55 / 100);
            g.text(font, name, x + 8, y1, COL_TEXT, false);
            int nameEnd = 8 + font.width(name);
            if (!selectedVisible) {
                String hidden = Component.translatable("charmofsealing.editor.hidden").getString();
                g.text(font, hidden, x + nameEnd + 4, y1, COL_MUTED, false);
                nameEnd += 4 + font.width(hidden);
            }
            int idRoom = W - 8 - (nameEnd + 8);
            if (idRoom >= 24) {
                drawRight(g, font.plainSubstrByWidth(selected.entry.id().toString(), idRoom), x + W - 8, y1, COL_MUTED);
            }
            Hint hint = buildHint();
            String left = font.plainSubstrByWidth(hint.left, avail);
            g.text(font, left, x + 8, y3, hint.leftColour, false);
            if (hint.right != null) {
                int room = avail - font.width(left) - 8;
                if (room >= 40) drawRight(g, font.plainSubstrByWidth(hint.right, room), x + W - 8, y3, hint.rightColour);
            }
        }
    }

    private Hint buildHint() {
        Row row = selected;
        SealEntry seal = sealOf(row);
        double u = unsealed(row);
        boolean pending = isPending(row);
        boolean active = menu.profile().active();
        if (note != null) return Hint.of(note, COL_WARN);
        if (row.entry.isBoolean()) {
            return seal.ceiling().isPresent()
                    ? Hint.of(Component.translatable("charmofsealing.hint.bool.forbidden"), pending ? COL_PENDING : COL_BRASS)
                    : Hint.of(Component.translatable("charmofsealing.hint.bool.allowed", shown(row, u)), pending ? COL_PENDING : COL_DIM);
        }
        if (seal.floor().isPresent()) {
            return Hint.of(Component.translatable("charmofsealing.hint.legacy_floor", fmt(seal.floor().get())), COL_WARN);
        }
        String text = box.getValue();
        String normal = shown(row, u);
        if (mode == Mode.VALUE) {
            Optional<Double> parsed = isBlankNumber(text) ? Optional.empty() : parse(text);
            if (parsed.isEmpty() || seal.isEmpty()) {
                return Hint.of(Component.translatable("charmofsealing.hint.none", normal, fmt(u)), pending ? COL_PENDING : COL_DIM);
            }
            double v = parsed.get();
            double c = Clamp.of(v, row.entry.min(), row.entry.max());
            if (c != v) {
                return Hint.of(Component.translatable("charmofsealing.hint.out_of_range", fmt(v), fmt(row.entry.min()), fmt(row.entry.max()), fmt(c)), COL_WARN);
            }
            boolean binding = u > c + EPS;
            String left = Component.translatable("charmofsealing.cell.value", fmt(c)).getString();
            String inGame = shown(row, c);
            if (!binding && !inGame.equals(fmt(c))) {
                left = left + Component.translatable("charmofsealing.hint.in_game", inGame).getString();
            }
            return new Hint(left, pending ? COL_PENDING : (binding ? COL_BRASS : COL_DIM),
                    normalReadout(row, u, c, binding, active), binding ? COL_BRASS : COL_DIM);
        }
        Optional<Double> parsed = parse(text);
        if (text.isEmpty() || seal.isEmpty()) {
            return Hint.of(Component.translatable("charmofsealing.hint.none", normal, fmt(u)), pending ? COL_PENDING : COL_DIM);
        }
        if (parsed.isEmpty() || parsed.get() < 1.0 || parsed.get() > 100.0) {
            return Hint.of(Component.translatable("charmofsealing.hint.percent_invalid"), COL_ERR);
        }
        double pct = parsed.get();
        if (pct >= 100.0) return Hint.of(Component.translatable("charmofsealing.hint.percent_full"), COL_MUTED);
        double c = pct / 100.0 * u;
        boolean binding = u > c + EPS;
        String left = Component.translatable("charmofsealing.hint.percent", fmt(pct), fmt(c)).getString();
        String right;
        int rightColour;
        if (seal.ceiling().isPresent() && seal.ratio().isPresent()) {
            right = Component.translatable("charmofsealing.hint.also_ceiling", fmt(seal.ceiling().get())).getString();
            rightColour = COL_WARN;
        } else {
            right = normalReadout(row, u, c, binding, active);
            rightColour = binding ? COL_BRASS : COL_DIM;
        }
        return new Hint(left, pending ? COL_PENDING : (binding ? COL_BRASS : COL_DIM), right, rightColour);
    }

    private String normalReadout(Row row, double u, double cap, boolean binding, boolean active) {
        String normal = shown(row, u);
        if (!binding) return Component.translatable("charmofsealing.hint.normal_free", normal).getString();
        String key = active ? "charmofsealing.hint.normal_capped" : "charmofsealing.hint.normal_capped_inactive";
        return Component.translatable(key, normal, shown(row, cap)).getString();
    }

    private void drawRight(GuiGraphicsExtractor g, String text, int right, int y, int colour) {
        g.text(font, text, right - font.width(text), y, colour, false);
    }

    private record Hint(String left, int leftColour, @Nullable String right, int rightColour) {
        static Hint of(String left, int colour) {
            return new Hint(left, colour, null, 0);
        }

        static Hint of(Component left, int colour) {
            return of(left.getString(), colour);
        }
    }

    enum Mode {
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

        Row(AttributeCatalog.Entry entry) {
            this.entry = entry;
            this.name = entry.displayName().getString();
            this.lowName = name.toLowerCase(Locale.ROOT);
            this.lowId = entry.id().toString().toLowerCase(Locale.ROOT);
            this.lowPath = entry.id().getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
            this.lowNs = entry.id().getNamespace().toLowerCase(Locale.ROOT);
        }
    }

    enum Sort {
        NAME("charmofsealing.sort.name"),
        MOD("charmofsealing.sort.mod"),
        SEALED("charmofsealing.sort.sealed");

        final String key;

        Sort(String key) {
            this.key = key;
        }

        Sort next() {
            return values()[(ordinal() + 1) % values().length];
        }
    }
}
