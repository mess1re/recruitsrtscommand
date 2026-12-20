package me.mss1r.recruitsrtscommand.network;

import me.mss1r.recruitsrtscommand.network.packet.C2SCommandAttackGroupPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandAttackObjectPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandBehaviorPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandFacePacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandMoveOrderPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandObjectActionPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandStrategicFireHoldPacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SCommandStrategicFirePacket;
import me.mss1r.recruitsrtscommand.network.packet.C2SRequestCommandMapSyncPacket;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;

public record CommandType<T>(String name, Class<T> packetClass, BiConsumer<T, FriendlyByteBuf> encode,
                             Function<FriendlyByteBuf, T> decode, BiConsumer<T, ServerPlayer> handle) {
    public static final String PROTOCOL = "4";

    public static final CommandType<C2SRequestCommandMapSyncPacket> SYNC = new CommandType<>(
            "sync", C2SRequestCommandMapSyncPacket.class, C2SRequestCommandMapSyncPacket::encode,
            C2SRequestCommandMapSyncPacket::decode, C2SRequestCommandMapSyncPacket::handle);
    public static final CommandType<C2SCommandMoveOrderPacket> MOVE = new CommandType<>(
            "move", C2SCommandMoveOrderPacket.class, C2SCommandMoveOrderPacket::encode,
            C2SCommandMoveOrderPacket::decode, C2SCommandMoveOrderPacket::handle);
    public static final CommandType<C2SCommandAttackGroupPacket> ATTACK_GROUP = new CommandType<>(
            "attack_group", C2SCommandAttackGroupPacket.class, C2SCommandAttackGroupPacket::encode,
            C2SCommandAttackGroupPacket::decode, C2SCommandAttackGroupPacket::handle);
    public static final CommandType<C2SCommandAttackObjectPacket> ATTACK_OBJECT = new CommandType<>(
            "attack_object", C2SCommandAttackObjectPacket.class, C2SCommandAttackObjectPacket::encode,
            C2SCommandAttackObjectPacket::decode, C2SCommandAttackObjectPacket::handle);
    public static final CommandType<C2SCommandStrategicFirePacket> FIRE = new CommandType<>(
            "fire", C2SCommandStrategicFirePacket.class, C2SCommandStrategicFirePacket::encode,
            C2SCommandStrategicFirePacket::decode, C2SCommandStrategicFirePacket::handle);
    public static final CommandType<C2SCommandFacePacket> FACE = new CommandType<>(
            "face", C2SCommandFacePacket.class, C2SCommandFacePacket::encode,
            C2SCommandFacePacket::decode, C2SCommandFacePacket::handle);
    public static final CommandType<C2SCommandStrategicFireHoldPacket> CEASE_FIRE = new CommandType<>(
            "cease_fire", C2SCommandStrategicFireHoldPacket.class, C2SCommandStrategicFireHoldPacket::encode,
            C2SCommandStrategicFireHoldPacket::decode, C2SCommandStrategicFireHoldPacket::handle);
    public static final CommandType<C2SCommandBehaviorPacket> BEHAVIOR = new CommandType<>(
            "behavior", C2SCommandBehaviorPacket.class, C2SCommandBehaviorPacket::encode,
            C2SCommandBehaviorPacket::decode, C2SCommandBehaviorPacket::handle);
    public static final CommandType<C2SCommandObjectActionPacket> OBJECT_ACTION = new CommandType<>(
            "object_action", C2SCommandObjectActionPacket.class, C2SCommandObjectActionPacket::encode,
            C2SCommandObjectActionPacket::decode, C2SCommandObjectActionPacket::handle);

    // Forge 1.20.1 uses these indices on the wire.
    public static final List<CommandType<?>> ALL = List.of(
            SYNC, MOVE, ATTACK_GROUP, ATTACK_OBJECT, FIRE, FACE, CEASE_FIRE, BEHAVIOR, OBJECT_ACTION);
}
