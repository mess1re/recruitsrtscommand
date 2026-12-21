package me.mss1r.recruitsrtscommand.network.packet;

import me.mss1r.recruitsrtscommand.network.RecruitsRTSCommandNetwork;
import me.mss1r.recruitsrtscommand.common.command.MapCommandOrderService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.UUID;

public record C2SCommandStrategicFireHoldPacket(UUID selectionId, java.util.List<UUID> members) {
    public static C2SCommandStrategicFireHoldPacket decode(FriendlyByteBuf buf) {
        return new C2SCommandStrategicFireHoldPacket(buf.readUUID(), CommandPacketCodecs.readMembers(buf));
    }

    public static void encode(C2SCommandStrategicFireHoldPacket packet, FriendlyByteBuf buf) {
        buf.writeUUID(packet.selectionId);
        CommandPacketCodecs.writeMembers(buf, packet.members);
    }

    public static void handle(C2SCommandStrategicFireHoldPacket packet, ServerPlayer player) {
        var accepted = MapCommandOrderService.INSTANCE.submitStrategicFireHoldOrder(player, packet.selectionId, packet.members);
        if (!accepted.isEmpty()) {
            RecruitsRTSCommandNetwork.sendFireZone(player, new S2CFireZonePacket(accepted, null));
        }
    }
}
