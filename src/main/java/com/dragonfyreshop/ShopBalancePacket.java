package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ShopBalancePacket(int balance) {
    public static void encode(ShopBalancePacket packet, FriendlyByteBuf buffer) {
        buffer.writeInt(packet.balance);
    }

    public static ShopBalancePacket decode(FriendlyByteBuf buffer) {
        return new ShopBalancePacket(buffer.readInt());
    }

    public static void handle(ShopBalancePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.dragonfyreshop.client.ShopClient.updateBalance(packet.balance)));
        context.setPacketHandled(true);
    }
}
