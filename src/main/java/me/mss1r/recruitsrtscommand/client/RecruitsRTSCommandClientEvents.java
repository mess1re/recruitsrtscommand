package me.mss1r.recruitsrtscommand.client;

import com.talhanation.recruits.client.gui.worldmap.WorldMapScreen;
import dev.architectury.event.events.client.ClientLifecycleEvent;
import dev.architectury.event.events.client.ClientPlayerEvent;
import dev.architectury.event.events.client.ClientTickEvent;
import me.mss1r.recruitsrtscommand.api.WorldMapOverlayRegistry;
import me.mss1r.recruitsrtscommand.client.command.MapCommandClientState;
import me.mss1r.recruitsrtscommand.client.command.MapCommandNetworkClient;
import me.mss1r.recruitsrtscommand.client.gui.worldmap.command.WorldMapCommandOverlay;
import net.minecraft.client.Minecraft;

public final class RecruitsRTSCommandClientEvents {
    private static final int COMMAND_SYNC_INTERVAL_TICKS = 10;
    private int commandSyncTickCounter = 0;
    private boolean mapWasOpen;

    public RecruitsRTSCommandClientEvents() {
        WorldMapOverlayRegistry.register(WorldMapCommandOverlay.INSTANCE);
        ClientTickEvent.CLIENT_POST.register(this::onClientTick);
        ClientLifecycleEvent.CLIENT_LEVEL_LOAD.register(level -> reset());
        ClientPlayerEvent.CLIENT_PLAYER_QUIT.register(player -> reset());
    }

    private void onClientTick(Minecraft minecraft) {
        boolean mapOpen = minecraft.screen instanceof WorldMapScreen;
        if (mapOpen && (commandSyncTickCounter++ % COMMAND_SYNC_INTERVAL_TICKS) == 0) {
            MapCommandNetworkClient.requestSync();
        } else if (!mapOpen) {
            commandSyncTickCounter = 0;
            if (mapWasOpen) WorldMapCommandOverlay.INSTANCE.reset();
        }
        mapWasOpen = mapOpen;
    }

    private void reset() {
        MapCommandClientState.clear();
        WorldMapCommandOverlay.INSTANCE.reset();
        commandSyncTickCounter = 0;
        mapWasOpen = false;
    }
}
