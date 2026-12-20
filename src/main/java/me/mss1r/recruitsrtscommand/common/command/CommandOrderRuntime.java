package me.mss1r.recruitsrtscommand.common.command;

import com.talhanation.recruits.CommandEvents;
import com.talhanation.recruits.entities.AbstractRecruitEntity;
import com.talhanation.recruits.entities.CaptainEntity;
import com.talhanation.recruits.util.FormationUtils;
import com.talhanation.recruits.util.RecruitCommanderUtil;
import me.mss1r.recruitsrtscommand.config.RecruitsRTSCommandServerConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import static me.mss1r.recruitsrtscommand.common.command.CommandUnits.*;
import static me.mss1r.recruitsrtscommand.common.command.CommandCombat.*;

final class CommandOrderRuntime {
    private static final double FORMATION_SLOT_TOLERANCE = 2.5D;
    private static final int FORMATION_SETTLE_TICKS = 20;
    private static final int PURSUIT_REPATH_TICKS = 20;
    private static final double PURSUIT_CONTACT = 12.0D;

    private final Map<OrderKey, ActiveOrder> orders = new HashMap<>();
    private final CommandMarchPriority marching = new CommandMarchPriority();
    private final CommandMapSnapshots snapshots;

    CommandOrderRuntime(CommandMapSnapshots snapshots) {
        this.snapshots = snapshots;
    }

    void pursue(ServerPlayer player, CommandSelection selection, UUID targetSquad, UUID targetObject) {
        ActiveOrder chase = new ActiveOrder(player.getUUID(), selection.memberIds(), selection.dimension());
        chase.pursuing = targetSquad;
        chase.pursuingObject = targetObject;
        chase.status = CommandOrderStatus.PURSUING;
        orders.put(unusedOrderKey(selection.selectionId(), selection.dimension()), chase);
    }

    void clearPlayerOrders(UUID playerId) {
        if (playerId == null) return;
        orders.entrySet().removeIf(entry -> playerId.equals(entry.getValue().ownerId));
        marching.clearOwner(playerId);
    }

    void clearAll() {
        orders.clear();
        marching.clear();
    }

    List<CommandOrderRoute> buildRoutes(ServerPlayer player) {
        if (player == null) return List.of();

        List<CommandOrderRoute> routes = new ArrayList<>();
        for (ActiveOrder order : orders.values()) {
            if (!player.getUUID().equals(order.ownerId)) continue;

            ServerLevel level = serverLevel(player.serverLevel().getServer(), order.dimension);
            List<AbstractRecruitEntity> walking = level == null
                    ? List.of()
                    : resolveMembers(level, order.memberIds, order.ownerId);
            BlockPos origin = walking.isEmpty() ? null : BlockPos.containing(centerOf(walking));
            List<UUID> markers = order.ship == null ? List.copyOf(order.memberIds) : List.of(order.ship);
            routes.add(new CommandOrderRoute(markers, order.dimension,
                    origin, order.waypoints.snapshot(), order.status));
        }
        return routes;
    }

    void submitMoveOrder(ServerPlayer player, UUID selectionId, BlockPos target, boolean append,
                                int formation) {
        submitMoveOrder(player, selectionId, null, target, append, formation, false, false);
    }

    void submitMoveOrder(ServerPlayer player, UUID selectionId, List<UUID> members, BlockPos target,
                                boolean append, int formation, boolean tight, boolean holdFormation) {
        if (player == null || selectionId == null || target == null) return;

        CommandSelection selection = members == null || members.isEmpty()
                ? snapshots.resolveOwnedSelection(player, selectionId)
                : snapshots.resolveClientSelection(player, selectionId, members);
        if (selection == null || !snapshots.canCommand(player, selection)) return;

        ServerLevel level = serverLevel(player.serverLevel().getServer(), selection.dimension());
        if (level == null || !level.getWorldBorder().isWithinBounds(target)) return;

        if (append) {
            appendMoveOrder(player, selection, target, formation, tight, holdFormation);
            return;
        }

        detachMembersFromOrders(player.getUUID(), selection.dimension(), selection.memberIds());
        OrderKey key = unusedOrderKey(selection.selectionId(), selection.dimension());
        ActiveOrder order = new ActiveOrder(player.getUUID(), selection.memberIds(), selection.dimension());
        order.appendMove(target, formation, tight, holdFormation);
        orders.put(key, order);
    }

