package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.function.Supplier;

public record OpenUpgradeRequestPacket() {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);

    public static void encode(OpenUpgradeRequestPacket packet, FriendlyByteBuf buffer) {
    }

    public static OpenUpgradeRequestPacket decode(FriendlyByteBuf buffer) {
        return new OpenUpgradeRequestPacket();
    }

    public static void handle(OpenUpgradeRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                try {
                    UpgradeService.open(player);
                } catch (RuntimeException exception) {
                    LOGGER.error("Unable to open the smithy for {}.", player.getScoreboardName(), exception);
                    player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                            "message.dragonfyreshop.upgrade_open_failed"));
                }
            }
        });
        context.setPacketHandled(true);
    }
}