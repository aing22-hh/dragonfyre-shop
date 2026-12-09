package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

public record UpgradeRequestPacket(int slot, String curiosSlot, int curiosIndex) {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);

    public static void encode(UpgradeRequestPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.slot);
        buffer.writeBoolean(packet.curiosSlot != null);
        if (packet.curiosSlot != null) {
            buffer.writeUtf(packet.curiosSlot);
            buffer.writeVarInt(packet.curiosIndex);
        }
    }

    public static UpgradeRequestPacket decode(FriendlyByteBuf buffer) {
        int slot = buffer.readVarInt();
        if (!buffer.readBoolean()) {
            return new UpgradeRequestPacket(slot, null, -1);
        }
        return new UpgradeRequestPacket(slot, buffer.readUtf(64), buffer.readVarInt());
    }

    public static void handle(UpgradeRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                UpgradeService.upgrade(player, packet.slot, packet.curiosSlot, packet.curiosIndex);
            }
        });
        context.setPacketHandled(true);
    }
}