    void sail(CommandSelection crew, BlockPos target, boolean append) {
        UUID ship = crew.selectionId();
        var iterator = orders.values().iterator();
        while (iterator.hasNext()) {
            ActiveOrder order = iterator.next();
            if (!ship.equals(order.ship) || !order.dimension.equals(crew.dimension())) continue;
            if (append && !order.status.terminal() && order.ownerId.equals(crew.ownerId())
                    && order.memberIds.containsAll(crew.memberIds())) {
                order.waypoints.append(target);
                return;
            }
            iterator.remove();
        }
        detachMembersFromOrders(crew.ownerId(), crew.dimension(), crew.memberIds());
        ActiveOrder order = new ActiveOrder(crew.ownerId(), crew.memberIds(), crew.dimension());
        order.ship = ship;
        order.waypoints.append(target);
        orders.put(unusedOrderKey(ship, crew.dimension()), order);
    }

    private void appendMoveOrder(ServerPlayer player, CommandSelection selection, BlockPos target,
                                 int formation, boolean tight, boolean holdFormation) {
        Set<UUID> remaining = new LinkedHashSet<>(selection.memberIds());
        List<Map.Entry<OrderKey, ActiveOrder>> existing = new ArrayList<>(orders.entrySet());

        for (Map.Entry<OrderKey, ActiveOrder> entry : existing) {
            ActiveOrder current = entry.getValue();
            if (!player.getUUID().equals(current.ownerId)
                    || !selection.dimension().equals(entry.getKey().dimension)
                    || current.ship != null || current.pursuing != null || current.pursuingObject != null
                    || current.waypoints.isEmpty() || current.status.terminal()) {
                continue;
            }

            Set<UUID> selectedHere = new LinkedHashSet<>(current.memberIds);
            selectedHere.retainAll(remaining);
            if (selectedHere.isEmpty()) continue;

            ActiveOrder appended;
            if (selectedHere.size() == current.memberIds.size()) {
                appended = current;
            } else {
                current.memberIds.removeAll(selectedHere);
                appended = current.copyMarchFor(selectedHere);
                orders.put(new OrderKey(UUID.randomUUID(), selection.dimension()), appended);
            }
            appended.appendMove(target, formation, tight, holdFormation);
            remaining.removeAll(selectedHere);
        }

        for (Map.Entry<OrderKey, ActiveOrder> entry : existing) {
            ActiveOrder current = entry.getValue();
            if (!player.getUUID().equals(current.ownerId)
                    || !selection.dimension().equals(entry.getKey().dimension)
                    || current.ship == null && current.pursuing == null && current.pursuingObject == null && !current.status.terminal()) {
                continue;
            }
            current.memberIds.removeAll(selection.memberIds());
            if (current.memberIds.isEmpty()) orders.remove(entry.getKey(), current);
        }

        if (!remaining.isEmpty()) {
            ActiveOrder order = new ActiveOrder(player.getUUID(), remaining, selection.dimension());
            order.appendMove(target, formation, tight, holdFormation);
            orders.put(unusedOrderKey(selection.selectionId(), selection.dimension()), order);
        }
    }

    void tick(MinecraftServer server) {
        marching.clear();
        if (server == null || orders.isEmpty()) return;

        double arrivalDistance = Math.max(4.0D, RecruitsRTSCommandServerConfig.ARRIVAL_DISTANCE_BLOCKS.get());
        int repathInterval = Math.max(20, RecruitsRTSCommandServerConfig.REPATH_INTERVAL_TICKS.get());
        boolean continueInCombat = RecruitsRTSCommandServerConfig.CONTINUE_MOVE_IN_COMBAT.get();

        orders.entrySet().removeIf(entry -> tickOrder(server, entry.getKey(), entry.getValue(),
                arrivalDistance, repathInterval, continueInCombat));
    }

