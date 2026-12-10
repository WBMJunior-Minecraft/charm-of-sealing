package com.charmofsealing.client.screen;

import com.charmofsealing.data.SealEntry;
import com.charmofsealing.seal.CapabilitySeal;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.ObjectSelectionList.Entry;
import net.minecraft.client.gui.navigation.ScreenDirection;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

final class AttributeList extends ObjectSelectionList<AttributeList.Item> {
   private static final int BAR_GUTTER = 10;
   private static final int HIT_SLACK = 3;
   private final SealingScreen screen;
   private final Font font;

   AttributeList(SealingScreen screen, Minecraft mc, Font font, int width, int height, int y) {
      super(mc, width, height, y, 14);
      this.screen = screen;
      this.font = font;
      this.setRenderHeader(false, 0);
   }

   void rebuild(List<AttributeList.Line> lines, @Nullable SealingScreen.Row selectedRow, AttributeList.ScrollMode mode) {
      double keep = this.getScrollAmount();
      this.clearEntries();
      AttributeList.Item reselect = null;

      for (AttributeList.Line line : lines) {
         AttributeList.Item item = new AttributeList.Item(line);
         this.addEntry(item);
         if (line.row() != null && line.row() == selectedRow) {
            reselect = item;
         }
      }

      if (reselect != null) {
         super.setSelected(reselect);
      }

      switch (mode) {
         case TOP:
            this.setScrollAmount(0.0);
            break;
         case CENTER_SELECTED:
            if (reselect != null) {
               this.centerScrollOn(reselect);
            } else {
               this.setScrollAmount(0.0);
            }
            break;
         case KEEP:
            this.setScrollAmount(keep);
            if (reselect != null) {
               this.ensureVisible(reselect);
            }
      }
   }

   @Nullable
   AttributeList.Item firstSelectable() {
      for (AttributeList.Item item : this.children()) {
         if (item.header == null) {
            return item;
         }
      }

      return null;
   }

   void scrollBy(int pixels) {
      this.setScrollAmount(this.getScrollAmount() + pixels);
   }

   public void setSelected(@Nullable AttributeList.Item item) {
      super.setSelected(item);
      if (item != null && item.row != null) {
         this.screen.onRowSelected(item.row);
      }
   }

   @Nullable
   protected AttributeList.Item nextEntry(ScreenDirection direction) {
      return (AttributeList.Item)this.nextEntry(direction, e -> e.header == null);
   }

   protected void updateScrollingState(double mouseX, double mouseY, int button) {
      int sb = this.getScrollbarPosition();
      boolean inZone = mouseX >= sb - 3 && mouseX < sb + 6 + 3;
      super.updateScrollingState(inZone ? sb : mouseX, mouseY, button);
   }

   public boolean mouseClicked(double mouseX, double mouseY, int button) {
      int sb = this.getScrollbarPosition();
      if (button == 0 && this.getMaxScroll() > 0 && this.isMouseOver(mouseX, mouseY) && mouseX >= sb - 3 && mouseX < sb + 6 + 3) {
         int thumbH = Mth.clamp((int)((float)(this.height * this.height) / this.getMaxPosition()), 32, this.height - 8);
         int thumbTop = (int)this.getScrollAmount() * (this.height - thumbH) / this.getMaxScroll() + this.getY();
         if (mouseY < thumbTop || mouseY >= thumbTop + thumbH) {
            double frac = Mth.clamp((mouseY - this.getY() - thumbH / 2.0) / (this.height - thumbH), 0.0, 1.0);
            this.setScrollAmount(frac * this.getMaxScroll());
         }
      }

      return super.mouseClicked(mouseX, mouseY, button);
   }

