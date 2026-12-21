package me.mss1r.recruitsrtscommand.network.packet;

import me.mss1r.recruitsrtscommand.common.command.MapCommandOrderService;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record C2SRequestCommandMapSyncPacket(java.util.List<java.util.UUID> selected, long revision) {
    public static C2SRequestCommandMapSyncPacket decode(FriendlyByteBuf buf) {
        return new C2SRequestCommandMapSyncPacket(CommandPacketCodecs.readMembers(buf), buf.readVarLong());
    }

    public static void encode(C2SRequestCommandMapSyncPacket packet, FriendlyByteBuf buf) {
        CommandPacketCodecs.writeMembers(buf, packet.selected);
        buf.writeVarLong(packet.revision);
    }

    public static void handle(C2SRequestCommandMapSyncPacket packet, ServerPlayer player) {
        MapCommandOrderService.INSTANCE.sendSnapshots(player, packet.selected, packet.revision);
    }
}
