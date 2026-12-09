package com.dragonfyreshop;

import net.minecraft.world.entity.ai.attributes.Attribute;

public record UpgradeStat(Attribute attribute, double value, String slot) {
}