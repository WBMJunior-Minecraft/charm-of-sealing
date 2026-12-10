package com.charmofsealing.compat;

import com.charmofsealing.ModItems;
import java.util.Optional;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import top.theillusivec4.curios.api.CuriosApi;

public final class CuriosCompat {
   private static final boolean LOADED = ModList.get().isLoaded("curios");

   public static Optional<ItemStack> findCharm(Player player) {
      if (!LOADED) {
         return Optional.empty();
      } else {
         try {
            return CuriosCompat.CuriosInternal.find(player);
         } catch (Throwable var2) {
            return Optional.empty();
         }
      }
   }

   private CuriosCompat() {
   }

   private static final class CuriosInternal {
      static Optional<ItemStack> find(Player player) {
         return CuriosApi.getCuriosInventory(player).flatMap(inv -> inv.findFirstCurio((Item)ModItems.CHARM_OF_SEALING.get())).map(slot -> slot.stack());
      }
   }
}
