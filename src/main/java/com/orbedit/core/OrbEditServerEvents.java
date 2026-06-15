package com.orbedit.core;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/**
 * Drains queued main-thread work each server tick (ServerThreadQueue) and clears a player's session
 * when they log out. Registered on the FML event bus in CommonProxy.init.
 */
public class OrbEditServerEvents {
    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            ServerThreadQueue.drain();
        }
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        SessionManager.INSTANCE.remove(event.player.getUniqueID());
    }
}
