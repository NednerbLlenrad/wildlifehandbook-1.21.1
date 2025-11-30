// HandbookLoginSync.java
package com.dookiemaster.wildlifehandbook;

import com.dookiemaster.wildlifehandbook.capability.HandbookCapabilityImpl;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class HandbookLoginSync {
    private HandbookLoginSync() {}

    public static void register() {
        NeoForge.EVENT_BUS.register(HandbookLoginSync.class);
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        HandbookCapabilityImpl data = sp.getData(HandbookAttachments.HANDBOOK.get());
        sp.setData(HandbookAttachments.HANDBOOK.get(), data); // re-set to trigger sync
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        HandbookCapabilityImpl data = sp.getData(HandbookAttachments.HANDBOOK.get());
        sp.setData(HandbookAttachments.HANDBOOK.get(), data);
    }

    @SubscribeEvent
    public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer sp)) return;
        HandbookCapabilityImpl data = sp.getData(HandbookAttachments.HANDBOOK.get());
        sp.setData(HandbookAttachments.HANDBOOK.get(), data);
    }
}
