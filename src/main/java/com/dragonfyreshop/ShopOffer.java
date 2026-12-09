package com.dragonfyreshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record ShopOffer(ResourceLocation itemId, ItemStack item, int price, int count, String offerKey) {
    public ShopOffer {
        item = item.copy();
        offerKey = offerKey == null || offerKey.isBlank() ? itemId.toString() : offerKey;
    }

    public ShopOffer(ResourceLocation itemId, ItemStack item, int price, int count) {
        this(itemId, item, price, count, itemId.toString());
    }

    @Override
    public ItemStack item() {
        return item.copy();
    }
}
