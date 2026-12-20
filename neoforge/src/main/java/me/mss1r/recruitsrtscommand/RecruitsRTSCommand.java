package me.mss1r.recruitsrtscommand;

import me.mss1r.recruitsrtscommand.client.RecruitsRTSCommandClientEvents;
import me.mss1r.recruitsrtscommand.common.event.MapCommandServerEvents;
import me.mss1r.recruitsrtscommand.config.RecruitsRTSCommandServerConfig;
import me.mss1r.recruitsrtscommand.network.RecruitsRTSCommandNetwork;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(RecruitsRTSCommand.MOD_ID)
public final class RecruitsRTSCommand {
    public static final String MOD_ID = "recruitsrtscommand";

    public RecruitsRTSCommand(IEventBus modBus, ModContainer container) {
        modBus.addListener(RecruitsRTSCommandNetwork::register);
        container.registerConfig(ModConfig.Type.SERVER, RecruitsRTSCommandServerConfig.SPEC);
        NeoForge.EVENT_BUS.register(new MapCommandServerEvents());
        if (FMLEnvironment.dist == Dist.CLIENT) new RecruitsRTSCommandClientEvents();
    }
}
