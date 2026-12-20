package me.mss1r.recruitsrtscommand.integration;

import com.knightmare.immersiveaircraftscompat.AttackMissionManager;
import com.knightmare.immersiveaircraftscompat.CompatConfig;
import com.knightmare.immersiveaircraftscompat.CompatEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import immersive_aircraft.entity.VehicleEntity;
import me.mss1r.recruitsrtscommand.api.MapOrderListener;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class AircraftOrders implements MapOrderListener {
    // Same five-minute window as the addon's own attack command.
    private static final long MISSION_TICKS = 6000L;

    @Override
    public AreaFire areaFireFor(AbstractRecruitEntity recruit) {
        return isPilot(recruit) ? AreaFire.CUSTOM : AreaFire.NONE;
    }

    private static boolean isPilot(AbstractRecruitEntity recruit) {
        if (!(recruit.getVehicle() instanceof VehicleEntity aircraft)) return false;
        var pilot = aircraft.getControllingPassenger();
        if ((pilot != null ? pilot : aircraft.getFirstPassenger()) != recruit) return false;
        return CompatConfig.AUTO_PILOT_MOUNTED_RECRUITS.get()
                || recruit.getPersistentData().getBoolean(CompatEvents.PILOT_TAG);
    }

    @Override
    public void areaFireOrdered(ServerPlayer commander, List<UUID> members, MapFireZone zone) {
        // The addon only supports circles. Keep the whole mission inside the drawn zone.
        int radius = Math.min(zone.radiusX(), zone.radiusZ());
        if (radius <= 0) return;
        var level = commander.serverLevel();
        List<AbstractRecruitEntity> pilots = new ArrayList<>();
        for (UUID id : members) {
            if (level.getEntity(id) instanceof AbstractRecruitEntity recruit && recruit.isAlive()
                    && isPilot(recruit) && recruit.isEffectedByCommand(commander.getUUID())) {
                pilots.add(recruit);
            }
        }
        if (!pilots.isEmpty()) {
            AttackMissionManager.assignMission(pilots, Vec3.atCenterOf(zone.center()), radius,
                    level.getGameTime(), MISSION_TICKS);
        }
    }

    @Override
    public void areaFireCleared(ServerPlayer commander, List<UUID> members) {
        // The pilot may already have dismounted.
        for (UUID id : members) AttackMissionManager.clearMission(id);
    }
}
