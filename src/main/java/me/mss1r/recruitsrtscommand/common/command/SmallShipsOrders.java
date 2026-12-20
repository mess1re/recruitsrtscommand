package me.mss1r.recruitsrtscommand.common.command;

import com.talhanation.recruits.entities.CaptainEntity;
import com.talhanation.recruits.entities.ai.controller.SmallShipsController;
import me.mss1r.recruitsrtscommand.api.MapIcon;
import me.mss1r.recruitsrtscommand.api.MapObjectProvider;
import me.mss1r.recruitsrtscommand.api.MapObjectSnapshot;
import me.mss1r.recruitsrtscommand.api.MapOrder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public final class SmallShipsOrders implements MapObjectProvider {
    private static final String SAIL = "smallships:sail";
    private static final String APPEND = "smallships:append";
    private static final String HALT = "smallships:halt";
    private static final Map<MapOrder, String> ORDERS = Map.of(
            MapOrder.MOVE, SAIL, MapOrder.MOVE_APPEND, APPEND, MapOrder.HALT, HALT);

    // Keep only loaded captains. Scanning every boat on each map sync gets expensive.
    private final Set<CaptainEntity> captains = new HashSet<>();

    public void add(CaptainEntity captain) {
        captains.add(captain);
    }

    public void remove(CaptainEntity captain) {
        captains.remove(captain);
    }

    public void clear() {
        captains.clear();
    }

    @Nullable
    static Boat shipOf(CaptainEntity captain) {
        var ship = captain.smallShipsController.ship;
        if (ship == null || captain.getVehicle() != ship.getBoat() || !ship.isCaptainDriver()) return null;
        return ship.getBoat().isAlive() ? ship.getBoat() : null;
    }

    @Override
    public List<MapObjectSnapshot> collect(ServerPlayer player) {
        List<MapObjectSnapshot> ships = new ArrayList<>();
        var items = player.serverLevel().registryAccess().registryOrThrow(Registries.ITEM);
        for (CaptainEntity captain : captains) {
            if (captain.level() != player.serverLevel() || !captain.isEffectedByCommand(player.getUUID())) continue;
            Boat boat = shipOf(captain);
            if (boat == null) continue;
            var item = boat.getDropItem();
            // Small Ships returns air when ship drops are disabled.
            var icon = MapIcon.item(items.getKey(item == Items.AIR ? Items.OAK_BOAT : item), 1.25F);
            ships.add(new MapObjectSnapshot(boat.getUUID(), icon, player.getUUID(), boat.blockPosition(),
                    boat.level().dimension().location(), MapObjectSnapshot.CONDITION_UNKNOWN, MapObjectSnapshot.NO_PIP,
                    List.of(boat.getDisplayName(), captain.getDisplayName()), List.of(), List.of(),
                    List.of(captain.getUUID()), ORDERS));
        }
        return ships;
    }

    @Override
    public void performAt(ServerPlayer player, UUID objectId, List<UUID> members, String action, @Nullable BlockPos target) {
        if (!ORDERS.containsValue(action)) return;
        if (!(player.serverLevel().getEntity(objectId) instanceof Boat boat)
                || !(boat.getFirstPassenger() instanceof CaptainEntity captain)
                || shipOf(captain) != boat || !captain.isEffectedByCommand(player.getUUID())) return;
        if (HALT.equals(action) != (target == null)) return;
        MapCommandOrderService.INSTANCE.submitShipOrder(player, objectId, captain, target, APPEND.equals(action));
    }

    static BlockPos waypoint(ServerLevel level, CaptainEntity captain, BlockPos target) {
        // A map click can be far beyond the loaded coastline. Don't load chunks to read the water level.
        var chunk = level.getChunkSource().getChunkNow(target.getX() >> 4, target.getZ() >> 4);
        int y = chunk == null ? captain.getVehicle().getBlockY()
                : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, target.getX() & 15, target.getZ() & 15);
        return target.atY(Math.max(level.getMinBuildHeight(), y));
    }

    static boolean checkHelm(CaptainEntity captain, UUID shipId, @Nullable BlockPos issued) {
        Boat boat = shipOf(captain);
        if (boat != null && shipId.equals(boat.getUUID())) return true;
        // Recruits persists the sail target on the captain, even after dismounting.
        if (issued != null && issued.equals(captain.getSailPos())) {
            captain.setSailPos(Optional.empty());
        }
        return false;
    }

    static void sailTo(CaptainEntity captain, BlockPos target) {
        // Keep the land AI from trying to walk to a waypoint out at sea.
        captain.clearMovePos();
        captain.setFollowState(2);
        captain.setShouldHoldPos(false);
        captain.setSailPos(target);
        captain.smallShipsController.calculatePath();
    }

    static boolean reached(double x, double z, BlockPos target) {
        // SmallShipsController stops at the block corner and compares squared distances.
        double dx = x - target.getX();
        double dz = z - target.getZ();
        return dx * dx + dz * dz < SmallShipsController.REACH;
    }
}
