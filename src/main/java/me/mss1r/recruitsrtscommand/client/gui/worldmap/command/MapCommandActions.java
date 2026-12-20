package me.mss1r.recruitsrtscommand.client.gui.worldmap.command;

import com.talhanation.recruits.client.ClientManager;
import me.mss1r.recruitsrtscommand.client.command.MapCommandClientState;
import me.mss1r.recruitsrtscommand.client.command.MapCommandNetworkClient;
import me.mss1r.recruitsrtscommand.client.command.MapCommandTool;
import me.mss1r.recruitsrtscommand.api.MapObjectSnapshot;
import me.mss1r.recruitsrtscommand.api.MapOrder;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

import java.util.List;

import static me.mss1r.recruitsrtscommand.client.gui.worldmap.command.MapCommandStyle.*;

final class MapCommandActions {
    private MapCommandActions() {
    }

    static void toggleTool(MapCommandTool tool) {
        MapCommandClientState.setActiveTool(
                MapCommandClientState.activeTool() == tool ? MapCommandTool.MOVE : tool);
    }

    static void haltSelection() {
        if (MapCommandClientState.hasSelection()) {
            MapCommandClientState.cancelMovePreview();
            MapCommandNetworkClient.behavior(MapCommandClientState.selectionId(),
                    MapCommandClientState.selectedUnitList(), null, null, 2);
        }
        orderSelectedObjects(MapOrder.HALT);
    }

    static void orderSelectedObjects(MapOrder order) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !MapCommandClientState.hasObjectSelection()) return;

        for (MapObjectSnapshot object : MapCommandClientState.objects(minecraft.level)) {
            if (!MapCommandClientState.isObjectSelected(object.id())) continue;
            String actionId = object.orderAction(order);
            if (actionId != null) MapCommandNetworkClient.objectAction(object.id(), actionId);
        }
    }

    static void ceaseFire() {
        var gunners = MapCommandClientState.selectedGunners();
        if (!gunners.isEmpty()) {
            MapCommandNetworkClient.holdStrategicFire(MapCommandClientState.selectionId(), List.copyOf(gunners));
        }
    }

    static void cycleFormation(int direction) {
        int current = Mth.clamp(ClientManager.formationSelection, 0, 8);
        int currentIndex = 0;
        for (int i = 0; i < FORMATION_CYCLE.length; i++) {
            if (FORMATION_CYCLE[i] == current) {
                currentIndex = i;
                break;
            }
        }
        int next = Math.floorMod(currentIndex + (direction < 0 ? -1 : 1), FORMATION_CYCLE.length);
        ClientManager.formationSelection = FORMATION_CYCLE[next];
    }

    static boolean anyCrewInHand() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !MapCommandClientState.hasObjectSelection()) return false;

        for (MapObjectSnapshot object : MapCommandClientState.objects(minecraft.level)) {
            if (MapCommandClientState.isObjectSelected(object.id()) && !object.crew().isEmpty()) {
                return true;
            }
        }
        return false;
    }
}
