package com.dookiemaster.wildlifehandbook.registries;

import com.dookiemaster.wildlifehandbook.WildlifeHandbookMod;
import com.dookiemaster.wildlifehandbook.capability.HandbookCapabilityImpl;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

public final class HandbookAttachments {
    private HandbookAttachments() {}

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, WildlifeHandbookMod.MODID);

// HandbookAttachments.java
        public static final DeferredHolder<AttachmentType<?>, AttachmentType<HandbookCapabilityImpl>> HANDBOOK =
        ATTACHMENTS.register("handbook", () ->
                AttachmentType.builder(HandbookCapabilityImpl::new)
                .serialize(HandbookCapabilityImpl.CODEC)
                .copyOnDeath()
                .build()
        );




    public static void register(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
    }
}
