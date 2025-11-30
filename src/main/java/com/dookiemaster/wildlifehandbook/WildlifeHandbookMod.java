package com.dookiemaster.wildlifehandbook;

import com.mojang.logging.LogUtils;
import org.slf4j.Logger;

import com.dookiemaster.wildlifehandbook.net.HandbookNet;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;
import com.dookiemaster.wildlifehandbook.registries.ModItems;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;

@net.neoforged.fml.common.Mod(WildlifeHandbookMod.MODID)
public final class WildlifeHandbookMod {
    public static final String MODID = "wildlifehandbook";
    public static final Logger LOGGER = LogUtils.getLogger(); // <-- put back

    public WildlifeHandbookMod(IEventBus modBus) {
        // MOD bus (registries / network)
        ModItems.register(modBus);
        HandbookAttachments.register(modBus);
        HandbookNet.register(modBus);

        // Mod-bus event (IModBusEvent)
        modBus.addListener(HandbookCreativeTab::onBuildTabs);

        // Game/common bus events
        NeoForge.EVENT_BUS.addListener(HandbookEvents::onMobKilled);
        NeoForge.EVENT_BUS.addListener(HandbookEvents::onLogin);
        NeoForge.EVENT_BUS.addListener(HandbookEvents::onRespawn);
        NeoForge.EVENT_BUS.addListener(HandbookEvents::onDimChange);
    }
}
