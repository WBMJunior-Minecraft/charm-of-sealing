package com.charmofsealing.client.screen;

import com.charmofsealing.data.SealEntry;
import com.charmofsealing.event.SealingEnforcer;
import com.charmofsealing.menu.SealingMenu;
import com.charmofsealing.network.ToggleCharmPayload;
import com.charmofsealing.network.UpdateSealsPayload;
import com.charmofsealing.seal.AttributeCatalog;
import com.charmofsealing.seal.CapabilitySeal;
import com.charmofsealing.seal.SealCategory;
import com.charmofsealing.seal.SealDefinitions;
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
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class SealingScreen extends AbstractContainerScreen<SealingMenu> {
   static final int ROW_H = 14;
   private static final int CHROME_H = 130;
   private static final int MIN_W = 312;
   private static final int MAX_W = 440;
   private static final int MIN_ROWS = 7;
   private static final int MAX_ROWS = 24;
   private static final int DOCK_H = 40;
   static final int NOW_W = 52;
   static final int LIMIT_W = 80;
   static final int COL_BRASS = -1523078;
   static final int COL_TEXT = -1644826;
   static final int COL_DIM = -7566196;
   static final int COL_MUTED = -9803158;
   static final int COL_PENDING = -8399617;
   static final int COL_RULE = -12829636;
   static final int COL_WARN = -1531824;
   static final int COL_ERR = -40864;
   static final int COL_VALUE = -4276546;
   private static final int COL_COUNT = -11119018;
   private static final int COL_CONFIRM = -4177856;
   private static final int COL_CONFIRM_TEXT = -16192;
   private static final int[] TICKS = new int[]{-3649456, -2065862, -10832786, -6656039, -10839084, -9803158};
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
   private final Map<ResourceLocation, SealEntry> working = new HashMap<>();
   private final Map<ResourceLocation, SealEntry> lastSaved = new HashMap<>();
   private final List<SealingScreen.Row> all = new ArrayList<>();
   private List<SealingScreen.Row> filtered = new ArrayList<>();
   private final EnumMap<SealCategory, Integer> catTotal = new EnumMap<>(SealCategory.class);
   private final EnumMap<SealCategory, Integer> catSealed = new EnumMap<>(SealCategory.class);
   private int baseCount;
   private final EnumSet<SealCategory> cats = EnumSet.noneOf(SealCategory.class);
   private boolean sealedOnly;
   private SealingScreen.Sort sort = SealingScreen.Sort.NAME;
   private boolean presetMode;
   @Nullable
   SealingScreen.Row selected;
   private boolean selectedVisible;
   private SealingScreen.Mode mode = SealingScreen.Mode.VALUE;
   private SealingScreen.Mode lastMode = SealingScreen.Mode.VALUE;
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
   private EditBox search;
   private Button clearSearch;
   private ChipButton sealedChip;
   private Button sortButton;
   private AttributeList list;
   private ChipButton valueChip;
   private ChipButton percentChip;
   private EditBox box;
   private Button sealHereButton;
   private Button clearButton;
   private ChipButton allowChip;
   private ChipButton forbidChip;
   private Button saveButton;
   private Button revertButton;
   private Button closeButton;
   private int rows;
   private int dockY;
   private int footerY;

   public SealingScreen(SealingMenu menu, Inventory inventory, Component title) {
      super(menu, inventory, title);

      for (SealCategory c : SealCategory.values()) {
         this.catTotal.put(c, 0);
         this.catSealed.put(c, 0);
      }
   }

   protected void init() {
      this.imageWidth = Mth.clamp(this.width - 8, 312, 440);
      int available = Math.min(this.height - 8, 480);
      this.rows = Mth.clamp((available - 130) / 14, 7, 24);
      this.imageHeight = 130 + this.rows * 14;
      super.init();
      if (this.all.isEmpty()) {
         for (AttributeCatalog.Entry e : AttributeCatalog.forPlayer(this.minecraft.player)) {
            this.all.add(new SealingScreen.Row(e));
         }

         this.working.putAll(((SealingMenu)this.menu).profile().seals());
         this.lastSaved.putAll(((SealingMenu)this.menu).profile().seals());
      }

      int W = this.imageWidth;
      int L = this.leftPos + 8;
      int listH = this.rows * 14 + 4;
      this.dockY = 64 + listH + 2;
      this.footerY = this.imageHeight - 18;
      this.presetsButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.presets"), b -> this.togglePresets())
            .bounds(this.leftPos + W - 152, this.topPos + 3, 56, 14)
            .build()
      );
      this.presetsButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.presets")));
      this.toggleButton = (Button)this.addRenderableWidget(Button.builder(this.toggleLabel(), b -> {
         PacketDistributor.sendToServer(new ToggleCharmPayload(((SealingMenu)this.menu).hand()), new CustomPacketPayload[0]);
         b.setMessage(this.toggleLabel());
      }).bounds(this.leftPos + W - 92, this.topPos + 3, 84, 14).build());
      this.toggleButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.toggle")));
      this.buildChips(L, this.topPos + 22, W - 16);
      int fy = this.topPos + 38;
      this.search = new EditBox(this.font, L, fy, W - 179, 14, Component.translatable("charmofsealing.search"));
      this.search.setHint(Component.translatable("charmofsealing.search.hint"));
      this.search.setMaxLength(64);
      this.search.setResponder(s -> {
         if (!this.syncing) {
            this.refilter(AttributeList.ScrollMode.TOP);
         }
      });
      this.search.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.search")));
      this.addRenderableWidget(this.search);
      this.setInitialFocus(this.search);
      this.clearSearch = (Button)this.addRenderableWidget(Button.builder(Component.translatable("charmofsealing.button.clear_search"), b -> {
         this.search.setValue("");
         this.setFocused(this.search);
      }).bounds(this.leftPos + W - 169, fy, 14, 14).build());
      this.sealedChip = (ChipButton)this.addRenderableWidget(
         new ChipButton(this.leftPos + W - 153, fy, 45, 14, Component.translatable("charmofsealing.chip.sealed"), b -> {
            this.sealedOnly = !this.sealedOnly;
            this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
         })
      );
      this.sortButton = (Button)this.addRenderableWidget(Button.builder(Component.translatable(this.sort.key), b -> {
         this.sort = this.sort.next();
         b.setMessage(Component.translatable(this.sort.key));
         this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
      }).bounds(this.leftPos + W - 104, fy, 96, 14).build());
      this.sortButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.sort")));
      this.list = new AttributeList(this, this.minecraft, this.font, W - 12, listH, this.topPos + 64);
      this.list.updateSizeAndPosition(W - 12, listH, this.topPos + 64);
      this.list.setX(this.leftPos + 6);
      this.addRenderableWidget(this.list);
      int ey = this.topPos + this.dockY + 14;
      this.valueChip = (ChipButton)this.addRenderableWidget(
         new ChipButton(L, ey, 39, 14, Component.translatable("charmofsealing.mode.value"), b -> this.switchMode(SealingScreen.Mode.VALUE))
      );
      this.percentChip = (ChipButton)this.addRenderableWidget(
         new ChipButton(L + 41, ey, 70, 14, Component.translatable("charmofsealing.mode.percent"), b -> this.switchMode(SealingScreen.Mode.PERCENT))
      );
      this.box = new EditBox(this.font, L + 115, ey, W - 239, 14, Component.translatable("charmofsealing.box"));
      this.box.setMaxLength(12);
      this.box.setResponder(this::onLimitTyped);
      this.addRenderableWidget(this.box);
      this.sealHereButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.seal_here"), b -> this.sealHere()).bounds(this.leftPos + W - 112, ey, 60, 14).build()
      );
      this.sealHereButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.seal_here")));
      this.clearButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.clear"), b -> this.clearSeal()).bounds(this.leftPos + W - 48, ey, 40, 14).build()
      );
      this.clearButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.clear")));
      this.allowChip = (ChipButton)this.addRenderableWidget(
         new ChipButton(L, ey, 36, 14, Component.translatable("charmofsealing.bool.allow"), b -> this.setBoolean(false))
      );
      this.forbidChip = (ChipButton)this.addRenderableWidget(
         new ChipButton(L + 38, ey, 44, 14, Component.translatable("charmofsealing.bool.forbid"), b -> this.setBoolean(true))
      );
      int fyAbs = this.topPos + this.footerY;
      this.saveButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.save"), b -> this.save()).bounds(L, fyAbs, 60, 16).build()
      );
      this.saveButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.save")));
      this.revertButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.revert"), b -> this.revert()).bounds(L + 64, fyAbs, 60, 16).build()
      );
      this.revertButton.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.revert")));
      this.closeButton = (Button)this.addRenderableWidget(
         Button.builder(Component.translatable("charmofsealing.button.close"), b -> this.onClose()).bounds(this.leftPos + W - 68, fyAbs, 60, 16).build()
      );
      this.recomputeDirty();
      this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
      this.syncEditor();
   }

   private void buildChips(int x0, int y, int avail) {
      this.catChips.clear();
      List<Component> labels = new ArrayList<>();
      labels.add(Component.translatable("charmofsealing.chip.all"));

      for (SealCategory c : SealCategory.values()) {
         labels.add(c.label());
      }

      int base = 2 * (labels.size() - 1);

      for (Component c : labels) {
         base += this.font.width(c) + 12;
      }

      int countW = this.font.width(" " + this.all.size());
      this.chipCounts = (avail - base) / labels.size() >= countW;
      int reserve = this.chipCounts ? countW : 0;
      base += reserve * labels.size();
      int pad = Mth.clamp((avail - base) / labels.size(), 0, 20);
      int x = x0;

      for (int i = 0; i < labels.size(); i++) {
         int w = this.font.width((FormattedText)labels.get(i)) + 12 + pad + reserve;
         ChipButton chip;
         if (i == 0) {
            chip = new ChipButton(x, y, w, 14, labels.get(i), b -> {
               this.cats.clear();
               this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
            });
            this.allChip = chip;
         } else {
            SealCategory cat = SealCategory.values()[i - 1];
            chip = new ChipButton(x, y, w, 14, labels.get(i), b -> this.onCategoryChip(cat));
            this.catChips.put(cat, chip);
         }

         this.addRenderableWidget(chip);
         x += w + 2;
      }
   }

   private void onCategoryChip(SealCategory cat) {
      if (!hasControlDown() && !hasShiftDown()) {
         if (this.cats.size() == 1 && this.cats.contains(cat)) {
            this.cats.clear();
         } else {
            this.cats.clear();
            this.cats.add(cat);
         }
      } else if (!this.cats.remove(cat)) {
         this.cats.add(cat);
      }

      this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
   }

   private Component toggleLabel() {
      return Component.translatable(((SealingMenu)this.menu).profile().active() ? "charmofsealing.button.deactivate" : "charmofsealing.button.activate");
   }

   static int tickColour(SealCategory category) {
      return TICKS[category.ordinal() % TICKS.length];
   }

   private void refilter(AttributeList.ScrollMode scroll) {
      String raw = this.search == null ? "" : this.search.getValue().trim().toLowerCase(Locale.ROOT);
      String ns = null;
      boolean onlySealed = this.sealedOnly;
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
      List<SealingScreen.Row> base = new ArrayList<>();

      for (SealingScreen.Row r : this.all) {
         if (this.passesNonCategory(r, onlySealed, ns) && (q.isEmpty() || r.lowName.contains(q) || r.lowId.contains(q) || r.lowPath.contains(q))) {
            base.add(r);
         }
      }

      if (base.isEmpty() && !q.isEmpty()) {
         for (SealingScreen.Row rx : this.all) {
            if (this.passesNonCategory(rx, onlySealed, ns) && (initials(rx.lowName).startsWith(q) || initials(rx.lowPath).startsWith(q))) {
               base.add(rx);
            }
         }
      }

      for (SealCategory c : SealCategory.values()) {
         this.catTotal.put(c, 0);
         this.catSealed.put(c, 0);
      }

      for (SealingScreen.Row rxx : base) {
         this.catTotal.merge(rxx.entry.category(), 1, Integer::sum);
         if (this.isSealed(rxx)) {
            this.catSealed.merge(rxx.entry.category(), 1, Integer::sum);
         }
      }

      this.baseCount = base.size();
      List<SealingScreen.Row> out = new ArrayList<>();

      for (SealingScreen.Row rxxx : base) {
         if (this.cats.isEmpty() || this.cats.contains(rxxx.entry.category())) {
            out.add(rxxx);
         }
      }

      out.sort(this.comparator());
      this.filtered = out;
      this.selectedVisible = this.selected != null && this.filtered.contains(this.selected);
      this.updateChips();
      if (this.list != null) {
         this.list.rebuild(this.buildLines(), this.selected, scroll);
      }
   }

   private boolean passesNonCategory(SealingScreen.Row r, boolean onlySealed, @Nullable String ns) {
      return onlySealed && !this.isSealed(r) ? false : ns == null || r.lowNs.contains(ns);
   }

   private Comparator<SealingScreen.Row> comparator() {
      Comparator<SealingScreen.Row> byName = Comparator.<SealingScreen.Row, String>comparing(r -> r.lowName).thenComparing(r -> r.lowId);
      return this.sort == SealingScreen.Sort.MOD ? Comparator.<SealingScreen.Row, String>comparing(r -> r.lowNs).thenComparing(byName) : byName;
   }

   private List<AttributeList.Line> buildLines() {
      List<AttributeList.Line> out = new ArrayList<>();
      if (this.presetMode) {
         for (CapabilitySeal preset : SealDefinitions.ALL) {
            out.add(AttributeList.Line.preset(preset));
         }

         return out;
      } else {
         List<List<SealingScreen.Row>> groups = new ArrayList<>();
         List<String> labels = new ArrayList<>();
         List<SealingScreen.Row> pool = this.filtered;
         if (this.sort == SealingScreen.Sort.SEALED) {
            List<SealingScreen.Row> sealed = new ArrayList<>();
            List<SealingScreen.Row> unsealed = new ArrayList<>();

            for (SealingScreen.Row r : pool) {
               (this.isSealed(r) ? sealed : unsealed).add(r);
            }

            if (!sealed.isEmpty()) {
               groups.add(sealed);
               labels.add(Component.translatable("charmofsealing.group.sealed").getString());
            }

            pool = unsealed;
         }

         for (SealCategory c : SealCategory.values()) {
            List<SealingScreen.Row> group = new ArrayList<>();

            for (SealingScreen.Row r : pool) {
               if (r.entry.category() == c) {
                  group.add(r);
               }
            }

            if (!group.isEmpty()) {
               groups.add(group);
               labels.add(c.label().getString().toUpperCase(Locale.ROOT));
            }
         }

         boolean headers = groups.size() > 1;

         for (int i = 0; i < groups.size(); i++) {
            if (headers) {
               out.add(
                  AttributeList.Line.header(
                     Component.translatable("charmofsealing.group.header", new Object[]{labels.get(i), groups.get(i).size()}).getString()
                  )
               );
            }

            for (SealingScreen.Row rx : groups.get(i)) {
               out.add(AttributeList.Line.row(rx));
            }
         }

         return out;
      }
   }

   private void updateChips() {
      boolean enabled = !this.presetMode;
      this.allChip.lit = this.cats.isEmpty();
      this.allChip.active = enabled;
      this.allChip.setMessage(this.chipLabel(Component.translatable("charmofsealing.chip.all"), this.baseCount));
      this.allChip
         .setTooltip(
            Tooltip.create(
               Component.translatable("charmofsealing.tooltip.chip.all")
                  .append("\n")
                  .append(Component.translatable("charmofsealing.tooltip.chip.counts", new Object[]{this.baseCount, this.working.size()}))
            )
         );

      for (SealCategory c : SealCategory.values()) {
         ChipButton chip = this.catChips.get(c);
         chip.lit = this.cats.contains(c);
         chip.active = enabled;
         chip.setMessage(this.chipLabel(c.label(), this.catTotal.get(c)));
         chip.setTooltip(
            Tooltip.create(
               Component.translatable("charmofsealing.tooltip.chip.counts", new Object[]{this.catTotal.get(c), this.catSealed.get(c)})
                  .append("\n")
                  .append(Component.translatable("charmofsealing.tooltip.chip.category"))
            )
         );
      }

      this.sealedChip.lit = this.sealedOnly;
      this.sealedChip.active = enabled;
      this.sealedChip.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.chip.sealed", new Object[]{this.working.size()})));
      this.search.active = enabled;
      this.search.setEditable(enabled);
      this.clearSearch.active = enabled;
      this.sortButton.active = enabled;
   }

   private Component chipLabel(Component label, int count) {
      return (Component)(this.chipCounts ? label.copy().append(" " + count) : label);
   }

   private static String initials(String text) {
      StringBuilder sb = new StringBuilder();
      boolean boundary = true;

      for (char c : text.toCharArray()) {
         if (c != ' ' && c != '_' && c != '.' && c != ':') {
            if (boundary) {
               sb.append(c);
            }

            boundary = false;
         } else {
            boundary = true;
         }
      }

      return sb.toString();
   }

   SealEntry sealOf(SealingScreen.Row row) {
      return this.working.getOrDefault(row.entry.id(), SealEntry.EMPTY);
   }

   boolean isSealed(SealingScreen.Row row) {
      return this.working.containsKey(row.entry.id());
   }

   boolean isPending(SealingScreen.Row row) {
      return !Objects.equals(this.working.get(row.entry.id()), this.lastSaved.get(row.entry.id()));
   }

   double unsealed(SealingScreen.Row row) {
      AttributeInstance inst = this.minecraft.player.getAttribute(row.entry.holder());
      if (inst == null) {
         return 0.0;
      } else {
         ResourceLocation ours = SealingEnforcer.modifierIdFor(row.entry.id());
         if (!inst.hasModifier(ours)) {
            return inst.getValue();
         } else {
            AttributeInstance scratch = new AttributeInstance(row.entry.holder(), i -> {});
            scratch.setBaseValue(inst.getBaseValue());

            for (AttributeModifier m : inst.getModifiers()) {
               if (!m.id().equals(ours)) {
                  scratch.addTransientModifier(m);
               }
            }

            return scratch.getValue();
         }
      }
   }

   static boolean isBinding(SealEntry seal, double unsealed) {
      return seal.effectiveCeiling(unsealed).map(c -> unsealed > c + 1.0E-9).orElse(false) || seal.floor().map(f -> unsealed < f - 1.0E-9).orElse(false);
   }

   static String fmt(double v) {
      return !Double.isFinite(v) ? String.valueOf(v) : BigDecimal.valueOf(v).round(new MathContext(6)).stripTrailingZeros().toPlainString();
   }

   private static String shown(SealingScreen.Row row, double v) {
      return row.entry.formatted(v).getString();
   }

   String limitCell(SealingScreen.Row row, SealEntry seal) {
      String text;
      if (row.entry.isBoolean() && seal.ceiling().isPresent()) {
         text = Component.translatable("charmofsealing.cell.forbidden").getString();
      } else if (seal.ratio().isPresent() && seal.ceiling().isPresent()) {
         text = Component.translatable("charmofsealing.cell.both", new Object[]{fmt(seal.ratio().get() * 100.0), fmt(seal.ceiling().get())}).getString();
      } else if (seal.ratio().isPresent()) {
         text = Component.translatable("charmofsealing.cell.percent", new Object[]{fmt(seal.ratio().get() * 100.0)}).getString();
      } else {
         if (!seal.ceiling().isPresent()) {
            return Component.translatable("charmofsealing.cell.legacy_floor", new Object[]{fmt(seal.floor().orElse(0.0))}).getString();
         }

         text = Component.translatable("charmofsealing.cell.value", new Object[]{fmt(seal.ceiling().get())}).getString();
      }

      return seal.floor().isPresent() ? text + "*" : text;
   }

   Component limitTooltip(SealingScreen.Row row, SealEntry seal, double unsealed, boolean pending) {
      MutableComponent out = Component.empty();
      if (row.entry.isBoolean() && seal.ceiling().isPresent()) {
         out.append(Component.translatable("charmofsealing.tip.forbidden"));
      } else {
         if (seal.ratio().isPresent()) {
            double cap = seal.ratio().get() * unsealed;
            out.append(Component.translatable("charmofsealing.tip.percent", new Object[]{fmt(seal.ratio().get() * 100.0), fmt(cap), shown(row, cap)}));
         }

         if (seal.ceiling().isPresent()) {
            if (!out.getString().isEmpty()) {
               out.append("\n");
            }

            out.append(Component.translatable("charmofsealing.tip.value", new Object[]{fmt(seal.ceiling().get()), shown(row, seal.ceiling().get())}));
         }
      }

      if (seal.floor().isPresent()) {
         if (!out.getString().isEmpty()) {
            out.append("\n");
         }

         out.append(
            Component.translatable("charmofsealing.tip.legacy_floor", new Object[]{fmt(seal.floor().get()), shown(row, seal.floor().get())})
               .withStyle(s -> s.withColor(-1531824))
         );
      }

      if (pending) {
         out.append("\n").append(Component.translatable("charmofsealing.tip.unsaved").withStyle(s -> s.withColor(-8399617)));
      }

      return out;
   }

   void onRowSelected(SealingScreen.Row row) {
      this.selectedVisible = true;
      if (row != this.selected) {
         this.selected = row;
         this.note = null;
         this.mode = this.modeOf(row);
         this.syncEditor();
      }
   }

   private SealingScreen.Mode modeOf(SealingScreen.Row row) {
      SealEntry seal = this.sealOf(row);
      if (seal.ratio().isPresent()) {
         return SealingScreen.Mode.PERCENT;
      } else {
         return seal.ceiling().isPresent() ? SealingScreen.Mode.VALUE : this.lastMode;
      }
   }

   private void put(SealingScreen.Row row, SealEntry entry) {
      if (entry.isEmpty()) {
         this.working.remove(row.entry.id());
      } else {
         this.working.put(row.entry.id(), entry);
      }

      this.note = null;
      this.recomputeDirty();
      this.refilter(AttributeList.ScrollMode.KEEP);
   }

   private void recomputeDirty() {
      this.dirty = !this.working.equals(this.lastSaved);
      Set<ResourceLocation> ids = new HashSet<>(this.working.keySet());
      ids.addAll(this.lastSaved.keySet());
      int n = 0;

      for (ResourceLocation id : ids) {
         if (!Objects.equals(this.working.get(id), this.lastSaved.get(id))) {
            n++;
         }
      }

      this.unsavedCount = n;
      if (this.saveButton != null) {
         this.saveButton.active = this.dirty;
         this.revertButton.active = this.dirty;
      }
   }

   private void syncEditor() {
      boolean has = this.selected != null && !this.presetMode && !this.confirmingClose;
      boolean bool = has && this.selected.entry.isBoolean();
      boolean numeric = has && !bool;
      this.valueChip.visible = numeric;
      this.percentChip.visible = numeric;
      this.box.visible = numeric;
      this.sealHereButton.visible = numeric;
      this.allowChip.visible = bool;
      this.forbidChip.visible = bool;
      this.clearButton.visible = has;
      this.saveButton.active = this.dirty;
      this.revertButton.active = this.dirty;
      this.closeButton.setMessage(Component.translatable(this.confirmingClose ? "charmofsealing.button.discard" : "charmofsealing.button.close"));
      this.updateChips();
      if (has) {
         SealEntry seal = this.sealOf(this.selected);
         if (bool) {
            boolean forbidden = seal.ceiling().isPresent();
            this.allowChip.lit = !forbidden;
            this.forbidChip.lit = forbidden;
         } else {
            this.valueChip.lit = this.mode == SealingScreen.Mode.VALUE;
            this.percentChip.lit = this.mode == SealingScreen.Mode.PERCENT;
            this.valueChip
               .setTooltip(
                  Tooltip.create(
                     Component.translatable("charmofsealing.tooltip.mode.value")
                        .append(
                           this.mode == SealingScreen.Mode.VALUE
                              ? Component.empty()
                              : Component.literal("\n").append(Component.translatable("charmofsealing.tooltip.mode.switch"))
                        )
                  )
               );
            this.percentChip
               .setTooltip(
                  Tooltip.create(
                     Component.translatable("charmofsealing.tooltip.mode.percent")
                        .append(
                           this.mode == SealingScreen.Mode.PERCENT
                              ? Component.empty()
                              : Component.literal("\n").append(Component.translatable("charmofsealing.tooltip.mode.switch"))
                        )
                  )
               );
            this.syncing = true;
            if (this.mode == SealingScreen.Mode.VALUE) {
               this.box.setFilter(s -> s.isEmpty() || s.equals("-") || s.matches("-?\\d*\\.?\\d*"));
               this.box.setHint(Component.translatable("charmofsealing.box.hint.value"));
               this.box.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.box.value")));
               this.box.setValue(seal.ceiling().map(SealingScreen::fmt).orElse(""));
            } else {
               this.box.setFilter(s -> s.isEmpty() || s.matches("\\d{0,3}(\\.\\d{0,2})?"));
               this.box.setHint(Component.translatable("charmofsealing.box.hint.percent"));
               this.box.setTooltip(Tooltip.create(Component.translatable("charmofsealing.tooltip.box.percent")));
               this.box.setValue(seal.ratio().map(r -> fmt(r * 100.0)).orElse(""));
            }

            this.box.setTextColor(-1644826);
            this.syncing = false;
         }
      }
   }

   private void onLimitTyped(String text) {
      if (!this.syncing && this.selected != null && !this.selected.entry.isBoolean()) {
         if (this.mode == SealingScreen.Mode.VALUE) {
            if (isBlankNumber(text)) {
               this.put(this.selected, SealEntry.EMPTY);
               this.box.setTextColor(-1644826);
               return;
            }

            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) {
               return;
            }

            double v = Mth.clamp(parsed.get(), this.selected.entry.min(), this.selected.entry.max());
            this.put(this.selected, SealEntry.ofCeiling(v));
            this.box.setTextColor(-1644826);
         } else {
            if (text.isEmpty()) {
               this.put(this.selected, SealEntry.EMPTY);
               this.box.setTextColor(-1644826);
               return;
            }

            Optional<Double> parsed = parse(text);
            if (parsed.isEmpty()) {
               return;
            }

            double pct = parsed.get();
            if (pct >= 1.0 && pct <= 100.0) {
               this.put(this.selected, SealEntry.ofRatio(pct / 100.0));
               this.box.setTextColor(-1644826);
            } else {
               this.box.setTextColor(-40864);
            }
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
      } catch (NumberFormatException var3) {
         return Optional.empty();
      }
   }

   private void switchMode(SealingScreen.Mode target) {
      if (this.selected != null && this.mode != target && !this.selected.entry.isBoolean()) {
         SealEntry seal = this.sealOf(this.selected);
         if (!seal.isEmpty()) {
            double u = this.unsealed(this.selected);
            Optional<Double> cap = seal.effectiveCeiling(u);
            if (u <= 0.0 || cap.isEmpty()) {
               this.note = Component.translatable("charmofsealing.hint.cannot_convert", new Object[]{shown(this.selected, u)});
               return;
            }

            if (target == SealingScreen.Mode.PERCENT) {
               double pct = Mth.clamp(Math.round(cap.get() / u * 1000.0) / 10.0, 1.0, 100.0);
               this.put(this.selected, SealEntry.ofRatio(pct / 100.0));
            } else {
               this.put(this.selected, SealEntry.ofCeiling(round6(cap.get())));
            }
         }

         this.mode = target;
         this.lastMode = target;
         this.syncEditor();
      }
   }

   private static double round6(double v) {
      return Double.isFinite(v) ? BigDecimal.valueOf(v).round(new MathContext(6)).doubleValue() : v;
   }

   private void sealHere() {
      if (this.selected != null && !this.selected.entry.isBoolean()) {
         this.mode = SealingScreen.Mode.VALUE;
         this.lastMode = SealingScreen.Mode.VALUE;
         double u = Mth.clamp(this.unsealed(this.selected), this.selected.entry.min(), this.selected.entry.max());
         this.put(this.selected, SealEntry.ofCeiling(u));
         this.syncEditor();
      }
   }

   private void clearSeal() {
      if (this.selected != null) {
         this.put(this.selected, SealEntry.EMPTY);
         this.syncEditor();
      }
   }

   private void setBoolean(boolean forbid) {
      if (this.selected != null) {
         this.put(this.selected, forbid ? SealEntry.ofCeiling(0.0) : SealEntry.EMPTY);
         this.syncEditor();
      }
   }

   private void togglePresets() {
      this.presetMode = !this.presetMode;
      this.note = null;
      this.refilter(this.presetMode ? AttributeList.ScrollMode.TOP : AttributeList.ScrollMode.CENTER_SELECTED);
      this.syncEditor();
   }

   void applyPreset(CapabilitySeal preset) {
      SealingScreen.Row first = null;

      for (ResourceLocation id : preset.attributes()) {
         for (SealingScreen.Row r : this.all) {
            if (r.entry.id().equals(id)) {
               AttributeInstance inst = this.minecraft.player.getAttribute(r.entry.holder());
               double base = inst == null ? 0.0 : inst.getBaseValue();
               double cap = r.entry.isBoolean() ? 0.0 : Mth.clamp(base, r.entry.min(), r.entry.max());
               this.working.put(r.entry.id(), SealEntry.ofCeiling(cap));
               if (first == null) {
                  first = r;
               }
            }
         }
      }

      this.presetMode = false;
      this.note = null;
      this.recomputeDirty();
      if (first != null) {
         this.selected = first;
         this.mode = this.modeOf(first);
      }

      this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
      this.syncEditor();
   }

   private void save() {
      PacketDistributor.sendToServer(new UpdateSealsPayload(((SealingMenu)this.menu).hand(), new HashMap<>(this.working)), new CustomPacketPayload[0]);
      this.lastSaved.clear();
      this.lastSaved.putAll(this.working);
      this.confirmingClose = false;
      this.recomputeDirty();
      if (this.selected != null) {
         this.mode = this.modeOf(this.selected);
      }

      this.syncEditor();
   }

   private void revert() {
      this.working.clear();
      this.working.putAll(this.lastSaved);
      this.confirmingClose = false;
      this.note = null;
      this.recomputeDirty();
      this.refilter(AttributeList.ScrollMode.KEEP);
      if (this.selected != null) {
         this.mode = this.modeOf(this.selected);
      }

      this.syncEditor();
   }

   protected void containerTick() {
      super.containerTick();
      if (this.toggleButton != null) {
         this.toggleButton.setMessage(this.toggleLabel());
      }
   }

   public boolean shouldCloseOnEsc() {
      return true;
   }

   public void onClose() {
      if (this.dirty && !this.confirmingClose) {
         this.confirmingClose = true;
         this.syncEditor();
      } else {
         super.onClose();
      }
   }

   public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
      return this.getFocused() != null && this.isDragging() && button == 0 && this.getFocused().mouseDragged(mx, my, button, dx, dy)
         ? true
         : super.mouseDragged(mx, my, button, dx, dy);
   }

   public boolean keyPressed(int key, int scan, int mods) {
      boolean inBox = this.getFocused() instanceof EditBox b && b.canConsumeInput();
      if (this.confirmingClose && key == 256) {
         this.confirmingClose = false;
         this.syncEditor();
         return true;
      } else if (key == 83 && hasControlDown()) {
         if (this.dirty) {
            this.save();
         }

         return true;
      } else if (key == 70 && hasControlDown()) {
         if (this.search.active) {
            this.setFocused(this.search);
         }

         return true;
      } else if (key == 266) {
         this.list.scrollBy(-(this.rows - 1) * 14);
         return true;
      } else if (key == 267) {
         this.list.scrollBy((this.rows - 1) * 14);
         return true;
      } else if (!inBox && key == 268) {
         this.list.setScrollAmount(0.0);
         return true;
      } else if (!inBox && key == 269) {
         this.list.setScrollAmount(this.list.getMaxScroll());
         return true;
      } else if (this.getFocused() != this.search || key != 257 && key != 335) {
         if (this.getFocused() == this.search && key == 264) {
            this.setFocused(this.list);
            if (this.list.getSelected() == null) {
               this.selectFirst(false);
            }

            return true;
         } else if (this.getFocused() == this.list && (key == 257 || key == 335) && this.box.visible) {
            this.focusBox();
            return true;
         } else if (!inBox && key == 261 && this.selected != null && !this.presetMode && !this.confirmingClose) {
            this.clearSeal();
            return true;
         } else if (!inBox) {
            return super.keyPressed(key, scan, mods);
         } else {
            EditBox focusedBox = (EditBox)this.getFocused();
            if (key == 256) {
               this.setFocused(null);
               return true;
            } else {
               return key == 258 ? super.keyPressed(key, scan, mods) : focusedBox.keyPressed(key, scan, mods) || focusedBox.canConsumeInput();
            }
         }
      } else {
         this.selectFirst(true);
         return true;
      }
   }

   private void selectFirst(boolean thenBox) {
      AttributeList.Item first = this.list.firstSelectable();
      if (first != null) {
         if (first.row != null) {
            this.list.setSelected(first);
         }

         if (thenBox && this.box.visible) {
            this.focusBox();
         } else {
            this.setFocused(this.list);
         }
      }
   }

   private void focusBox() {
      this.setFocused(this.box);
      this.box.moveCursorToEnd(false);
      this.box.setHighlightPos(0);
   }

   public void resize(Minecraft mc, int w, int h) {
      String query = this.search == null ? "" : this.search.getValue();
      super.resize(mc, w, h);
      this.syncing = true;
      this.search.setValue(query);
      this.syncing = false;
      this.refilter(AttributeList.ScrollMode.CENTER_SELECTED);
      this.syncEditor();
   }

   protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
      int x = this.leftPos;
      int y = this.topPos;
      int W = this.imageWidth;
      g.fill(x, y, x + W, y + this.imageHeight, -266724838);
      g.renderOutline(x, y, W, this.imageHeight, -10855846);
      g.fill(x + 1, y + 1, x + W - 1, y + 19, -14277082);
      g.fill(x + 1, y + 19, x + W - 1, y + 20, -12829636);
      g.fill(x + 6, y + 63, x + W - 6, y + 64, -12829636);
      g.fill(x + 6, y + this.dockY - 1, x + W - 6, y + this.dockY, -12829636);
      g.fill(x + 6, y + this.dockY, x + W - 6, y + this.dockY + 40, -15263977);
      g.renderOutline(x + 6, y + this.dockY, W - 12, 40, this.confirmingClose ? -4177856 : -12829636);
   }

   protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
      int W = this.imageWidth;
      g.drawString(this.font, this.font.plainSubstrByWidth(this.title.getString(), 140), 8, 6, -1523078, false);
      int limitRight = W - 20;
      int nowRight = limitRight - 80 - 6;
      int nameRight = nowRight - 52 - 6;
      if (this.presetMode) {
         g.drawString(this.font, Component.translatable("charmofsealing.column.preset"), 12, 55, -9803158, false);
         this.drawRight(g, Component.translatable("charmofsealing.column.preset_desc").getString(), limitRight, 55, -9803158);
      } else {
         g.drawString(this.font, Component.translatable("charmofsealing.column.attribute"), 12, 55, -9803158, false);
         this.drawRight(
            g, Component.translatable("charmofsealing.count", new Object[]{this.filtered.size(), this.all.size()}).getString(), nameRight, 55, -11119018
         );
         this.drawRight(g, Component.translatable("charmofsealing.column.now").getString(), nowRight, 55, -9803158);
         this.drawRight(g, Component.translatable("charmofsealing.column.limit").getString(), limitRight, 55, -9803158);
         int mx = mouseX - this.leftPos;
         int my = mouseY - this.topPos;
         if (my >= 53 && my < 63 && mx >= nowRight - 52 && mx <= nowRight) {
            this.setTooltipForNextRenderPass(Component.translatable("charmofsealing.tooltip.column.now"));
         }
      }

      this.renderEditor(g, W);
      if (this.dirty && !this.confirmingClose) {
         g.drawString(this.font, Component.translatable("charmofsealing.unsaved", new Object[]{this.unsavedCount}), 140, this.footerY + 4, -8399617, false);
      }
   }

   private void renderEditor(GuiGraphics g, int W) {
      int y1 = this.dockY + 3;
      int y3 = this.dockY + 30;
      int avail = W - 16;
      if (this.confirmingClose) {
         g.drawString(this.font, Component.translatable("charmofsealing.confirm.title"), 8, y1, -16192, false);
         g.drawString(this.font, Component.translatable("charmofsealing.confirm.body1"), 8, this.dockY + 16, -7566196, false);
         g.drawString(this.font, Component.translatable("charmofsealing.confirm.body2"), 8, y3, -7566196, false);
      } else if (this.presetMode) {
         g.drawString(this.font, Component.translatable("charmofsealing.editor.presets"), 8, y1, -9803158, false);
         g.drawString(this.font, Component.translatable("charmofsealing.editor.presets2"), 8, y3, -9803158, false);
      } else if (this.selected == null) {
         g.drawString(this.font, Component.translatable("charmofsealing.editor.empty"), 8, y1, -9803158, false);
      } else {
         String name = this.font.plainSubstrByWidth(this.selected.name, avail * 55 / 100);
         g.drawString(this.font, name, 8, y1, -1644826, false);
         int nameEnd = 8 + this.font.width(name);
         if (!this.selectedVisible) {
            String hidden = Component.translatable("charmofsealing.editor.hidden").getString();
            g.drawString(this.font, hidden, nameEnd + 4, y1, -9803158, false);
            nameEnd += 4 + this.font.width(hidden);
         }

         int idRoom = W - 8 - (nameEnd + 8);
         if (idRoom >= 24) {
            this.drawRight(g, this.font.plainSubstrByWidth(this.selected.entry.id().toString(), idRoom), W - 8, y1, -9803158);
         }

         SealingScreen.Hint hint = this.buildHint();
         String left = this.font.plainSubstrByWidth(hint.left, avail);
         g.drawString(this.font, left, 8, y3, hint.leftColour, false);
         if (hint.right != null) {
            int room = avail - this.font.width(left) - 8;
            if (room >= 40) {
               this.drawRight(g, this.font.plainSubstrByWidth(hint.right, room), W - 8, y3, hint.rightColour);
            }
         }
      }
   }

   private SealingScreen.Hint buildHint() {
      SealingScreen.Row row = this.selected;
      SealEntry seal = this.sealOf(row);
      double u = this.unsealed(row);
      boolean pending = this.isPending(row);
      boolean active = ((SealingMenu)this.menu).profile().active();
      if (this.note != null) {
         return SealingScreen.Hint.of(this.note, -1531824);
      } else if (row.entry.isBoolean()) {
         return seal.ceiling().isPresent()
            ? SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.bool.forbidden"), pending ? -8399617 : -1523078)
            : SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.bool.allowed", new Object[]{shown(row, u)}), pending ? -8399617 : -7566196);
      } else if (seal.floor().isPresent()) {
         return SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.legacy_floor", new Object[]{fmt(seal.floor().get())}), -1531824);
      } else {
         String text = this.box.getValue();
         String normal = shown(row, u);
         if (this.mode == SealingScreen.Mode.VALUE) {
            Optional<Double> parsed = isBlankNumber(text) ? Optional.empty() : parse(text);
            if (!parsed.isEmpty() && !seal.isEmpty()) {
               double v = parsed.get();
               double c = Mth.clamp(v, row.entry.min(), row.entry.max());
               if (c != v) {
                  return SealingScreen.Hint.of(
                     Component.translatable("charmofsealing.hint.out_of_range", new Object[]{fmt(v), fmt(row.entry.min()), fmt(row.entry.max()), fmt(c)}),
                     -1531824
                  );
               } else {
                  boolean binding = u > c + 1.0E-9;
                  String left = Component.translatable("charmofsealing.cell.value", new Object[]{fmt(c)}).getString();
                  String inGame = shown(row, c);
                  if (!binding && !inGame.equals(fmt(c))) {
                     left = left + Component.translatable("charmofsealing.hint.in_game", new Object[]{inGame}).getString();
                  }

                  return new SealingScreen.Hint(
                     left, pending ? -8399617 : (binding ? -1523078 : -7566196), this.normalReadout(row, u, c, binding, active), binding ? -1523078 : -7566196
                  );
               }
            } else {
               return SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.none", new Object[]{normal, fmt(u)}), pending ? -8399617 : -7566196);
            }
         } else {
            Optional<Double> parsed = parse(text);
            if (!text.isEmpty() && !seal.isEmpty()) {
               if (!parsed.isEmpty() && !(parsed.get() < 1.0) && !(parsed.get() > 100.0)) {
                  double pct = parsed.get();
                  if (pct >= 100.0) {
                     return SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.percent_full"), -9803158);
                  } else {
                     double c = pct / 100.0 * u;
                     boolean binding = u > c + 1.0E-9;
                     String left = Component.translatable("charmofsealing.hint.percent", new Object[]{fmt(pct), fmt(c)}).getString();
                     String right;
                     int rightColour;
                     if (seal.ceiling().isPresent() && seal.ratio().isPresent()) {
                        right = Component.translatable("charmofsealing.hint.also_ceiling", new Object[]{fmt(seal.ceiling().get())}).getString();
                        rightColour = -1531824;
                     } else {
                        right = this.normalReadout(row, u, c, binding, active);
                        rightColour = binding ? -1523078 : -7566196;
                     }

                     return new SealingScreen.Hint(left, pending ? -8399617 : (binding ? -1523078 : -7566196), right, rightColour);
                  }
               } else {
                  return SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.percent_invalid"), -40864);
               }
            } else {
               return SealingScreen.Hint.of(Component.translatable("charmofsealing.hint.none", new Object[]{normal, fmt(u)}), pending ? -8399617 : -7566196);
            }
         }
      }
   }

   private String normalReadout(SealingScreen.Row row, double u, double cap, boolean binding, boolean active) {
      String normal = shown(row, u);
      if (!binding) {
         return Component.translatable("charmofsealing.hint.normal_free", new Object[]{normal}).getString();
      } else {
         String key = active ? "charmofsealing.hint.normal_capped" : "charmofsealing.hint.normal_capped_inactive";
         return Component.translatable(key, new Object[]{normal, shown(row, cap)}).getString();
      }
   }

   private void drawRight(GuiGraphics g, String text, int right, int y, int colour) {
      g.drawString(this.font, text, right - this.font.width(text), y, colour, false);
   }

   private record Hint(String left, int leftColour, @Nullable String right, int rightColour) {
      static SealingScreen.Hint of(String left, int colour) {
         return new SealingScreen.Hint(left, colour, null, 0);
      }

      static SealingScreen.Hint of(Component left, int colour) {
         return of(left.getString(), colour);
      }
   }

   static enum Mode {
      VALUE,
      PERCENT;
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
         this.lowName = this.name.toLowerCase(Locale.ROOT);
         this.lowId = entry.id().toString().toLowerCase(Locale.ROOT);
         this.lowPath = entry.id().getPath().replace('_', ' ').toLowerCase(Locale.ROOT);
         this.lowNs = entry.id().getNamespace().toLowerCase(Locale.ROOT);
      }
   }

   static enum Sort {
      NAME("charmofsealing.sort.name"),
      MOD("charmofsealing.sort.mod"),
      SEALED("charmofsealing.sort.sealed");

      final String key;

      private Sort(String key) {
         this.key = key;
      }

      SealingScreen.Sort next() {
         return values()[(this.ordinal() + 1) % values().length];
      }
   }
}
