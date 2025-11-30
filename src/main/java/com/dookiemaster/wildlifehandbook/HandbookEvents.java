// HandbookEvents.java
package com.dookiemaster.wildlifehandbook;

import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

public final class HandbookEvents {
    private HandbookEvents() {}

    @SubscribeEvent
    public static void onMobKilled(LivingDeathEvent event) {
        if (!event.getEntity().level().isClientSide()) {
            var killer = event.getSource().getEntity();
            if (killer instanceof ServerPlayer sp) {
                var victim = event.getEntity();
                var mobId = BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType());

                var cur = sp.getData(HandbookAttachments.HANDBOOK.get());
                if (!cur.isUnlocked(mobId)) {
                    var next = cur.copy();
                    next.unlockMob(mobId);
                    sp.setData(HandbookAttachments.HANDBOOK.get(), next);

                    // push the whole set to the client
                    com.dookiemaster.wildlifehandbook.net.HandbookNet.syncTo(
                        sp,
                        new com.dookiemaster.wildlifehandbook.net.SyncUnlockedPayload(
                            new java.util.ArrayList<>(next.getUnlockedMobs())
                        )
                    );

                    sp.displayClientMessage(Component.literal("[Wildlife Handbook] Unlocked: " + mobId), true);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            var cur = sp.getData(HandbookAttachments.HANDBOOK.get());
            // optional copy; harmless either way
            sp.setData(HandbookAttachments.HANDBOOK.get(), cur.copy());

            // ensure client is in-sync on join
            com.dookiemaster.wildlifehandbook.net.HandbookNet.syncTo(
                sp,
                new com.dookiemaster.wildlifehandbook.net.SyncUnlockedPayload(
                    new java.util.ArrayList<>(cur.getUnlockedMobs())
                )
            );
        }
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            var cur = sp.getData(HandbookAttachments.HANDBOOK.get());
            sp.setData(HandbookAttachments.HANDBOOK.get(), cur.copy());

            com.dookiemaster.wildlifehandbook.net.HandbookNet.syncTo(
                sp,
                new com.dookiemaster.wildlifehandbook.net.SyncUnlockedPayload(
                    new java.util.ArrayList<>(cur.getUnlockedMobs())
                )
            );
        }
    }

    @SubscribeEvent
    public static void onDimChange(PlayerEvent.PlayerChangedDimensionEvent e) {
        if (e.getEntity() instanceof ServerPlayer sp) {
            var cur = sp.getData(HandbookAttachments.HANDBOOK.get());
            sp.setData(HandbookAttachments.HANDBOOK.get(), cur.copy());

            com.dookiemaster.wildlifehandbook.net.HandbookNet.syncTo(
                sp,
                new com.dookiemaster.wildlifehandbook.net.SyncUnlockedPayload(
                    new java.util.ArrayList<>(cur.getUnlockedMobs())
                )
            );
        }
    }
}