    private boolean tickOrder(MinecraftServer server, OrderKey key, ActiveOrder order, double arrivalDistance,
                              int repathInterval, boolean continueInCombat) {
        ServerPlayer owner = server.getPlayerList().getPlayer(order.ownerId);
        if (owner == null) return true;

        ServerLevel level = serverLevel(server, key.dimension);
        if (level == null) return true;

        List<AbstractRecruitEntity> recruits = resolveMembers(level, order.memberIds, order.ownerId);
        if (recruits.isEmpty()) return true;
        if (order.ship != null && (!(recruits.get(0) instanceof CaptainEntity captain)
                || !SmallShipsOrders.checkHelm(captain, order.ship, order.issuedWaypoint))) {
            return true;
        }
        if (order.status.terminal()) return level.getGameTime() >= order.expiresAt;

        if (order.pursuing != null || order.pursuingObject != null) {
            return tickPursuit(owner, level, order, recruits);
        }

        if (order.waypoints.isEmpty()) return true;
        if (!continueInCombat && recruits.stream().anyMatch(CommandUnits::isInCombat)) {
            if (order.ship != null) {
                halt(recruits);
                return true;
            }
            for (AbstractRecruitEntity recruit : recruits) {
                recruit.setShouldMovePos(false);
                recruit.clearMovePos();
            }
            return true;
        }

        BlockPos target = order.waypoints.peekFirst();
        if (target == null) return true;

        if (hasArrived(order, recruits, target, arrivalDistance)) {
            order.waypoints.pollFirst();
            order.resetIssueState();
            target = order.waypoints.peekFirst();
            if (target == null) {
                finishOrder(order, level, CommandOrderStatus.ARRIVED);
                return false;
            }
        }

        order.ticksSinceIssue++;
        BlockPos surface = order.issuedWaypoint;
        if (order.ship != null) {
            if (!order.commandIssued) surface = SmallShipsOrders.waypoint(level, (CaptainEntity) recruits.get(0), target);
        } else if (!order.commandIssued || order.ticksSinceIssue % repathInterval == 0) {
            surface = mapTarget(level, target);
        }
        boolean newWaypoint = !order.commandIssued || !Objects.equals(order.issuedWaypoint, surface);
        if (newWaypoint) issueMove(owner, level, recruits, order, surface, true);

        order.progress.update(meanRemainingDistance(order, recruits, surface));
        if (order.progress.timedOut()) {
            halt(recruits);
            finishOrder(order, level, CommandOrderStatus.BLOCKED);
            return false;
        }
        boolean retry = order.progress.shouldRetry();
        boolean dueForRepath = order.ship == null && order.formation <= 0 && !order.progress.stalled()
                && order.ticksSinceIssue >= repathInterval;
        if (!newWaypoint && (retry || dueForRepath)) {
            issueMove(owner, level, recruits, order, surface, false);
            if (retry) order.progress.retried();
        }
        order.status = order.progress.stalled() ? CommandOrderStatus.REPATHING : CommandOrderStatus.MOVING;

        if (order.ship == null) {
            for (AbstractRecruitEntity recruit : recruits) {
                marching.claim(recruit.getUUID(), order.ownerId, order.dimension);
            }
        }

        return false;
    }

