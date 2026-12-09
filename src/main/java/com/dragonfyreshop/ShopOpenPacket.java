package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.api.distmarker.Dist;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

public record ShopOpenPacket(int defaultPrice, int moddedEquipmentPrice, int uncraftableEquipmentPrice,
                             int moddedOrePrice, int balance, List<ShopOffer> offers) {
    public ShopOpenPacket {
        offers = List.copyOf(offers);
    }

    public static void encode(ShopOpenPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.defaultPrice);
        buffer.writeVarInt(packet.moddedEquipmentPrice);
        buffer.writeVarInt(packet.uncraftableEquipmentPrice);
        buffer.writeVarInt(packet.moddedOrePrice);
        buffer.writeInt(packet.balance);
        buffer.writeVarInt(packet.offers.size());
        for (ShopOffer offer : packet.offers) {
            buffer.writeResourceLocation(offer.itemId());
            buffer.writeItem(offer.item());
            buffer.writeVarInt(offer.price());
            buffer.writeVarInt(offer.count());
            buffer.writeUtf(offer.offerKey(), 256);
        }
    }

    public static ShopOpenPacket decode(FriendlyByteBuf buffer) {
        int defaultPrice = buffer.readVarInt();
        int equipmentPrice = buffer.readVarInt();
        int uncraftableEquipmentPrice = buffer.readVarInt();
        int orePrice = buffer.readVarInt();
        if (defaultPrice < 0 || equipmentPrice < 0 || uncraftableEquipmentPrice < 0 || orePrice < 0) {
            throw new IllegalArgumentException("Invalid shop price.");
        }
        int balance = buffer.readInt();
        int size = buffer.readVarInt();
        if (size < 0 || size > 4096) {
            throw new IllegalArgumentException("Invalid shop offer count: " + size);
        }
        List<ShopOffer> offers = new ArrayList<>(size);
        for (int i = 0; i < size; i++) {
            ResourceLocation id = buffer.readResourceLocation();
            offers.add(new ShopOffer(id, buffer.readItem(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUtf(256)));
        }
        return new ShopOpenPacket(defaultPrice, equipmentPrice, uncraftableEquipmentPrice,
            orePrice, balance, offers);
    }

    public static void handle(ShopOpenPacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.dragonfyreshop.client.ShopClient.open(packet)));
        context.setPacketHandled(true);
    }
}
