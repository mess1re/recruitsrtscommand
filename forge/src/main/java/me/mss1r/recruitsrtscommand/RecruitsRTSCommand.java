package me.mss1r.recruitsrtscommand;

import dev.architectury.platform.Platform;
import dev.architectury.platform.forge.EventBuses;
import me.mss1r.recruitsrtscommand.api.RecruitsRTSCommandApi;
import me.mss1r.recruitsrtscommand.integration.AircraftOrders;
import me.mss1r.recruitsrtscommand.client.RecruitsRTSCommandClientEvents;
import me.mss1r.recruitsrtscommand.common.event.MapCommandServerEvents;
import me.mss1r.recruitsrtscommand.config.RecruitsRTSCommandServerConfig;
import me.mss1r.recruitsrtscommand.network.RecruitsRTSCommandNetwork;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(RecruitsRTSCommand.MOD_ID)
public final class RecruitsRTSCommand {
    public static final String MOD_ID = "recruitsrtscommand";

    public RecruitsRTSCommand(FMLJavaModLoadingContext context) {
        EventBuses.registerModEventBus(MOD_ID, context.getModEventBus());
        RecruitsRTSCommandNetwork.init();
        context.registerConfig(ModConfig.Type.SERVER, RecruitsRTSCommandServerConfig.SPEC);
        MinecraftForge.EVENT_BUS.register(new MapCommandServerEvents());
        if (Platform.isModLoaded("immersiveaircraftscompat") && Platform.isModLoaded("immersive_aircraft")) {
            RecruitsRTSCommandApi.registerOrderListener(new AircraftOrders());
        }
        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> RecruitsRTSCommandClientEvents::new);
    }
}
