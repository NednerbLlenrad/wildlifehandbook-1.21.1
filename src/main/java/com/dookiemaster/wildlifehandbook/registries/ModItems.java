package com.dookiemaster.wildlifehandbook.registries;

import com.dookiemaster.wildlifehandbook.WildlifeHandbookMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    private ModItems() {}

    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(Registries.ITEM, WildlifeHandbookMod.MODID);

    // The handbook item itself (rename id if yours used a different path)
        public static final DeferredHolder<Item, Item> HANDBOOK = ITEMS.register(
        "handbook",
        () -> new com.dookiemaster.wildlifehandbook.item.HandbookItem(
                new Item.Properties().stacksTo(1))
        );


    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
