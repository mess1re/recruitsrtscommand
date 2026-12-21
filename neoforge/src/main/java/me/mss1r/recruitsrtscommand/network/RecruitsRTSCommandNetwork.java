package me.mss1r.recruitsrtscommand.network;

import me.mss1r.recruitsrtscommand.RecruitsRTSCommand;
import me.mss1r.recruitsrtscommand.api.MapObjectSnapshot;
import me.mss1r.recruitsrtscommand.client.command.ClientCommandPacketHandler;
import me.mss1r.recruitsrtscommand.common.command.CommandGroupSnapshot;
import me.mss1r.recruitsrtscommand.common.command.CommandOrderRoute;
import me.mss1r.recruitsrtscommand.network.packet.S2CCommandMapSnapshotsPacket;
import me.mss1r.recruitsrtscommand.network.packet.S2CFireZonePacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.List;

public final class RecruitsRTSCommandNetwork {
    private static final CustomPacketPayload.Type<Payload<S2CCommandMapSnapshotsPacket>> SNAPSHOT = type("snapshot");

    private static final CustomPacketPayload.Type<Payload<S2CFireZonePacket>> FIRE_ZONE = type("fire_zone");

    private RecruitsRTSCommandNetwork() {}

    private record Payload<T>(Type<Payload<T>> type, T packet) implements CustomPacketPayload {}

    private static <T> CustomPacketPayload.Type<Payload<T>> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RecruitsRTSCommand.MOD_ID, name));
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(CommandType.PROTOCOL).optional();
        for (var command : CommandType.ALL) register(registrar, command);
        registrar.playToClient(FIRE_ZONE, StreamCodec.of(
                (buf, payload) -> S2CFireZonePacket.encode(payload.packet(), buf),
                buf -> new Payload<>(FIRE_ZONE, S2CFireZonePacket.decode(buf))),
                (payload, context) -> ClientCommandPacketHandler.handleFireZone(payload.packet()));
        registrar.playToClient(SNAPSHOT, StreamCodec.of(
                (buf, payload) -> S2CCommandMapSnapshotsPacket.encode(payload.packet(), buf),
                buf -> new Payload<>(SNAPSHOT, S2CCommandMapSnapshotsPacket.decode(buf))), (payload, context) -> {
            var packet = payload.packet();
            ClientCommandPacketHandler.handleSnapshots(packet.snapshots(), packet.routes(), packet.objects(), packet.revision());
        });
    }

    private static <T> void register(PayloadRegistrar registrar, CommandType<T> command) {
        CustomPacketPayload.Type<Payload<T>> id = type(command.name());
        registrar.playToServer(id, StreamCodec.of(
                (buf, payload) -> command.encode().accept(payload.packet(), buf),
                buf -> new Payload<>(id, command.decode().apply(buf))), (payload, context) -> {
            if (context.player() instanceof ServerPlayer player) command.handle().accept(payload.packet(), player);
        });
    }

    public static void sendFireZone(ServerPlayer player, S2CFireZonePacket packet) {
        if (player.connection != null && player.connection.hasChannel(FIRE_ZONE)) {
            PacketDistributor.sendToPlayer(player, new Payload<>(FIRE_ZONE, packet));
        }
    }

    public static boolean canSendToServer() {
        var connection = Minecraft.getInstance().getConnection();
        return connection != null && connection.hasChannel(SNAPSHOT);
    }

    public static <T> void sendToServer(CommandType<T> command, T packet) {
        PacketDistributor.sendToServer(new Payload<>(type(command.name()), packet));
    }

    public static void sendSnapshots(ServerPlayer player, List<CommandGroupSnapshot> snapshots,
                                     List<CommandOrderRoute> routes, List<MapObjectSnapshot> objects, long revision) {
        if (player.connection.hasChannel(SNAPSHOT)) {
            PacketDistributor.sendToPlayer(player,
                    new Payload<>(SNAPSHOT, new S2CCommandMapSnapshotsPacket(snapshots, routes, objects, revision)));
        }
    }
}
