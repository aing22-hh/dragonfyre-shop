package com.dragonfyreshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public record UpgradeMaterial(ResourceLocation itemId, ItemStack item, int count) {
    public UpgradeMaterial {
        item = item.copy();
    }
}