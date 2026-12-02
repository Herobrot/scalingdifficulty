package com.herobrot.scalingdifficulty.events;

import com.herobrot.scalingdifficulty.ScalingDifficulty;
import com.herobrot.scalingdifficulty.network.ZoneSyncManager;
import com.herobrot.scalingdifficulty.network.payload.ZoneRequestPayload;
import com.herobrot.scalingdifficulty.network.payload.ZoneSyncPayload;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public class NetworkEvents {

    @SubscribeEvent
    public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(ZoneSyncPayload.TYPE, ZoneSyncPayload.STREAM_CODEC, ZoneSyncManager::handleSync);
        registrar.playToServer(ZoneRequestPayload.TYPE, ZoneRequestPayload.STREAM_CODEC, ZoneSyncManager::handleRequest);
    }
}