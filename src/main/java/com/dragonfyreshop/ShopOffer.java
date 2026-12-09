package com.dragonfyreshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record ShopOffer(ResourceLocation itemId, ItemStack item, int price, int count) {
    public ShopOffer {
        item = item.copy();
    }

    @Override
    public ItemStack item() {
        return item.copy();
    }
}
