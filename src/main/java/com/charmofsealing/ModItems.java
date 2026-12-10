package com.charmofsealing;

import com.charmofsealing.item.CharmOfSealingItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.DeferredRegister.Items;

public final class ModItems {
   public static final Items ITEMS = DeferredRegister.createItems("charmofsealing");
   public static final DeferredItem<Item> CHARM_OF_SEALING = ITEMS.registerItem("charm_of_sealing", CharmOfSealingItem::new, new Properties().stacksTo(1));

   private ModItems() {
   }
}
