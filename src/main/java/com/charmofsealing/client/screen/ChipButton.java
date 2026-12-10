package com.charmofsealing.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Button.OnPress;
import net.minecraft.network.chat.Component;

final class ChipButton extends Button {
   private static final int FILL_LIT = -11911905;
   private static final int FILL_UNLIT = -14540254;
   private static final int OUTLINE_HOVER = -7566196;
   boolean lit;

   ChipButton(int x, int y, int width, int height, Component label, OnPress onPress) {
      super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
   }

   protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
      g.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, this.lit ? -11911905 : -14540254);
      int outline = this.lit ? -1523078 : (this.isHoveredOrFocused() && this.active ? -7566196 : -12829636);
      g.renderOutline(this.getX(), this.getY(), this.width, this.height, outline);
      int text = !this.active ? -9803158 : (this.lit ? -1523078 : -7566196);
      Font font = Minecraft.getInstance().font;
      String label = font.plainSubstrByWidth(this.getMessage().getString(), this.width - 6);
      g.drawString(font, label, this.getX() + (this.width - font.width(label)) / 2, this.getY() + (this.height - 8) / 2, text, false);
   }
}
