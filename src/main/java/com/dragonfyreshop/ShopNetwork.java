package com.dragonfyreshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;

public final class ShopNetwork {
    private static final String PROTOCOL = "16";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(DragonfyreShop.MOD_ID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals);

    private ShopNetwork() {
    }

    public static void register() {
        CHANNEL.registerMessage(0, ShopOpenPacket.class, ShopOpenPacket::encode, ShopOpenPacket::decode,
                ShopOpenPacket::handle);
        CHANNEL.registerMessage(1, PurchasePacket.class, PurchasePacket::encode, PurchasePacket::decode,
                PurchasePacket::handle);
        CHANNEL.registerMessage(2, OpenShopRequestPacket.class, OpenShopRequestPacket::encode,
                OpenShopRequestPacket::decode, OpenShopRequestPacket::handle);
        CHANNEL.registerMessage(3, ShopBalancePacket.class, ShopBalancePacket::encode,
                ShopBalancePacket::decode, ShopBalancePacket::handle);
        CHANNEL.registerMessage(4, UpgradeOpenPacket.class, UpgradeOpenPacket::encode,
            UpgradeOpenPacket::decode, UpgradeOpenPacket::handle);
        CHANNEL.registerMessage(5, UpgradeRequestPacket.class, UpgradeRequestPacket::encode,
            UpgradeRequestPacket::decode, UpgradeRequestPacket::handle);
        CHANNEL.registerMessage(6, OpenUpgradeRequestPacket.class, OpenUpgradeRequestPacket::encode,
            OpenUpgradeRequestPacket::decode, OpenUpgradeRequestPacket::handle);
    }

    public static void openShop(ServerPlayer player) {
        ShopCatalog catalog = ShopCatalog.get();
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Objective objective = scoreboard.getObjective(catalog.currencyObjective());
        if (objective == null) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.translatable(
                    "message.dragonfyreshop.missing_objective", catalog.currencyObjective()));
            return;
        }
        Score score = scoreboard.getPlayerScores(player.getScoreboardName()).get(objective);
        int balance = score == null ? 0 : score.getScore();
        List<ShopOffer> offers = new ArrayList<>(catalog.offers());
        if (ModList.get().isLoaded("apotheosis")) {
            ResourceLocation gemId = new ResourceLocation("apotheosis", "gem");
            ItemStack gem = ApotheosisIntegration.createGem(player.serverLevel());
            if (!gem.isEmpty()) {
                offers.removeIf(offer -> offer.itemId().equals(gemId));
                offers.add(new ShopOffer(gemId, gem, ShopCatalog.GEM_PRICE, 1));
            }
        }
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
            new ShopOpenPacket(catalog.defaultPrice(), catalog.moddedEquipmentPrice(),
                catalog.uncraftableEquipmentPrice(), catalog.moddedOrePrice(), balance, offers));
    }

    public static void syncBalance(ServerPlayer player) {
        ShopCatalog catalog = ShopCatalog.get();
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Objective objective = scoreboard.getObjective(catalog.currencyObjective());
        if (objective == null) {
            return;
        }
        Score score = scoreboard.getPlayerScores(player.getScoreboardName()).get(objective);
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player),
                new ShopBalancePacket(score == null ? 0 : score.getScore()));
    }

    public static void purchase(ResourceLocation itemId) {
        CHANNEL.sendToServer(new PurchasePacket(itemId));
    }

    public static void requestOpenShop() {
        CHANNEL.sendToServer(new OpenShopRequestPacket());
    }

    public static void openUpgrade(ServerPlayer player) {
        UpgradeService.open(player);
    }

    public static void upgrade(int slot, String curiosSlot, int curiosIndex) {
        CHANNEL.sendToServer(new UpgradeRequestPacket(slot, curiosSlot, curiosIndex));
    }

    public static void requestOpenUpgrade() {
        CHANNEL.sendToServer(new OpenUpgradeRequestPacket());
    }

    public static void sendUpgradeOpen(ServerPlayer player, UpgradeOpenPacket packet) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }
}
