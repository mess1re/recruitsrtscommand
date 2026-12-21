package me.mss1r.recruitsrtscommand.network;

import me.mss1r.recruitsrtscommand.RecruitsRTSCommand;
import me.mss1r.recruitsrtscommand.client.command.ClientCommandPacketHandler;
import me.mss1r.recruitsrtscommand.common.command.CommandGroupSnapshot;
import me.mss1r.recruitsrtscommand.network.packet.S2CCommandMapSnapshotsPacket;
import me.mss1r.recruitsrtscommand.network.packet.S2CFireZonePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.List;

public final class RecruitsRTSCommandNetwork {
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(RecruitsRTSCommand.MOD_ID, "main"),
            () -> CommandType.PROTOCOL,
            NetworkRegistry.acceptMissingOr(CommandType.PROTOCOL),
            NetworkRegistry.acceptMissingOr(CommandType.PROTOCOL)
    );

    private RecruitsRTSCommandNetwork() {}

    public static void init() {
        int id = 0;
        for (var type : CommandType.ALL) register(id++, type);
        CHANNEL.registerMessage(id++, S2CFireZonePacket.class, S2CFireZonePacket::encode, S2CFireZonePacket::decode,
                (packet, supplier) -> {
                    var context = supplier.get();
                    context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientCommandPacketHandler.handleFireZone(packet)));
                    context.setPacketHandled(true);
                }, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(id, S2CCommandMapSnapshotsPacket.class,
                S2CCommandMapSnapshotsPacket::encode, S2CCommandMapSnapshotsPacket::decode, (packet, supplier) -> {
                    var context = supplier.get();
                    context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                            () -> () -> ClientCommandPacketHandler.handleSnapshots(
                                    packet.snapshots(), packet.routes(), packet.objects(), packet.revision())));
                    context.setPacketHandled(true);
                }, java.util.Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    private static <T> void register(int id, CommandType<T> type) {
        CHANNEL.registerMessage(id, type.packetClass(), type.encode(), type.decode(), (packet, supplier) -> {
            var context = supplier.get();
            ServerPlayer sender = context.getSender();
            if (sender != null) context.enqueueWork(() -> type.handle().accept(packet, sender));
            context.setPacketHandled(true);
        }, java.util.Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static <T> void sendToServer(CommandType<T> type, T packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendSnapshots(ServerPlayer player, List<CommandGroupSnapshot> snapshots,
                                     List<me.mss1r.recruitsrtscommand.common.command.CommandOrderRoute> routes,
                                     List<me.mss1r.recruitsrtscommand.api.MapObjectSnapshot> objects, long revision) {
        if (player == null || player.connection == null || !CHANNEL.isRemotePresent(player.connection.connection)) {
            return;
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new S2CCommandMapSnapshotsPacket(snapshots, routes, objects, revision));
    }

    public static void sendFireZone(ServerPlayer player, S2CFireZonePacket packet) {
        if (player.connection != null && CHANNEL.isRemotePresent(player.connection.connection)) {
            CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
        }
    }

    public static boolean canSendToServer() {
        return DistExecutor.unsafeCallWhenOn(Dist.CLIENT, () -> RecruitsRTSCommandNetwork::isClientChannelPresent);
    }

    private static boolean isClientChannelPresent() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() == null) return false;
        return CHANNEL.isRemotePresent(minecraft.getConnection().getConnection());
    }
}
