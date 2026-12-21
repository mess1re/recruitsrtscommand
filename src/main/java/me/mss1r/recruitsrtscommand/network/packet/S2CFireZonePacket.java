package me.mss1r.recruitsrtscommand.network.packet;

import me.mss1r.recruitsrtscommand.api.MapOrderListener.MapFireZone;
import me.mss1r.recruitsrtscommand.api.FireZoneShape;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;
import java.util.UUID;

/** Only accepted orders change the map. A null zone releases the listed units. */
public record S2CFireZonePacket(List<UUID> members, MapFireZone zone) {
    public static void encode(S2CFireZonePacket packet, FriendlyByteBuf buf) {
        CommandPacketCodecs.writeMembers(buf, packet.members);
        buf.writeNullable(packet.zone, (out, zone) -> {
            out.writeBlockPos(zone.center());
            out.writeVarInt(zone.radiusX());
            out.writeVarInt(zone.radiusZ());
            out.writeEnum(zone.shape());
        });
    }

    public static S2CFireZonePacket decode(FriendlyByteBuf buf) {
        return new S2CFireZonePacket(CommandPacketCodecs.readMembers(buf),
                buf.readNullable(in -> new MapFireZone(in.readBlockPos(), in.readVarInt(), in.readVarInt(),
                        in.readEnum(FireZoneShape.class))));
    }
}
