package com.charmofsealing.seal;

import net.minecraft.network.chat.Component;

public enum SealCategory {
   SURVIVABILITY("survivability"),
   OFFENSE("offense"),
   MOVEMENT("movement"),
   MAGIC("magic"),
   UTILITY("utility"),
   OTHER("other");

   private final String key;

   private SealCategory(String key) {
      this.key = key;
   }

   public String key() {
      return this.key;
   }

   public Component label() {
      return Component.translatable("charmofsealing.category." + this.key);
   }
}
