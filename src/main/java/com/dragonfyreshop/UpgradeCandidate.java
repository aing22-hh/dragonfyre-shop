package com.dragonfyreshop;

import net.minecraft.world.item.ItemStack;

import java.util.List;

public record UpgradeCandidate(int slot, String curiosSlot, int curiosIndex, ItemStack stack,
                               String type, int rank, int maxRank, int coinCost,
                               List<UpgradeMaterial> materials, List<UpgradeStat> stats) {
    public UpgradeCandidate {
        stack = stack.copy();
        materials = List.copyOf(materials);
        stats = List.copyOf(stats);
    }
}