package me.mss1r.recruitsrtscommand.client.command;

import me.mss1r.recruitsrtscommand.api.FireZoneShape;
import me.mss1r.recruitsrtscommand.common.command.CommandOrderRoute;
import me.mss1r.recruitsrtscommand.api.MapIcon;
import me.mss1r.recruitsrtscommand.api.MapObjectAction;
import me.mss1r.recruitsrtscommand.api.MapObjectSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandGroupSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandUnitSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandUnitType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MapCommandClientStateTest {
    private final UUID owner = UUID.randomUUID();
    private final UUID objectId = UUID.randomUUID();
    private final UUID crewId = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        MapCommandClientState.clear();
    }

    @AfterEach
    void tearDown() {
        MapCommandClientState.clear();
    }

    @Test
    void partialSquad() {
        var world = ResourceLocation.withDefaultNamespace("overworld");
        var other = ResourceLocation.withDefaultNamespace("the_nether");
        var first = new CommandUnitSnapshot(crewId, new BlockPos(-1, 0, 0), CommandUnitType.RANGED,
                100, 1, true, true, true);
        var second = new CommandUnitSnapshot(objectId, BlockPos.ZERO, CommandUnitType.RANGED,
                100, 2, false, true, false);
        var squad = new CommandGroupSnapshot(owner, owner, BlockPos.ZERO, world, List.of(first, second));
        MapCommandClientState.updateSnapshots(List.of(squad), owner);
        MapCommandClientState.selectUnits(List.of(crewId), false);
        var selected = MapCommandClientState.troopsIn(world);
        assertEquals(1, selected.shooters());
        assertTrue(selected.shields());
        assertTrue(selected.firing());
        assertEquals(1, selected.aggro());
        assertEquals(0, MapCommandClientState.troopsIn(other).size());

        MapCommandClientState.selectUnits(List.of(objectId), true);
        var both = MapCommandClientState.troopsIn(world);
        assertEquals(2, both.shooters());
        assertEquals(SquadClusters.MIXED, both.aggro());
        assertFalse(both.shields());
        assertFalse(both.firing());
        assertEquals(-1, both.center().getX());

        MapCommandClientState.updateSnapshots(List.of(), owner);
        assertEquals(0, MapCommandClientState.troopsIn(world).size());
        MapCommandClientState.updateSnapshots(List.of(squad), owner);
        assertEquals(2, MapCommandClientState.troopsIn(world).size());
        MapCommandClientState.clearSelection();
        assertEquals(0, MapCommandClientState.troopsIn(world).size());
    }

    @Test
    void delayedRouteSnapshot() {
        var world = ResourceLocation.withDefaultNamespace("overworld");
        var squad = List.of(crewId, owner);
        var a = new BlockPos(10, 0, 20);
        var b = new BlockPos(20, 0, 10);
        MapCommandClientState.selectUnits(squad, false);
        MapCommandClientState.previewMove(world, a, false, 0);
        MapCommandClientState.previewMove(world, b, true, 10);
        var first = new CommandOrderRoute(squad, world, BlockPos.ZERO, List.of(a.above(64)));
        MapCommandClientState.updateRoutes(List.of(first), 100);
        assertEquals(List.of(a, b), MapCommandClientState.routesIn(world).get(0).waypoints());

        var full = new CommandOrderRoute(squad, world, BlockPos.ZERO, List.of(a.above(64), b.above(65)));
        MapCommandClientState.updateRoutes(List.of(full), 200);
        assertEquals(List.of(full), MapCommandClientState.routesIn(world));
        MapCommandClientState.updateRoutes(List.of(), 300);
        assertTrue(MapCommandClientState.routesIn(world).isEmpty());
    }

    @Test
    void returnTrip() {
        var world = ResourceLocation.withDefaultNamespace("overworld");
        var squad = List.of(crewId);
        var a = new BlockPos(-25, 0, 10);
        var b = new BlockPos(25, 0, 10);
        MapCommandClientState.selectUnits(squad, false);
        var first = new CommandOrderRoute(squad, world, BlockPos.ZERO, List.of(a.above(64)));
        MapCommandClientState.updateRoutes(List.of(first), 0);
        MapCommandClientState.previewMove(world, a, true, 10);
        assertEquals(List.of(first), MapCommandClientState.routesIn(world));
        MapCommandClientState.previewMove(world, b, true, 20);
        MapCommandClientState.previewMove(world, a, true, 30);
        MapCommandClientState.updateRoutes(List.of(first), 40);
        assertEquals(List.of(a.above(64), b, a), MapCommandClientState.routesIn(world).get(0).waypoints());
        var home = new CommandOrderRoute(squad, world, a, List.of(b, a));
        MapCommandClientState.updateRoutes(List.of(home), 50);
        assertEquals(List.of(home), MapCommandClientState.routesIn(world));
        MapCommandClientState.previewMove(world, BlockPos.ZERO, false, 60);
        assertEquals(List.of(BlockPos.ZERO), MapCommandClientState.routesIn(world).get(0).waypoints());
    }

    @Test
    void splitMarch() {
        var world = ResourceLocation.withDefaultNamespace("overworld");
        var a = new BlockPos(10, 64, 20);
        var b = new BlockPos(20, 64, 10);
        var route = new CommandOrderRoute(List.of(crewId, owner), world, BlockPos.ZERO, List.of(a));
        MapCommandClientState.updateRoutes(List.of(route), 0);
        MapCommandClientState.selectUnits(List.of(crewId), false);
        MapCommandClientState.previewMove(world, b, true, 50);
        var routes = MapCommandClientState.routesIn(world);
        assertEquals(2, routes.size());
        assertTrue(routes.contains(new CommandOrderRoute(List.of(crewId), world, BlockPos.ZERO, List.of(a, b))));
        assertTrue(routes.contains(new CommandOrderRoute(List.of(owner), world, BlockPos.ZERO, List.of(a))));
        MapCommandClientState.updateRoutes(List.of(route), 2100);
        assertEquals(List.of(route), MapCommandClientState.routesIn(world));
    }

    @Test
    void routePreviewMatchesServerQueueLimitAndDuplicateRules() {
        List<BlockPos> points = List.of();
        for (int index = 0; index < 128; index++) {
            points = MapCommandClientState.previewWaypoints(points, new BlockPos(index, 64, 0), true);
        }
        assertEquals(128, points.size());
        assertTrue(points == MapCommandClientState.previewWaypoints(points, new BlockPos(999, 64, 0), true));
        assertEquals(List.of(BlockPos.ZERO), MapCommandClientState.previewWaypoints(points, BlockPos.ZERO, false));
        List<BlockPos> single = List.of(BlockPos.ZERO);
        assertTrue(single == MapCommandClientState.previewWaypoints(single, BlockPos.ZERO, true));
    }

    @Test
    void worldResetDiscardsControlGroupsAndCommandMode() {
        MapCommandClientState.select(List.of(crewId), List.of(objectId), false);
        MapCommandClientState.storeControlGroup(0);
        MapCommandClientState.setCommandModeEnabled(true);
        MapCommandClientState.setActiveTool(MapCommandTool.FIRE);
        MapCommandClientState.cycleFireZoneShape();
        UUID oldSelection = MapCommandClientState.selectionId();

        MapCommandClientState.clear();
        MapCommandClientState.recallControlGroup(0, false);

        assertFalse(MapCommandClientState.hasAnything());
        assertFalse(MapCommandClientState.isCommandModeEnabled());
        assertEquals(MapCommandTool.MOVE, MapCommandClientState.activeTool());
        assertEquals(FireZoneShape.CIRCLE, MapCommandClientState.fireZoneShape());
        assertFalse(oldSelection.equals(MapCommandClientState.selectionId()));
    }

    @Test
    void crewChange() {
        MapCommandClientState.updateObjects(List.of(object(List.of(crewId), List.of())), owner);
        MapCommandClientState.selectObjects(List.of(objectId), false);
        assertEquals(List.of(crewId), List.copyOf(MapCommandClientState.selectedGunners()));

        var replacement = UUID.randomUUID();
        MapCommandClientState.updateObjects(List.of(object(List.of(replacement), List.of())), owner);
        assertEquals(List.of(replacement), List.copyOf(MapCommandClientState.selectedGunners()));
        MapCommandClientState.deselectObjects(List.of(objectId));
        assertTrue(MapCommandClientState.selectedGunners().isEmpty());
    }

    @Test
    void crewOnlyFireZoneSurvivesSnapshotCleanup() {
        MapCommandClientState.updateObjects(List.of(object(List.of(crewId), List.of())), owner);
        MapCommandClientState.rememberStrategicFireOrder(
                List.of(crewId), BlockPos.ZERO, 8, 4, FireZoneShape.OVAL);

        MapCommandClientState.updateSnapshots(List.of(), owner);

        assertEquals(1, MapCommandClientState.fireZones().size());
        assertTrue(MapCommandClientState.fireZones().get(0).siege());
    }

    @Test
    void vanishedObjectIsRemovedFromSelection() {
        MapCommandClientState.updateObjects(List.of(object(List.of(), List.of())), owner);
        MapCommandClientState.selectObjects(List.of(objectId), false);
        assertTrue(MapCommandClientState.selectedObjects().contains(objectId));

        MapCommandClientState.updateObjects(List.of(), owner);

        assertFalse(MapCommandClientState.selectedObjects().contains(objectId));
        assertFalse(MapCommandClientState.hasAnything());
    }

    @Test
    void optionSelectionAdvancesOptimistically() {
        MapObjectAction first = MapObjectAction.option("ammo", "standard",
                Component.literal("Standard"), null, true);
        MapObjectAction second = MapObjectAction.option("ammo", "explosive",
                Component.literal("Explosive"), null, false);
        MapCommandClientState.updateObjects(List.of(object(List.of(), List.of(first, second))), owner);

        MapCommandClientState.selectObjectOption(objectId, "ammo", "explosive");

        List<MapObjectAction> actions = MapCommandClientState.objectSnapshot(objectId).actions();
        assertFalse(actions.get(0).selected());
        assertTrue(actions.get(1).selected());
    }

    private MapObjectSnapshot object(List<UUID> crew, List<MapObjectAction> actions) {
        return new MapObjectSnapshot(
                objectId,
                MapIcon.item(ResourceLocation.fromNamespaceAndPath("minecraft", "stick"), 1.0F),
                owner,
                BlockPos.ZERO,
                ResourceLocation.fromNamespaceAndPath("minecraft", "overworld"),
                100,
                MapObjectSnapshot.NO_PIP,
                List.of(Component.literal("Test")),
                actions,
                List.of(),
                crew,
                Map.of());
    }
}
