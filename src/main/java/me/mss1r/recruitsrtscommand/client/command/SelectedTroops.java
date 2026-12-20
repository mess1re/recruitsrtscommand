package me.mss1r.recruitsrtscommand.client.command;

import me.mss1r.recruitsrtscommand.common.command.CommandGroupSnapshot;
import net.minecraft.core.BlockPos;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public record SelectedTroops(Set<UUID> squads, int infantry, int ranged, int cavalry, int shooters,
                             int aggro, boolean shields, boolean firing, BlockPos center) {
    static final SelectedTroops EMPTY = new SelectedTroops(Set.of(), 0, 0, 0, 0,
            SquadClusters.MIXED, false, false, null);

    public int size() {
        return infantry + ranged + cavalry;
    }

    static SelectedTroops from(List<CommandGroupSnapshot> groups, Set<UUID> selected) {
        if (selected.isEmpty()) return EMPTY;
        Set<UUID> squads = new HashSet<>();
        int infantry = 0, ranged = 0, cavalry = 0, shooters = 0;
        int aggro = SquadClusters.MIXED;
        boolean shields = true, firing = true;
        long x = 0, y = 0, z = 0;
        int count = 0;
        for (var group : groups) {
            for (var unit : group.units()) {
                if (!selected.contains(unit.unitId())) continue;
                squads.add(group.selectionId());
                switch (unit.type()) {
                    case RANGED -> ranged++;
                    case CAVALRY -> cavalry++;
                    default -> infantry++;
                }
                if (unit.canVolley()) shooters++;
                if (count == 0) aggro = unit.aggro();
                else if (aggro != unit.aggro()) aggro = SquadClusters.MIXED;
                shields &= unit.shields();
                firing &= unit.firing();
                x += unit.position().getX();
                y += unit.position().getY();
                z += unit.position().getZ();
                count++;
            }
        }
        if (count == 0) return EMPTY;
        BlockPos center = new BlockPos((int) Math.floorDiv(x, count), (int) Math.floorDiv(y, count),
                (int) Math.floorDiv(z, count));
        return new SelectedTroops(Set.copyOf(squads), infantry, ranged, cavalry, shooters, aggro, shields, firing, center);
    }
}