   public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
      this.setScrollAmount(this.getScrollAmount() - scrollY * this.itemHeight * 3.0);
      return true;
   }

   public int getRowWidth() {
      return this.width - 4;
   }

   public int getRowLeft() {
      return this.getX() + 2;
   }

   protected int getScrollbarPosition() {
      return this.getX() + this.width - 8;
   }

   private int paintRight() {
      return this.getRowLeft() + this.getRowWidth() - 10;
   }

   protected void renderListBackground(GuiGraphics g) {
   }

   protected void renderListSeparators(GuiGraphics g) {
   }

   protected void renderDecorations(GuiGraphics g, int mouseX, int mouseY) {
   }

   protected void renderSelection(GuiGraphics g, int top, int width, int height, int outer, int inner) {
   }

   final class Item extends Entry<AttributeList.Item> {
      @Nullable
      final SealingScreen.Row row;
      @Nullable
      final CapabilitySeal preset;
      @Nullable
      final String header;

      Item(AttributeList.Line line) {
         this.row = line.row();
         this.preset = line.preset();
         this.header = line.header();
      }

      public Component getNarration() {
         if (this.header != null) {
            return Component.literal(this.header);
         } else {
            return this.preset != null ? this.preset.label() : this.row.entry.displayName();
         }
      }

      public boolean mouseClicked(double mouseX, double mouseY, int button) {
         if (this.header != null || button != 0) {
            return false;
         } else if (mouseX >= AttributeList.this.paintRight()) {
            return false;
         } else {
            if (this.preset != null) {
               AttributeList.this.screen.applyPreset(this.preset);
            } else {
               AttributeList.this.setSelected(this);
            }

            return true;
         }
      }

      public boolean keyPressed(int key, int scan, int mods) {
         if (this.preset == null || key != 257 && key != 335) {
            return false;
         } else {
            AttributeList.this.screen.applyPreset(this.preset);
            return true;
         }
      }

      public void render(GuiGraphics g, int index, int top, int left, int width, int height, int mouseX, int mouseY, boolean hovering, float partialTick) {
         int rowH = 14;
         int right = AttributeList.this.paintRight();
         int paintW = right - left;
         boolean hover = hovering && mouseX < right;
         int textY = top + 3;
         if (this.header != null) {
            g.fill(left, top, right, top + rowH, 419430399);
            g.drawString(AttributeList.this.font, this.header, left + 4, textY, -1523078, false);
         } else {
            if (hover) {
               g.fill(left, top, right, top + rowH, 587202559);
            }

            if (this.preset != null) {
               g.drawString(AttributeList.this.font, this.preset.label(), left + 6, textY, -1523078, false);
               String desc = AttributeList.this.font.plainSubstrByWidth(this.preset.description().getString(), paintW - 90);
               g.drawString(AttributeList.this.font, desc, right - 2 - AttributeList.this.font.width(desc), textY, -9803158, false);
            } else {
               if (index % 2 == 1) {
                  g.fill(left, top, right, top + rowH, 285212671);
               }

               if (AttributeList.this.screen.selected == this.row) {
                  g.fill(left, top, right, top + rowH, 870892154);
                  g.renderOutline(left, top, paintW, rowH, -1523078);
               }

               g.fill(left + 1, top + 2, left + 3, top + rowH - 2, SealingScreen.tickColour(this.row.entry.category()));
               int limitRight = right - 2;
               int nowRight = limitRight - 80 - 6;
               int nameRight = nowRight - 52 - 6;
               int nameLeft = left + 5;
               String name = AttributeList.this.font.plainSubstrByWidth(this.row.name, Math.max(20, nameRight - nameLeft));
               boolean truncated = name.length() < this.row.name.length();
               g.drawString(AttributeList.this.font, name, nameLeft, textY, -1644826, false);
               int nsLeft = nameLeft + AttributeList.this.font.width(name) + 4;
               int nsRoom = nameRight - nsLeft;
               boolean nsShown = nsRoom >= 12;
               if (nsShown) {
                  g.drawString(
                     AttributeList.this.font,
                     AttributeList.this.font.plainSubstrByWidth("·" + this.row.entry.id().getNamespace(), nsRoom),
                     nsLeft,
                     textY,
                     -9803158,
                     false
                  );
               }

               SealEntry seal = AttributeList.this.screen.sealOf(this.row);
               boolean sealed = !seal.isEmpty();
               double normal = AttributeList.this.screen.unsealed(this.row);
               boolean binding = sealed && SealingScreen.isBinding(seal, normal);
               String now = AttributeList.this.font.plainSubstrByWidth(this.row.entry.formatted(normal).getString(), 52);
               g.drawString(
                  AttributeList.this.font,
                  now,
                  nowRight - AttributeList.this.font.width(now),
                  textY,
                  !sealed ? -4276546 : (binding ? -1523078 : -7566196),
                  false
               );
               if (sealed) {
                  boolean pending = AttributeList.this.screen.isPending(this.row);
                  String cell = AttributeList.this.font.plainSubstrByWidth(AttributeList.this.screen.limitCell(this.row, seal), 80);
                  int colour = pending ? -8399617 : (seal.ceiling().isEmpty() && seal.ratio().isEmpty() ? -9803158 : -1523078);
                  g.drawString(AttributeList.this.font, cell, limitRight - AttributeList.this.font.width(cell), textY, colour, false);
                  if (hover && mouseX >= limitRight - 80 && mouseX <= limitRight) {
                     AttributeList.this.screen.setTooltipForNextRenderPass(AttributeList.this.screen.limitTooltip(this.row, seal, normal, pending));
                  }
               }

               if (hover && (truncated || !nsShown) && mouseX >= nameLeft && mouseX < nameRight) {
                  AttributeList.this.screen
                     .setTooltipForNextRenderPass(
                        Component.literal(this.row.name)
                           .append("\n")
                           .append(Component.literal(this.row.entry.id().toString()).withStyle(s -> s.withColor(-7566196)))
                     );
               }
            }
         }
      }
   }

   record Line(@Nullable SealingScreen.Row row, @Nullable CapabilitySeal preset, @Nullable String header) {
      static AttributeList.Line row(SealingScreen.Row row) {
         return new AttributeList.Line(row, null, null);
      }

      static AttributeList.Line preset(CapabilitySeal preset) {
         return new AttributeList.Line(null, preset, null);
      }

      static AttributeList.Line header(String text) {
         return new AttributeList.Line(null, null, text);
      }
   }

   static enum ScrollMode {
      TOP,
      CENTER_SELECTED,
      KEEP;
   }
}
