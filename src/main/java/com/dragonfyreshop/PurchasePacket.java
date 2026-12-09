package com.dragonfyreshop;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record PurchasePacket(ResourceLocation itemId, String offerKey) {
    private static final int MAIN_INVENTORY_SLOTS = 36;

    public static void encode(PurchasePacket packet, FriendlyByteBuf buffer) {
        buffer.writeResourceLocation(packet.itemId);
        buffer.writeUtf(packet.offerKey, 256);
    }

    public static PurchasePacket decode(FriendlyByteBuf buffer) {
        return new PurchasePacket(buffer.readResourceLocation(), buffer.readUtf(256));
    }

    public static void handle(PurchasePacket packet, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player != null) {
                purchase(player, packet.itemId, packet.offerKey);
            }
        });
        context.setPacketHandled(true);
    }

    private static void purchase(ServerPlayer player, ResourceLocation itemId, String offerKey) {
        try {
            completePurchase(player, itemId, offerKey);
        } finally {
            ShopNetwork.syncBalance(player);
        }
    }

    private static void completePurchase(ServerPlayer player, ResourceLocation itemId, String offerKey) {
        ShopCatalog catalog = ShopCatalog.get();
        ItemStack requested = new ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(itemId));
        boolean curioEquipment = ModList.get().isLoaded("curios")
            && !CuriosIntegration.getOptions(player, requested).isEmpty();
        ShopOffer offer = isApotheosisGem(itemId)
            ? ApotheosisIntegration.findGemOffer(offerKey)
            : catalog.find(itemId, curioEquipment);
        if (offer == null) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.offer_unavailable"));
            return;
        }

        Objective objective = player.getServer().getScoreboard().getObjective(catalog.currencyObjective());
        if (objective == null) {
            player.sendSystemMessage(Component.translatable(
                    "message.dragonfyreshop.missing_objective", catalog.currencyObjective()));
            return;
        }

        Score score = player.getServer().getScoreboard()
                .getOrCreatePlayerScore(player.getScoreboardName(), objective);
        int totalPrice = offer.price() * offer.count();
        if (score.getScore() < totalPrice) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.insufficient_funds",
                    totalPrice, score.getScore()));
            return;
        }

        ItemStack purchase = offer.item();
        if (purchase.isEmpty()) {
            player.sendSystemMessage(Component.translatable(
                    "message.dragonfyreshop.offer_unavailable"));
            return;
        }
        purchase.setCount(offer.count());
        Container inventory = player.getInventory();
        if (!canFit(inventory, purchase)) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.inventory_full"));
            return;
        }

        addToInventory(inventory, purchase);
        score.setScore(score.getScore() - totalPrice);
        player.sendSystemMessage(Component.translatable("message.dragonfyreshop.purchase_success",
                offer.count(), purchase.getHoverName(), totalPrice));
    }

    private static boolean isApotheosisGem(ResourceLocation itemId) {
        return "apotheosis".equals(itemId.getNamespace())
            && itemId.getPath().toLowerCase(java.util.Locale.ROOT).contains("gem");
    }

    private static boolean canFit(Container inventory, ItemStack stack) {
        int capacity = 0;
        for (int slot = 0; slot < Math.min(MAIN_INVENTORY_SLOTS, inventory.getContainerSize()); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing.isEmpty()) {
                capacity += Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize());
            } else if (ItemStack.isSameItemSameTags(existing, stack)) {
                capacity += Math.max(0, Math.min(existing.getMaxStackSize(), inventory.getMaxStackSize())
                        - existing.getCount());
            }
            if (capacity >= stack.getCount()) {
                return true;
            }
        }
        return false;
    }

    private static void addToInventory(Container inventory, ItemStack stack) {
        for (int slot = 0; slot < Math.min(MAIN_INVENTORY_SLOTS, inventory.getContainerSize())
                && !stack.isEmpty(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (!existing.isEmpty() && ItemStack.isSameItemSameTags(existing, stack)) {
                int capacity = Math.min(existing.getMaxStackSize(), inventory.getMaxStackSize()) - existing.getCount();
                int moved = Math.min(capacity, stack.getCount());
                if (moved > 0) {
                    existing.grow(moved);
                    stack.shrink(moved);
                }
            }
        }
        for (int slot = 0; slot < Math.min(MAIN_INVENTORY_SLOTS, inventory.getContainerSize())
                && !stack.isEmpty(); slot++) {
            if (inventory.getItem(slot).isEmpty()) {
                int moved = Math.min(Math.min(inventory.getMaxStackSize(), stack.getMaxStackSize()),
                        stack.getCount());
                ItemStack placed = stack.copy();
                placed.setCount(moved);
                inventory.setItem(slot, placed);
                stack.shrink(moved);
            }
        }
        if (!stack.isEmpty()) {
            throw new IllegalStateException("Shop inventory capacity changed during purchase.");
        }
        inventory.setChanged();
    }
}
