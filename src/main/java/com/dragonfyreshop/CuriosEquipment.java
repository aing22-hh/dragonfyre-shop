package com.dragonfyreshop;

import net.minecraft.world.item.ItemStack;

import java.util.List;

public record CuriosEquipment(String slotId, int index, ItemStack stack, List<UpgradeStat> stats) {
    public CuriosEquipment {
        stack = stack.copy();
        stats = List.copyOf(stats);
    }
}