    private boolean tickPursuit(ServerPlayer owner, ServerLevel level, ActiveOrder order,
                                List<AbstractRecruitEntity> recruits) {
        order.ticksSinceIssue++;
        if (order.ticksSinceIssue < PURSUIT_REPATH_TICKS) return false;
        order.ticksSinceIssue = 0;

        List<LivingEntity> targets = owner.serverLevel() == level
                ? snapshots.visiblePursuitTargets(owner, order.pursuing, order.pursuingObject) : new ArrayList<>();
        targets.removeIf(target -> !recruits.get(0).canAttack(target));
        if (targets.isEmpty()) {
            halt(recruits);
            finishOrder(order, level, CommandOrderStatus.TARGET_LOST);
            return false;
        }

        Map<UUID, LivingEntity> assignment = assignTargets(recruits, targets);
        boolean anyShooters = false;
        boolean anyFar = false;

        for (AbstractRecruitEntity recruit : recruits) {
            LivingEntity victim = assignment.get(recruit.getUUID());
            if (victim == null) continue;

            recruit.setTarget(victim);
            if (isRangedLike(recruit)) {
                anyShooters = true;
                holdShootingPosition(recruit, victim);
                continue;
            }
            if (recruit.distanceToSqr(victim) <= PURSUIT_CONTACT * PURSUIT_CONTACT) {
                recruit.setShouldMovePos(false);
                continue;
            }
            anyFar = true;
            RecruitCommanderUtil.setRecruitsMove(List.of(recruit),
                    FormationUtils.getPositionOrSurface(level, victim.blockPosition()));
        }

        if (!anyFar && !anyShooters) finishOrder(order, level, CommandOrderStatus.ARRIVED);
        return false;
    }

    private boolean hasArrived(ActiveOrder order, List<AbstractRecruitEntity> recruits,
                               BlockPos target, double arrivalDistance) {
        if (!order.commandIssued) return false;
        if (order.ship != null) {
            var captain = recruits.get(0);
            return SmallShipsOrders.reached(captain.getX(), captain.getZ(), target);
        }
        if (order.formation > 0 && order.ticksSinceIssue < FORMATION_SETTLE_TICKS) return false;

        return CommandMarchProgress.enoughArrived(recruits, recruit -> order.formation > 0
                ? isAtAssignedSpot(recruit)
                : horizontalDistSqr(recruit.position(), Vec3.atCenterOf(target)) <= arrivalDistance * arrivalDistance);
    }

    private boolean isAtAssignedSpot(AbstractRecruitEntity recruit) {
        Vec3 assigned = recruit.getHoldPos();
        if (assigned == null) return false;
        double dx = recruit.getX() - assigned.x;
        double dz = recruit.getZ() - assigned.z;
        return dx * dx + dz * dz <= FORMATION_SLOT_TOLERANCE * FORMATION_SLOT_TOLERANCE;
    }

    private void issueMove(ServerPlayer owner, ServerLevel level, List<AbstractRecruitEntity> recruits,
                           ActiveOrder order, BlockPos surface, boolean newWaypoint) {
        if (newWaypoint) {
            standDown(owner, recruits);
            RecruitCommanderUtil.setRecruitsClearTargets(recruits);
        }

        if (order.ship != null) {
            SmallShipsOrders.sailTo((CaptainEntity) recruits.get(0), surface);
        } else {
            for (AbstractRecruitEntity recruit : recruits) {
                CommandMarchGoals.install(recruit.goalSelector, () -> recruit.isAlive()
                        && marching.contains(recruit.getUUID(), recruit.getOwnerUUID(),
                        recruit.level().dimension().location()));
            }
            if (order.formation > 0) {
                if (newWaypoint) order.facingYaw = facingYaw(centerOf(recruits), Vec3.atCenterOf(surface), order.facingYaw);
                applyFormationFacing(owner, order, recruits, Vec3.atCenterOf(surface));
            } else {
                RecruitCommanderUtil.setRecruitsMove(recruits, surface);
            }
        }

        order.commandIssued = true;
        order.issuedWaypoint = surface.immutable();
        order.ticksSinceIssue = 0;
    }

    private void applyFormationFacing(ServerPlayer owner, ActiveOrder order,
                                      List<AbstractRecruitEntity> recruits, Vec3 center) {
        float previousYaw = owner.getYRot();
        float previousHeadYaw = owner.getYHeadRot();
        owner.setYRot(order.facingYaw);
        owner.setYHeadRot(order.facingYaw);
        try {
            CommandEvents.applyFormation(order.formation, recruits, owner, center, order.tight,
                    order.holdFormation);
        } finally {
            owner.setYRot(previousYaw);
            owner.setYHeadRot(previousHeadYaw);
        }
    }

