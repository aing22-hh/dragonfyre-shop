package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record OpenShopRequestPacket() {
    public static void encode(OpenShopRequestPacket packet, FriendlyByteBuf buffer) {
    }

    public static OpenShopRequestPacket decode(FriendlyByteBuf buffer) {
        return new OpenShopRequestPacket();
    }

    public static void handle(OpenShopRequestPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                ShopNetwork.openShop(player);
            }
        });
        context.setPacketHandled(true);
    }
}
