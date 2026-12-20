package me.mss1r.recruitsrtscommand.client.gui.worldmap.command;

import me.mss1r.recruitsrtscommand.api.FireZoneShape;
import me.mss1r.recruitsrtscommand.client.command.MapCommandClientState;
import me.mss1r.recruitsrtscommand.client.command.MapCommandTool;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;


import static org.junit.jupiter.api.Assertions.*;

class MapCommandLifecycleTest {
    @AfterEach
    void clearState() {
        MapCommandClientState.clear();
    }

    @Test
    void cancelledFireGestureCannotSubmitOnMouseRelease() {
        MapCommandClientState.clear();
        MapCommandClientState.setActiveTool(MapCommandTool.FIRE);
        var zones = new MapCommandFireZones(new MapCommandGeometry());
        assertFalse(zones.begin(10, 20, false));
        assertTrue(zones.begin(10, 20, true));
        assertTrue(zones.drag(30, 40, 1));
        assertTrue(zones.cancelGesture());
        assertFalse(zones.release(30, 40, 1));
        assertFalse(zones.cancelGesture());
        assertTrue(zones.begin(10, 20, true));
        zones.reset();
        assertFalse(zones.release(30, 40, 1));
    }

    @Test
    void resettingBarClosesPickersAndHelp() {
        MapCommandBar bar = new MapCommandBar();
        bar.togglePicker(MapCommandBar.Picker.FORMATION);
        bar.togglePicker(MapCommandBar.Picker.AGGRO);
        assertTrue(bar.closePicker());
        assertFalse(bar.closePicker());
        bar.togglePicker(MapCommandBar.Picker.FORMATION);
        bar.showControls = true;
        bar.reset();
        assertFalse(bar.closePicker());
        assertFalse(bar.showControls);
    }

    @Test
    void fireZoneDimensionsUseShapeAndServerCompatibleLimits() {
        assertArrayEquals(new int[]{5, 5}, MapCommandFireZones.radii(
                BlockPos.ZERO, new BlockPos(3, 200, 4), FireZoneShape.CIRCLE));
        assertArrayEquals(new int[]{3, 4}, MapCommandFireZones.radii(
                BlockPos.ZERO, new BlockPos(-3, 200, -4), FireZoneShape.RECTANGLE));
        assertArrayEquals(new int[]{48, 48}, MapCommandFireZones.radii(
                BlockPos.ZERO, new BlockPos(1000, 0, -1000), FireZoneShape.OVAL));
    }
}