    void detachMembersFromOrders(UUID ownerId, ResourceLocation dimension,
                                 Collection<UUID> members) {
        marching.remove(ownerId, dimension, members);
        Set<UUID> affected = members instanceof Set<UUID> set ? set : new HashSet<>(members);
        var iterator = orders.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<OrderKey, ActiveOrder> entry = iterator.next();
            ActiveOrder order = entry.getValue();
            if (!Objects.equals(ownerId, order.ownerId)
                    || !Objects.equals(dimension, entry.getKey().dimension)) {
                continue;
            }
            order.memberIds.removeAll(affected);
            if (order.memberIds.isEmpty()) {
                iterator.remove();
            }
        }
    }

    private OrderKey unusedOrderKey(UUID preferred, ResourceLocation dimension) {
        OrderKey key = new OrderKey(preferred, dimension);
        while (orders.containsKey(key)) {
            key = new OrderKey(UUID.randomUUID(), dimension);
        }
        return key;
    }

    private double meanRemainingDistance(ActiveOrder order, List<AbstractRecruitEntity> recruits, BlockPos target) {
        double distance = 0;
        for (AbstractRecruitEntity recruit : recruits) {
            Vec3 assigned = order.formation > 0 ? recruit.getHoldPos() : null;
            if (assigned == null) assigned = Vec3.atCenterOf(target);
            distance += Math.sqrt(horizontalDistSqr(recruit.position(), assigned));
        }
        return distance / recruits.size();
    }

    private static void halt(List<AbstractRecruitEntity> recruits) {
        for (AbstractRecruitEntity recruit : recruits) {
            recruit.setTarget(null);
            recruit.clearMovePos();
            recruit.setFollowState(2);
            recruit.getNavigation().stop();
        }
    }

    private static void finishOrder(ActiveOrder order, ServerLevel level, CommandOrderStatus status) {
        order.status = status;
        order.expiresAt = level.getGameTime() + (status == CommandOrderStatus.ARRIVED ? 100 : 400);
    }

    private record OrderKey(UUID selectionId, ResourceLocation dimension) {
    }

    private static final class ActiveOrder {
        private final UUID ownerId;
        private final ResourceLocation dimension;
        private final Set<UUID> memberIds = new LinkedHashSet<>();
        private final CommandRouteQueue waypoints = new CommandRouteQueue();
        private boolean commandIssued;
        private BlockPos issuedWaypoint;
        private int ticksSinceIssue;
        private int formation;
        private float facingYaw;
        private UUID ship;
        private UUID pursuing;
        private UUID pursuingObject;
        private boolean tight;
        private boolean holdFormation;
        private final CommandMarchProgress progress = new CommandMarchProgress();
        private CommandOrderStatus status = CommandOrderStatus.MOVING;
        private long expiresAt;

        private ActiveOrder(UUID ownerId, Collection<UUID> members, ResourceLocation dimension) {
            this.ownerId = ownerId;
            this.dimension = dimension;
            this.memberIds.addAll(members);
        }

        private void appendMove(BlockPos target, int formation, boolean tight, boolean holdFormation) {
            int nextFormation = Mth.clamp(formation, 0, 8);
            if (this.formation != nextFormation || this.tight != tight || this.holdFormation != holdFormation) {
                resetIssueState();
            }
            this.formation = nextFormation;
            this.tight = tight;
            this.holdFormation = holdFormation;
            waypoints.append(target);
        }

        private ActiveOrder copyMarchFor(Collection<UUID> members) {
            ActiveOrder copy = new ActiveOrder(ownerId, members, dimension);
            copy.waypoints.copyFrom(waypoints);
            copy.formation = formation;
            copy.facingYaw = facingYaw;
            copy.tight = tight;
            copy.holdFormation = holdFormation;
            copy.resetIssueState();
            return copy;
        }

        private void resetIssueState() {
            commandIssued = false;
            issuedWaypoint = null;
            ticksSinceIssue = 0;
            progress.reset();
            status = CommandOrderStatus.MOVING;
        }
    }
}
