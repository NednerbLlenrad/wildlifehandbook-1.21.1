package com.dookiemaster.wildlifehandbook;

import com.dookiemaster.wildlifehandbook.capability.HandbookCapabilityImpl;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.stream.Collectors;

public final class WildlifeHandbookClient {
    private static boolean printedOnce = false;

    private WildlifeHandbookClient() {}

    /** Called from DistExecutor in the mod constructor (client-only) */
    public static void register() {
        NeoForge.EVENT_BUS.addListener(WildlifeHandbookClient::onClientTickPost);
    }

    private static void onClientTickPost(ClientTickEvent.Post event) {
        if (printedOnce) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null || mc.level == null) return;

        HandbookCapabilityImpl data = mc.player.getData(HandbookAttachments.HANDBOOK.get());
        int total = data.getUnlockedMobs().size();

        List<String> sample = data.getUnlockedMobs().stream()
                .limit(10)
                .map(ResourceLocation::toString)
                .collect(Collectors.toList());

        WildlifeHandbookMod.LOGGER.info("[WildlifeHandbook] Client has {} unlocked mobs. Sample: {}", total, sample);
        printedOnce = true;
    }
}
