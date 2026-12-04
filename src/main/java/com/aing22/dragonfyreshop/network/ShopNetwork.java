package com.aing22.dragonfyreshop.network;

import com.aing22.dragonfyreshop.DragonfyreShop;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;
import net.minecraftforge.registries.ForgeRegistries;

public final class ShopNetwork {
    private static final String PROTOCOL = "1";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DragonfyreShop.MOD_ID, "main"),
            () -> PROTOCOL, PROTOCOL::equals, PROTOCOL::equals);
    private static int packetId;

    private ShopNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(OpenShopPacket.class, packetId++)
                .encoder(OpenShopPacket::encode).decoder(OpenShopPacket::decode)
                .consumerMainThread(OpenShopPacket::handle).add();
        CHANNEL.messageBuilder(BuyItemPacket.class, packetId++)
                .encoder(BuyItemPacket::encode).decoder(BuyItemPacket::decode)
                .consumerMainThread(BuyItemPacket::handle).add();
    }

    public static void openShop(ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), new OpenShopPacket());
    }

    public record OpenShopPacket() {
        public static void encode(OpenShopPacket msg, net.minecraft.network.FriendlyByteBuf buf) {}
        public static OpenShopPacket decode(net.minecraft.network.FriendlyByteBuf buf) { return new OpenShopPacket(); }
        public static void handle(OpenShopPacket msg, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
            var context = contextSupplier.get();
            context.enqueueWork(() -> com.aing22.dragonfyreshop.client.ShopScreen.open());
            context.setPacketHandled(true);
        }
    }

    public record BuyItemPacket(String itemId) {
        public static void encode(BuyItemPacket msg, net.minecraft.network.FriendlyByteBuf buf) { buf.writeUtf(msg.itemId, 256); }
        public static BuyItemPacket decode(net.minecraft.network.FriendlyByteBuf buf) { return new BuyItemPacket(buf.readUtf(256)); }
        public static void handle(BuyItemPacket msg, java.util.function.Supplier<net.minecraftforge.network.NetworkEvent.Context> contextSupplier) {
            var context = contextSupplier.get();
            context.enqueueWork(() -> {
                ServerPlayer player = context.getSender();
                if (player == null) return;
                ResourceLocation id = ResourceLocation.tryParse(msg.itemId);
                if (id == null || !ForgeRegistries.ITEMS.containsKey(id)) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Unknown shop item."));
                    return;
                }
                ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(id));
                if (stack.isEmpty()) return;
                int price = DragonfyreShop.ITEM_PRICE.get();
                Scoreboard scoreboard = player.getScoreboard();
                Objective objective = scoreboard.getObjective(DragonfyreShop.CURRENCY_OBJECTIVE.get());
                if (objective == null) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Shop currency objective is missing."));
                    return;
                }
                Score score = scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective);
                if (score.getScore() < price) {
                    player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Not enough coins. Price: " + price));
                    return;
                }
                if (!player.getInventory().add(stack.copy())) {
                    ItemEntity drop = new ItemEntity(player.level(), player.getX(), player.getY(), player.getZ(), stack.copy());
                    player.level().addFreshEntity(drop);
                }
                score.setScore(score.getScore() - price);
                player.sendSystemMessage(net.minecraft.network.chat.Component.literal("Purchased " + stack.getHoverName().getString() + " for " + price + " coins."));
            });
            context.setPacketHandled(true);
        }
    }
}
