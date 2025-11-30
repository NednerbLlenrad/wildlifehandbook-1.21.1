package com.dookiemaster.wildlifehandbook;

import com.dookiemaster.wildlifehandbook.capability.HandbookCapabilityImpl;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

public class HandbookData {

    public static void unlockMobForPlayer(ServerPlayer player, ResourceLocation mobId) {
        HandbookCapabilityImpl data = player.getData(HandbookAttachments.HANDBOOK.get());
        boolean wasNew = !data.isUnlocked(mobId);
        data.unlockMob(mobId);

        // Optionally re-set data for persistence, but packet handles client view:
        player.setData(HandbookAttachments.HANDBOOK.get(), data);

        if (wasNew) {
            player.sendSystemMessage(Component.literal("[Wildlife Handbook] Unlocked: " + mobId));
        }

        WildlifeHandbookMod.LOGGER.info("[WildlifeHandbook] Player {} now has {} unlocked mobs (added: {})",
                player.getGameProfile().getName(), data.getUnlockedMobs().size(), mobId);
    }


    public static boolean isMobUnlocked(ServerPlayer player, ResourceLocation mobId) {
        HandbookCapabilityImpl data = player.getData(HandbookAttachments.HANDBOOK.get());
        return data.isUnlocked(mobId);
    }
}
