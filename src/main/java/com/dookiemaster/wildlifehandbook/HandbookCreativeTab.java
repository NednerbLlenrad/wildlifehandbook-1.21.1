package com.dookiemaster.wildlifehandbook;

import com.dookiemaster.wildlifehandbook.registries.ModItems;
import net.minecraft.world.item.CreativeModeTabs;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;

// No @SubscribeEvent and no @EventBusSubscriber here
public final class HandbookCreativeTab {
    private HandbookCreativeTab() {}

    public static void onBuildTabs(net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey().equals(net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES)) {
            e.accept(ModItems.HANDBOOK.get());
        }
    }
}

