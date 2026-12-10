package com.charmofsealing;

import com.charmofsealing.network.ToggleCharmPayload;
import com.charmofsealing.network.UpdateSealsPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class ModNetworking {
   public static void register(RegisterPayloadHandlersEvent event) {
      PayloadRegistrar registrar = event.registrar("charmofsealing").versioned("2");
      registrar.playToServer(UpdateSealsPayload.TYPE, UpdateSealsPayload.STREAM_CODEC, UpdateSealsPayload::handle);
      registrar.playToServer(ToggleCharmPayload.TYPE, ToggleCharmPayload.STREAM_CODEC, ToggleCharmPayload::handle);
   }

   private ModNetworking() {
   }
}
