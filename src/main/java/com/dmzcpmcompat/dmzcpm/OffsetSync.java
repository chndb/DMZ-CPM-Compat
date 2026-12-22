package com.dmzcpmcompat.dmzcpm;

import io.netty.handler.codec.DecoderException;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = DMZCPM.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class OffsetSync {
    private static final String PROTOCOL_VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            ResourceLocation.fromNamespaceAndPath(DMZCPM.MODID, "main"),
            () -> PROTOCOL_VERSION,
            PROTOCOL_VERSION::equals,
            PROTOCOL_VERSION::equals
    );
    private static final Map<UUID, double[]> SERVER_OFFSETS = new ConcurrentHashMap<>();
    private static final Map<UUID, double[]> CLIENT_OFFSETS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<CubeHideGroup>> SERVER_GROUPS = new ConcurrentHashMap<>();
    private static final Map<UUID, List<CubeHideGroup>> CLIENT_GROUPS = new ConcurrentHashMap<>();
    private static final ThreadLocal<Deque<RenderedPlayer>> RENDERED_PLAYERS =
            ThreadLocal.withInitial(ArrayDeque::new);

    private OffsetSync() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, ClientOffsetsPacket.class, ClientOffsetsPacket::encode,
                ClientOffsetsPacket::decode, ClientOffsetsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(1, PlayerOffsetsPacket.class, PlayerOffsetsPacket::encode,
                PlayerOffsetsPacket::decode, PlayerOffsetsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(2, RemovePlayerOffsetsPacket.class, RemovePlayerOffsetsPacket::encode,
                RemovePlayerOffsetsPacket::decode, RemovePlayerOffsetsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(3, ClientGroupsPacket.class, ClientGroupsPacket::encode,
                ClientGroupsPacket::decode, ClientGroupsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CHANNEL.registerMessage(4, PlayerGroupsPacket.class, PlayerGroupsPacket::encode,
                PlayerGroupsPacket::decode, PlayerGroupsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CHANNEL.registerMessage(5, RemovePlayerGroupsPacket.class, RemovePlayerGroupsPacket::encode,
                RemovePlayerGroupsPacket::decode, RemovePlayerGroupsPacket::handle,
                Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void sendLocalOffsets() {
        CHANNEL.sendToServer(new ClientOffsetsPacket(Config.snapshotOffsets()));
    }

    public static void sendLocalGroups() {
        CHANNEL.sendToServer(new ClientGroupsPacket(Config.getGroups()));
    }

    public static List<CubeHideGroup> getGroups(UUID playerId, boolean localPlayer) {
        if (localPlayer) {
            return Config.getGroups();
        }
        return CLIENT_GROUPS.getOrDefault(playerId, List.of());
    }

    public static void beginRenderingPlayer(UUID playerId, boolean localPlayer) {
        RENDERED_PLAYERS.get().push(new RenderedPlayer(playerId, localPlayer));
    }

    public static void endRenderingPlayer() {
        Deque<RenderedPlayer> renderedPlayers = RENDERED_PLAYERS.get();
        if (!renderedPlayers.isEmpty()) {
            renderedPlayers.pop();
        }
        if (renderedPlayers.isEmpty()) {
            RENDERED_PLAYERS.remove();
        }
    }

    public static double getOffset(int index, double localValue, double previewValue) {
        Deque<RenderedPlayer> renderedPlayers = RENDERED_PLAYERS.get();
        if (renderedPlayers.isEmpty()) {
            RENDERED_PLAYERS.remove();
            return previewValue;
        }

        RenderedPlayer renderedPlayer = renderedPlayers.peek();
        if (renderedPlayer.localPlayer()) {
            return previewValue;
        }

        double[] offsets = CLIENT_OFFSETS.get(renderedPlayer.playerId());
        return offsets == null || index >= offsets.length ? localValue : offsets[index];
    }

    public static void clearClientOffsets() {
        CLIENT_OFFSETS.clear();
        CLIENT_GROUPS.clear();
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        for (Map.Entry<UUID, double[]> entry : SERVER_OFFSETS.entrySet()) {
            sendOffsetsTo(player, entry.getKey(), entry.getValue());
        }
        for (Map.Entry<UUID, List<CubeHideGroup>> entry : SERVER_GROUPS.entrySet()) {
            sendGroupsTo(player, entry.getKey(), entry.getValue());
        }
    }

    @SubscribeEvent
    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID playerId = event.getEntity().getUUID();
        if (SERVER_OFFSETS.remove(playerId) != null) {
            CHANNEL.send(PacketDistributor.ALL.noArg(), new RemovePlayerOffsetsPacket(playerId));
        }
        if (SERVER_GROUPS.remove(playerId) != null) {
            CHANNEL.send(PacketDistributor.ALL.noArg(), new RemovePlayerGroupsPacket(playerId));
        }
    }

    private static void sendOffsetsTo(ServerPlayer recipient, UUID playerId, double[] offsets) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> recipient), new PlayerOffsetsPacket(playerId, offsets));
    }

    private static void sendGroupsTo(ServerPlayer recipient, UUID playerId, List<CubeHideGroup> groups) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> recipient), new PlayerGroupsPacket(playerId, groups));
    }

    private static boolean isValidGroups(List<CubeHideGroup> groups) {
        return CubeHideGroup.isValidSyncList(groups);
    }

    private static void writeGroups(FriendlyByteBuf buffer, List<CubeHideGroup> groups) {
        buffer.writeVarInt(groups.size());
        for (CubeHideGroup group : groups) {
            buffer.writeUtf(group.toJson(), 8192);
        }
    }

    private static List<CubeHideGroup> readGroups(FriendlyByteBuf buffer) {
        int count = buffer.readVarInt();
        if (count < 0 || count > 128) {
            throw new DecoderException("Invalid DMZ CPM group count: " + count);
        }
        java.util.ArrayList<CubeHideGroup> groups = new java.util.ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            try {
                groups.add(CubeHideGroup.fromSyncJson(buffer.readUtf(8192)));
            } catch (RuntimeException exception) {
                throw new DecoderException("Invalid DMZ CPM group data", exception);
            }
        }
        if (!isValidGroups(groups)) {
            throw new DecoderException("Invalid DMZ CPM groups");
        }
        return List.copyOf(groups);
    }

    private static boolean isValidOffsets(double[] offsets) {
        if (offsets.length != Config.OFFSET_VALUES.size()) {
            return false;
        }
        for (double offset : offsets) {
            if (!Double.isFinite(offset) || offset < -128.0D || offset > 128.0D) {
                return false;
            }
        }
        return true;
    }

    private static void readOffsets(FriendlyByteBuf buffer, double[] offsets) {
        int count = buffer.readVarInt();
        if (count != Config.OFFSET_VALUES.size()) {
            throw new DecoderException("Invalid DMZ CPM offset count: " + count);
        }
        for (int i = 0; i < count; i++) {
            offsets[i] = buffer.readDouble();
        }
    }

    private record RenderedPlayer(UUID playerId, boolean localPlayer) {
    }

    private record ClientOffsetsPacket(double[] offsets) {
        private ClientOffsetsPacket {
            offsets = offsets.clone();
        }

        private static void encode(ClientOffsetsPacket packet, FriendlyByteBuf buffer) {
            buffer.writeVarInt(packet.offsets.length);
            for (double offset : packet.offsets) {
                buffer.writeDouble(offset);
            }
        }

        private static ClientOffsetsPacket decode(FriendlyByteBuf buffer) {
            double[] offsets = new double[Config.OFFSET_VALUES.size()];
            readOffsets(buffer, offsets);
            return new ClientOffsetsPacket(offsets);
        }

        private static void handle(ClientOffsetsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer sender = context.getSender();
            if (sender != null && isValidOffsets(packet.offsets)) {
                context.enqueueWork(() -> {
                    UUID playerId = sender.getUUID();
                    double[] offsets = packet.offsets.clone();
                    SERVER_OFFSETS.put(playerId, offsets);
                    CHANNEL.send(PacketDistributor.ALL.noArg(), new PlayerOffsetsPacket(playerId, offsets));
                });
            }
            context.setPacketHandled(true);
        }
    }

    private record PlayerOffsetsPacket(UUID playerId, double[] offsets) {
        private PlayerOffsetsPacket {
            offsets = offsets.clone();
        }

        private static void encode(PlayerOffsetsPacket packet, FriendlyByteBuf buffer) {
            buffer.writeUUID(packet.playerId);
            buffer.writeVarInt(packet.offsets.length);
            for (double offset : packet.offsets) {
                buffer.writeDouble(offset);
            }
        }

        private static PlayerOffsetsPacket decode(FriendlyByteBuf buffer) {
            UUID playerId = buffer.readUUID();
            double[] offsets = new double[Config.OFFSET_VALUES.size()];
            readOffsets(buffer, offsets);
            return new PlayerOffsetsPacket(playerId, offsets);
        }

        private static void handle(PlayerOffsetsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            if (isValidOffsets(packet.offsets)) {
                context.enqueueWork(() -> CLIENT_OFFSETS.put(packet.playerId, packet.offsets.clone()));
            }
            context.setPacketHandled(true);
        }
    }

    private record RemovePlayerOffsetsPacket(UUID playerId) {
        private static void encode(RemovePlayerOffsetsPacket packet, FriendlyByteBuf buffer) {
            buffer.writeUUID(packet.playerId);
        }

        private static RemovePlayerOffsetsPacket decode(FriendlyByteBuf buffer) {
            return new RemovePlayerOffsetsPacket(buffer.readUUID());
        }

        private static void handle(RemovePlayerOffsetsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> CLIENT_OFFSETS.remove(packet.playerId));
            context.setPacketHandled(true);
        }
    }

    private record ClientGroupsPacket(List<CubeHideGroup> groups) {
        private ClientGroupsPacket {
            groups = List.copyOf(groups);
        }

        private static void encode(ClientGroupsPacket packet, FriendlyByteBuf buffer) {
            writeGroups(buffer, packet.groups);
        }

        private static ClientGroupsPacket decode(FriendlyByteBuf buffer) {
            return new ClientGroupsPacket(readGroups(buffer));
        }

        private static void handle(ClientGroupsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            ServerPlayer sender = context.getSender();
            if (sender != null && isValidGroups(packet.groups)) {
                context.enqueueWork(() -> {
                    UUID playerId = sender.getUUID();
                    List<CubeHideGroup> groups = List.copyOf(packet.groups);
                    SERVER_GROUPS.put(playerId, groups);
                    CHANNEL.send(PacketDistributor.ALL.noArg(), new PlayerGroupsPacket(playerId, groups));
                });
            }
            context.setPacketHandled(true);
        }
    }

    private record PlayerGroupsPacket(UUID playerId, List<CubeHideGroup> groups) {
        private PlayerGroupsPacket {
            groups = List.copyOf(groups);
        }

        private static void encode(PlayerGroupsPacket packet, FriendlyByteBuf buffer) {
            buffer.writeUUID(packet.playerId);
            writeGroups(buffer, packet.groups);
        }

        private static PlayerGroupsPacket decode(FriendlyByteBuf buffer) {
            return new PlayerGroupsPacket(buffer.readUUID(), readGroups(buffer));
        }

        private static void handle(PlayerGroupsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> CLIENT_GROUPS.put(packet.playerId, List.copyOf(packet.groups)));
            context.setPacketHandled(true);
        }
    }

    private record RemovePlayerGroupsPacket(UUID playerId) {
        private static void encode(RemovePlayerGroupsPacket packet, FriendlyByteBuf buffer) {
            buffer.writeUUID(packet.playerId);
        }

        private static RemovePlayerGroupsPacket decode(FriendlyByteBuf buffer) {
            return new RemovePlayerGroupsPacket(buffer.readUUID());
        }

        private static void handle(RemovePlayerGroupsPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
            NetworkEvent.Context context = contextSupplier.get();
            context.enqueueWork(() -> CLIENT_GROUPS.remove(packet.playerId));
            context.setPacketHandled(true);
        }
    }
}