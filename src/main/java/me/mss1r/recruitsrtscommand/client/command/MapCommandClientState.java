package me.mss1r.recruitsrtscommand.client.command;

import com.talhanation.recruits.client.gui.CommandScreen;
import me.mss1r.recruitsrtscommand.common.command.CommandGroupSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandUnitSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandUnitType;
import me.mss1r.recruitsrtscommand.common.command.CommandLimits;
import me.mss1r.recruitsrtscommand.api.FireZoneShape;
import me.mss1r.recruitsrtscommand.api.MapObjectAction;
import me.mss1r.recruitsrtscommand.api.MapObjectSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

import me.mss1r.recruitsrtscommand.common.command.CommandOrderRoute;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class MapCommandClientState {
    private static List<CommandGroupSnapshot> snapshots = List.of();
    private static Map<ResourceLocation, List<CommandGroupSnapshot>> groupsByWorld = Map.of();
    private static Map<ResourceLocation, List<MapObjectSnapshot>> objectsByWorld = Map.of();
    private static Map<ResourceLocation, List<CommandOrderRoute>> routesByWorld = Map.of();
    private static final Map<ResourceLocation, SelectedTroops> troopsByWorld = new HashMap<>();
    private static final List<CommandOrderRoute> ROUTES = new ArrayList<>();
    private static final List<CommandOrderRoute> VISIBLE_ROUTES = new ArrayList<>();
    private static final List<MapObjectSnapshot> OBJECTS = new ArrayList<>();
    private static final List<PendingRoute> PENDING = new ArrayList<>();
    private static final List<FireZone> FIRE_ZONES = new ArrayList<>();
    private static final List<FireZone> VISIBLE_ZONES = Collections.unmodifiableList(FIRE_ZONES);
    private static Set<UUID> selectedGunners;
    private static final long ORDER_ECHO_GRACE_MILLIS = 2_000L;

    private static boolean commandModeEnabled = false;
    private static long snapshotRevision;
    private static final Set<UUID> SELECTED_UNITS = new LinkedHashSet<>();
    private static final Set<UUID> SELECTED_OBJECTS = new LinkedHashSet<>();
    private static final int MISSING_SYNCS_BEFORE_DROPPED = 4;
    private static final Map<UUID, Integer> MISSING_SYNCS = new HashMap<>();
    private static UUID selectionId = UUID.randomUUID();
    private static boolean manualDeselect = false;
    private static MapCommandTool activeTool = MapCommandTool.MOVE;
    private static FireZoneShape fireZoneShape = FireZoneShape.CIRCLE;

    private MapCommandClientState() {
    }

    public static void updateSnapshots(List<CommandGroupSnapshot> snapshots, UUID localPlayerId) {
        snapshotRevision++;
        MapCommandClientState.snapshots = List.copyOf(snapshots);
        groupsByWorld = byWorld(snapshots, CommandGroupSnapshot::dimension);
        troopsByWorld.clear();
        long now = System.currentTimeMillis();
        Set<UUID> seen = new LinkedHashSet<>();
        for (CommandGroupSnapshot snapshot : snapshots) {
            seen.add(snapshot.selectionId());
            MapPositionSmoothing.observe(snapshot.selectionId(),
                    snapshot.anchor().getX(), snapshot.anchor().getZ(), now);
            for (CommandUnitSnapshot unit : snapshot.units()) {
                seen.add(unit.unitId());
                MapPositionSmoothing.observe(unit.unitId(),
                        unit.position().getX(), unit.position().getZ(), now);
            }
        }
        MapPositionSmoothing.retain(seen);

        Set<UUID> living = new LinkedHashSet<>();
        if (localPlayerId != null) {
            for (CommandGroupSnapshot snapshot : snapshots) {
                if (!localPlayerId.equals(snapshot.ownerId())) continue;
                for (CommandUnitSnapshot unit : snapshot.units()) living.add(unit.unitId());
            }
            for (MapObjectSnapshot object : OBJECTS) {
                if (localPlayerId.equals(object.ownerId())) living.addAll(object.crew());
            }
        }
        MISSING_SYNCS.keySet().retainAll(SELECTED_UNITS);
        boolean anyGone = false;
        for (UUID selected : new ArrayList<>(SELECTED_UNITS)) {
            if (living.contains(selected)) {
                MISSING_SYNCS.remove(selected);
                continue;
            }
            int misses = MISSING_SYNCS.merge(selected, 1, Integer::sum);
            if (misses >= MISSING_SYNCS_BEFORE_DROPPED) {
                SELECTED_UNITS.remove(selected);
                MISSING_SYNCS.remove(selected);
                anyGone = true;
            }
        }
        if (anyGone) selectionChanged();

        FIRE_ZONES.removeIf(zone -> Collections.disjoint(zone.members(), living));

        if (hasAnything()) return;

        if (manualDeselect || localPlayerId == null) return;
        for (CommandGroupSnapshot snapshot : snapshots) {
            if (localPlayerId.equals(snapshot.ownerId())) {
                selectUnits(unitIds(snapshot), false);
                break;
            }
        }
    }

    private static List<UUID> unitIds(CommandGroupSnapshot snapshot) {
        List<UUID> ids = new ArrayList<>(snapshot.units().size());
        for (CommandUnitSnapshot unit : snapshot.units()) ids.add(unit.unitId());
        return ids;
    }

    public static List<CommandGroupSnapshot> snapshotsForDimension(Level level) {
        if (level == null) return List.of();
        return snapshotsForDimension(level.dimension().location());
    }

    public static List<CommandGroupSnapshot> snapshotsForDimension(ResourceLocation dimension) {
        return groupsByWorld.getOrDefault(dimension, List.of());
    }

    private static <T> Map<ResourceLocation, List<T>> byWorld(List<T> entries, Function<T, ResourceLocation> dimension) {
        if (entries.isEmpty()) return Map.of();
        return entries.stream().collect(Collectors.groupingBy(dimension, Collectors.toUnmodifiableList()));
    }

    public static SelectedTroops troops(Level level) {
        return level == null ? SelectedTroops.EMPTY : troopsIn(level.dimension().location());
    }

    static SelectedTroops troopsIn(ResourceLocation dimension) {
        return troopsByWorld.computeIfAbsent(dimension, key ->
                SelectedTroops.from(snapshotsForDimension(key), SELECTED_UNITS));
    }

    private static void selectionChanged() {
        selectedGunners = null;
        troopsByWorld.clear();
        selectionId = UUID.randomUUID();
    }

    private static final List<Set<UUID>> CONTROL_GROUPS = new ArrayList<>(
            Collections.nCopies(9, Set.<UUID>of()));
    private static final List<Set<UUID>> CONTROL_GROUP_OBJECTS = new ArrayList<>(
            Collections.nCopies(9, Set.<UUID>of()));

    public static void storeControlGroup(int slot) {
        if (slot < 0 || slot >= CONTROL_GROUPS.size()) return;
        CONTROL_GROUPS.set(slot, Set.copyOf(SELECTED_UNITS));
        CONTROL_GROUP_OBJECTS.set(slot, Set.copyOf(SELECTED_OBJECTS));
    }

    public static void recallControlGroup(int slot, boolean append) {
        if (slot < 0 || slot >= CONTROL_GROUPS.size()) return;
        select(CONTROL_GROUPS.get(slot), CONTROL_GROUP_OBJECTS.get(slot), append);
    }

    public static Set<UUID> selectedUnits() {
        return Set.copyOf(SELECTED_UNITS);
    }

    public static List<UUID> selectedUnitList() {
        return List.copyOf(SELECTED_UNITS);
    }

    public static boolean isUnitSelected(UUID unitId) {
        return SELECTED_UNITS.contains(unitId);
    }

    public static boolean hasSelection() {
        return !SELECTED_UNITS.isEmpty();
    }

    public static boolean hasAnything() {
        return !SELECTED_UNITS.isEmpty() || !SELECTED_OBJECTS.isEmpty();
    }

    public static Set<UUID> selectedObjects() {
        return Set.copyOf(SELECTED_OBJECTS);
    }

    public static boolean isObjectSelected(UUID objectId) {
        return SELECTED_OBJECTS.contains(objectId);
    }

    public static boolean hasObjectSelection() {
        return !SELECTED_OBJECTS.isEmpty();
    }

    public static void selectObjects(Collection<UUID> objectIds, boolean append) {
        select(null, objectIds, append);
    }

    public static void select(Collection<UUID> unitIds, Collection<UUID> objectIds, boolean append) {
        if (!append) {
            SELECTED_UNITS.clear();
            SELECTED_OBJECTS.clear();
        }
        if (unitIds != null) SELECTED_UNITS.addAll(unitIds);
        if (objectIds != null) SELECTED_OBJECTS.addAll(objectIds);
        selectionChanged();
        manualDeselect = SELECTED_UNITS.isEmpty() && SELECTED_OBJECTS.isEmpty();
    }

    public static void deselectObjects(Collection<UUID> objectIds) {
        SELECTED_OBJECTS.removeAll(objectIds);
        selectionChanged();
        manualDeselect = SELECTED_UNITS.isEmpty() && SELECTED_OBJECTS.isEmpty();
    }

    public static Set<UUID> selectedGunners() {
        if (selectedGunners == null) {
            Set<UUID> members = new LinkedHashSet<>(SELECTED_UNITS);
            if (!SELECTED_OBJECTS.isEmpty()) {
                for (MapObjectSnapshot object : OBJECTS) {
                    if (SELECTED_OBJECTS.contains(object.id())) members.addAll(object.crew());
                }
            }
            selectedGunners = Collections.unmodifiableSet(members);
        }
        return selectedGunners;
    }

    public static UUID selectionId() {
        return selectionId;
    }

    public static void selectUnits(Collection<UUID> unitIds, boolean append) {
        select(unitIds, null, append);
    }

    public static void retainType(CommandUnitType type) {
        if (type == null || type == CommandUnitType.ALL) return;

        Set<UUID> kept = new LinkedHashSet<>();
        for (CommandGroupSnapshot snapshot : snapshots) {
            for (CommandUnitSnapshot unit : snapshot.units()) {
                if (unit.type() == type && SELECTED_UNITS.contains(unit.unitId())) {
                    kept.add(unit.unitId());
                }
            }
        }
        if (kept.isEmpty() || (kept.size() == SELECTED_UNITS.size() && SELECTED_OBJECTS.isEmpty())) {
            return;
        }

        SELECTED_OBJECTS.clear();
        SELECTED_UNITS.clear();
        SELECTED_UNITS.addAll(kept);
        selectionChanged();
        manualDeselect = false;
    }

    public static void deselectUnits(Collection<UUID> unitIds) {
        SELECTED_UNITS.removeAll(unitIds);
        selectionChanged();
        manualDeselect = SELECTED_UNITS.isEmpty() && SELECTED_OBJECTS.isEmpty();
    }

    public static void clearSelection() {
        SELECTED_OBJECTS.clear();
        SELECTED_UNITS.clear();
        selectionChanged();
        manualDeselect = true;
    }

    public static void cycleSelection(Level level, int direction, UUID localPlayerId) {
        if (localPlayerId == null) {
            clearSelection();
            return;
        }

        List<CommandGroupSnapshot> own = snapshotsForDimension(level).stream()
                .filter(snapshot -> localPlayerId.equals(snapshot.ownerId()))
                .toList();
        if (own.isEmpty()) {
            clearSelection();
            return;
        }

        Set<UUID> held = troops(level).squads();
        int current = -1;
        for (int i = 0; i < own.size(); i++) {
            if (held.contains(own.get(i).selectionId())) {
                current = i;
                break;
            }
        }

        int step = direction < 0 ? -1 : 1;
        int next = current < 0 ? 0 : Math.floorMod(current + step, own.size());
        selectUnits(unitIds(own.get(next)), false);
    }

    public static boolean isCommandModeEnabled() {
        return commandModeEnabled;
    }

    public static void setCommandModeEnabled(boolean value) {
        commandModeEnabled = value;
    }

    public static void toggleCommandMode() {
        commandModeEnabled = !commandModeEnabled;
    }

    public static boolean tightFormation() {
        return CommandScreen.tightFormation;
    }

    public static void toggleTightFormation() {
        CommandScreen.tightFormation = !CommandScreen.tightFormation;
    }

    public static boolean holdFormation() {
        return CommandScreen.holdFormation;
    }

    public static void toggleHoldFormation() {
        CommandScreen.holdFormation = !CommandScreen.holdFormation;
    }

    public static MapCommandTool activeTool() {
        return activeTool;
    }

    public static void setActiveTool(MapCommandTool tool) {
        activeTool = tool == null ? MapCommandTool.MOVE : tool;
    }

    public static void clear() {
        snapshotRevision++;
        snapshots = List.of();
        groupsByWorld = Map.of();
        objectsByWorld = Map.of();
        routesByWorld = Map.of();
        MapPositionSmoothing.clear();
        SELECTED_UNITS.clear();
        SELECTED_OBJECTS.clear();
        ROUTES.clear();
        VISIBLE_ROUTES.clear();
        OBJECTS.clear();
        PENDING.clear();
        FIRE_ZONES.clear();
        MISSING_SYNCS.clear();
        Collections.fill(CONTROL_GROUPS, Set.of());
        Collections.fill(CONTROL_GROUP_OBJECTS, Set.of());
        selectionChanged();
        commandModeEnabled = false;
        activeTool = MapCommandTool.MOVE;
        fireZoneShape = FireZoneShape.CIRCLE;
        manualDeselect = false;
    }

    public static void rememberMoveOrder(BlockPos target, boolean append) {
        if (target == null || SELECTED_UNITS.isEmpty()) return;

        Level level = Minecraft.getInstance().level;
        if (level != null) previewMove(level.dimension().location(), target, append, System.currentTimeMillis());
    }

    static void previewMove(ResourceLocation dimension, BlockPos target, boolean append, long now) {
        Set<UUID> remaining = new LinkedHashSet<>(SELECTED_UNITS);
        BlockPos origin = troopsIn(dimension).center();
        List<PendingRoute> next = new ArrayList<>();
        if (append) {
            // Different squads can share the next stop without sharing the road to it.
            for (CommandOrderRoute route : VISIBLE_ROUTES) {
                if (!dimension.equals(route.dimension()) || route.status().terminal() || route.waypoints().isEmpty()) continue;
                List<UUID> members = route.members().stream().filter(remaining::contains).toList();
                if (members.isEmpty()) continue;
                var points = previewWaypoints(route.waypoints(), target, true);
                if (points != route.waypoints()) {
                    next.add(new PendingRoute(new CommandOrderRoute(members, dimension, route.origin(), points), now));
                }
                remaining.removeAll(members);
            }
        }
        if (!remaining.isEmpty()) {
            next.add(new PendingRoute(new CommandOrderRoute(List.copyOf(remaining), dimension, origin,
                    List.of(target.immutable())), now));
        }
        if (next.isEmpty()) return;
        Set<UUID> changed = new LinkedHashSet<>();
        for (PendingRoute pending : next) changed.addAll(pending.route.members());
        replacePending(dimension, changed, next);
    }

    public static void cancelMovePreview() {
        Level level = Minecraft.getInstance().level;
        if (level != null && !PENDING.isEmpty()) {
            replacePending(level.dimension().location(), SELECTED_UNITS, new ArrayList<>());
        }
    }

    private static void replacePending(ResourceLocation dimension, Set<UUID> changed, List<PendingRoute> next) {
        for (PendingRoute pending : PENDING) {
            var rest = withoutMembers(pending.route, dimension, changed);
            if (rest != null) next.add(new PendingRoute(rest, pending.createdAtMillis));
        }
        PENDING.clear();
        PENDING.addAll(next);
        rebuildRoutes();
    }

    private static CommandOrderRoute withoutMembers(CommandOrderRoute route, ResourceLocation dimension, Set<UUID> members) {
        if (!route.dimension().equals(dimension) || Collections.disjoint(route.members(), members)) return route;
        List<UUID> rest = route.members().stream().filter(id -> !members.contains(id)).toList();
        return rest.isEmpty() ? null : new CommandOrderRoute(rest, dimension, route.origin(), route.waypoints(), route.status());
    }

    private static boolean sameColumn(BlockPos a, BlockPos b) {
        return a.getX() == b.getX() && a.getZ() == b.getZ();
    }

    static List<BlockPos> previewWaypoints(List<BlockPos> previous, BlockPos target, boolean append) {
        if (!append) return List.of(target.immutable());
        if (previous.size() >= CommandLimits.MAX_WAYPOINTS
                || !previous.isEmpty() && sameColumn(previous.get(previous.size() - 1), target)) {
            return previous;
        }
        List<BlockPos> next = new ArrayList<>(previous);
        next.add(target.immutable());
        return List.copyOf(next);
    }

    public static void updateRoutes(List<CommandOrderRoute> routes) {
        updateRoutes(routes, System.currentTimeMillis());
    }

    static void updateRoutes(List<CommandOrderRoute> routes, long now) {
        ROUTES.clear();
        if (routes != null) ROUTES.addAll(routes);
        PENDING.removeIf(pending -> now - pending.createdAtMillis >= ORDER_ECHO_GRACE_MILLIS
                || ROUTES.stream().anyMatch(pending::confirmedBy));
        rebuildRoutes();
    }

    private static void rebuildRoutes() {
        VISIBLE_ROUTES.clear();
        Map<ResourceLocation, Set<UUID>> waiting = new HashMap<>();
        for (PendingRoute pending : PENDING) {
            var route = pending.route;
            waiting.computeIfAbsent(route.dimension(), ignored -> new LinkedHashSet<>()).addAll(route.members());
            VISIBLE_ROUTES.add(route);
        }
        for (CommandOrderRoute route : ROUTES) {
            var members = waiting.get(route.dimension());
            var visible = members == null ? route : withoutMembers(route, route.dimension(), members);
            if (visible != null) VISIBLE_ROUTES.add(visible);
        }
        routesByWorld = byWorld(VISIBLE_ROUTES, CommandOrderRoute::dimension);
    }

    public static void updateObjects(List<MapObjectSnapshot> objects, UUID localPlayerId) {
        selectedGunners = null;
        OBJECTS.clear();
        if (objects != null) OBJECTS.addAll(objects);
        objectsByWorld = byWorld(OBJECTS, MapObjectSnapshot::dimension);

        Set<UUID> selectable = new LinkedHashSet<>();
        for (MapObjectSnapshot object : OBJECTS) {
            if (localPlayerId != null && localPlayerId.equals(object.ownerId())) {
                selectable.add(object.id());
            }
        }
        if (SELECTED_OBJECTS.retainAll(selectable)) {
            selectionChanged();
        }
    }

    public static void selectObjectOption(UUID objectId, String group, String actionId) {
        if (objectId == null || group == null || actionId == null) return;
        for (int objectIndex = 0; objectIndex < OBJECTS.size(); objectIndex++) {
            MapObjectSnapshot object = OBJECTS.get(objectIndex);
            if (!objectId.equals(object.id())) continue;

            List<MapObjectAction> actions = new ArrayList<>(object.actions().size());
            for (MapObjectAction action : object.actions()) {
                actions.add(group.equals(action.group())
                        ? action.withSelected(actionId.equals(action.id()))
                        : action);
            }
            OBJECTS.set(objectIndex, object.withActions(actions));
            objectsByWorld = byWorld(OBJECTS, MapObjectSnapshot::dimension);
            return;
        }
    }

    static MapObjectSnapshot objectSnapshot(UUID objectId) {
        for (MapObjectSnapshot object : OBJECTS) {
            if (object.id().equals(objectId)) return object;
        }
        return null;
    }

    public static List<MapObjectSnapshot> objects(Level level) {
        if (level == null) return List.of();
        return objectsByWorld.getOrDefault(level.dimension().location(), List.of());
    }

    public static List<CommandOrderRoute> routes(Level level) {
        if (level == null) return List.of();
        return routesIn(level.dimension().location());
    }

    static List<CommandOrderRoute> routesIn(ResourceLocation dimension) {
        return routesByWorld.getOrDefault(dimension, List.of());
    }

    private record PendingRoute(CommandOrderRoute route, long createdAtMillis) {
        boolean confirmedBy(CommandOrderRoute server) {
            if (!route.dimension().equals(server.dimension()) || server.waypoints().isEmpty()) return false;
            // A snapshot can cover the same recruits but still predate the last Shift-click.
            // Compare map coordinates only: the server snaps clicks to the terrain.
            var expected = route.waypoints();
            var actual = server.waypoints();
            int offset = expected.size() - actual.size();
            if (offset < 0) return false;
            // A -> B -> A cannot be confirmed by an old snapshot containing just A.
            if (offset > 0 && sameColumn(actual.get(0), expected.get(0)) && !server.status().terminal()) return false;
            for (int i = 0; i < actual.size(); i++) {
                BlockPos a = actual.get(i), b = expected.get(i + offset);
                if (!sameColumn(a, b)) return false;
            }
            return new HashSet<>(server.members()).containsAll(route.members());
        }
    }

    public static void rememberStrategicFireOrder(Collection<UUID> members, BlockPos target,
                                                  int radiusX, int radiusZ, FireZoneShape shape) {
        if (target == null || members == null || members.isEmpty()) return;

        Set<UUID> assigned = new LinkedHashSet<>(members);
        releaseFromZones(assigned);
        FIRE_ZONES.add(new FireZone(Set.copyOf(assigned), target.immutable(), radiusX, radiusZ, shape,
                reachesCrew(assigned), System.currentTimeMillis()));
    }

    public static void releaseFromZones(Collection<UUID> members) {
        if (members == null || members.isEmpty() || FIRE_ZONES.isEmpty()) return;
        var zones = FIRE_ZONES.listIterator();
        while (zones.hasNext()) {
            FireZone zone = zones.next();
            if (Collections.disjoint(zone.members(), members)) continue;
            Set<UUID> left = new LinkedHashSet<>(zone.members());
            left.removeAll(members);
            if (left.isEmpty()) {
                zones.remove();
            } else {
                zones.set(new FireZone(Set.copyOf(left), zone.target(), zone.radiusX(), zone.radiusZ(),
                        zone.shape(), reachesCrew(left), zone.createdAtMillis()));
            }
        }
    }

    private static boolean reachesCrew(Set<UUID> members) {
        for (MapObjectSnapshot object : OBJECTS) {
            for (UUID member : object.crew()) {
                if (members.contains(member)) return true;
            }
        }
        return false;
    }

    public static List<FireZone> fireZones() {
        return VISIBLE_ZONES;
    }

    public record FireZone(Set<UUID> members, BlockPos target, int radiusX, int radiusZ,
                           FireZoneShape shape, boolean siege, long createdAtMillis) {
        public boolean commanded(Set<UUID> selection) {
            for (UUID member : members) {
                if (selection.contains(member)) return true;
            }
            return false;
        }
    }

    public static FireZoneShape fireZoneShape() {
        return fireZoneShape;
    }

    public static long snapshotRevision() {
        return snapshotRevision;
    }

    public static void cycleFireZoneShape() {
        fireZoneShape = fireZoneShape.next();
    }

}
