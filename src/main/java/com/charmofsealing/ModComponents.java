package com.charmofsealing;

import com.charmofsealing.data.SealProfile;
import java.util.function.UnaryOperator;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponentType.Builder;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModComponents {
   public static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, "charmofsealing");
   public static final DeferredHolder<DataComponentType<?>, DataComponentType<SealProfile>> SEAL_PROFILE = register(
      "seal_profile", b -> b.persistent(SealProfile.CODEC).networkSynchronized(SealProfile.STREAM_CODEC)
   );

   private static <T> DeferredHolder<DataComponentType<?>, DataComponentType<T>> register(String name, UnaryOperator<Builder<T>> builder) {
      return COMPONENTS.register(name, () -> builder.apply(DataComponentType.builder()).build());
   }

   private ModComponents() {
   }
}
