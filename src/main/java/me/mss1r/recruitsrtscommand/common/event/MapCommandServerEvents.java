package me.mss1r.recruitsrtscommand.common.event;

import com.talhanation.recruits.entities.CaptainEntity;
import dev.architectury.event.events.common.LifecycleEvent;
import dev.architectury.event.events.common.PlayerEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.platform.Platform;
import me.mss1r.recruitsrtscommand.api.RecruitsRTSCommandApi;
import me.mss1r.recruitsrtscommand.common.command.MapCommandOrderService;
import me.mss1r.recruitsrtscommand.common.command.SmallShipsOrders;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.EntityLeaveLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class MapCommandServerEvents {
    private final SmallShipsOrders ships = Platform.isModLoaded("smallships") ? new SmallShipsOrders() : null;

    public MapCommandServerEvents() {
        TickEvent.SERVER_POST.register(MapCommandOrderService.INSTANCE::tick);
        PlayerEvent.PLAYER_QUIT.register(player -> MapCommandOrderService.INSTANCE.clearPlayerOrders(player.getUUID()));
        LifecycleEvent.SERVER_STOPPED.register(server -> {
            if (ships != null) ships.clear();
            MapCommandOrderService.INSTANCE.clearAll();
        });
        if (ships != null) RecruitsRTSCommandApi.registerObjectProvider(ships);
    }

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent event) {
        if (ships != null && event.getEntity() instanceof CaptainEntity captain && !event.getLevel().isClientSide()) {
            ships.add(captain);
        }
    }

    @SubscribeEvent
    public void onLeave(EntityLeaveLevelEvent event) {
        if (ships != null && event.getEntity() instanceof CaptainEntity captain && !event.getLevel().isClientSide()) {
            ships.remove(captain);
        }
    }
}
