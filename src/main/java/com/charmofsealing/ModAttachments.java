package com.charmofsealing;

import com.charmofsealing.data.PlayerSealingData;
import java.util.function.Supplier;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries.Keys;

public final class ModAttachments {
   public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(Keys.ATTACHMENT_TYPES, "charmofsealing");
   public static final Supplier<AttachmentType<PlayerSealingData>> SEALING_DATA = ATTACHMENTS.register(
      "sealing_data", () -> AttachmentType.builder(holder -> new PlayerSealingData()).serialize(PlayerSealingData.CODEC).build()
   );

   private ModAttachments() {
   }
}
