package com.dookiemaster.wildlifehandbook.net;

import com.dookiemaster.wildlifehandbook.WildlifeHandbookMod;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.minecraft.server.level.ServerPlayer;

public final class HandbookNet {
    private HandbookNet() {}

    public static void register(IEventBus modBus) {
        modBus.addListener(HandbookNet::onRegisterPayloads);
    }

    private static void onRegisterPayloads(RegisterPayloadHandlersEvent e) {
        var registrar = e.registrar(WildlifeHandbookMod.MODID);

        // PLAY -> CLIENT: full sync of unlocked list
        registrar.playToClient(
                SyncUnlockedPayload.TYPE,
                SyncUnlockedPayload.STREAM_CODEC,
                (msg, ctx) -> ctx.enqueueWork(() -> SyncUnlockedPayload.applyClient(msg))
        );
    }

    /** Helper to send the sync to one player. */
    public static void syncTo(ServerPlayer player, SyncUnlockedPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
