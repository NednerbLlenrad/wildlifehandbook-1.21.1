package com.dookiemaster.wildlifehandbook.net;

import com.dookiemaster.wildlifehandbook.WildlifeHandbookMod;
import com.dookiemaster.wildlifehandbook.registries.HandbookAttachments;

import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record SyncUnlockedPayload(List<ResourceLocation> unlocked) implements CustomPacketPayload {

    public static final Type<SyncUnlockedPayload> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(WildlifeHandbookMod.MODID, "sync_unlocked"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncUnlockedPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.collection(ArrayList::new, ResourceLocation.STREAM_CODEC),
                    SyncUnlockedPayload::unlocked,
                    SyncUnlockedPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Runs on client thread (called from HandbookNet handler). */
    public static void applyClient(SyncUnlockedPayload msg) {
        var mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) return;

        var cap = mc.player.getData(HandbookAttachments.HANDBOOK.get());
        if (cap == null) return;

        cap.replaceUnlocked(msg.unlocked());
        if (WildlifeHandbookMod.LOGGER != null) {
            WildlifeHandbookMod.LOGGER.info("[WildlifeHandbook] Client synced {} unlocked mobs", msg.unlocked().size());
        }
    }
}
