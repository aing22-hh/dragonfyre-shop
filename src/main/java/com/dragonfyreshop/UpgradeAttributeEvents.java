package com.dragonfyreshop;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

public final class UpgradeAttributeEvents {
    private static final String ATTRIBUTE_MODIFIERS_TAG = "AttributeModifiers";

    private UpgradeAttributeEvents() {
    }

    public static void register() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,
            UpgradeAttributeEvents::onItemAttributeModifiers);
    }

    private static void onItemAttributeModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        boolean hasLegacyBonuses = hasLegacyBonuses(event.getOriginalModifiers());
        if (hasLegacyBonuses) {
            restoreBaseModifiers(event);
        }

        int rank = stack.hasTag() ? Math.max(0, stack.getTag().getInt(UpgradeService.rankTagKey())) : 0;
        if (rank == 0) {
            return;
        }

        var stats = UpgradeCatalog.calculateStats(event.getModifiers(), event.getSlotType().getName());
        if (stats.isEmpty()) {
            return;
        }
        UUID stackId = stack.hasTag() && stack.getTag().hasUUID(UpgradeService.stackIdTagKey())
                ? stack.getTag().getUUID(UpgradeService.stackIdTagKey())
                : UUID.nameUUIDFromBytes(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                        .getBytes(StandardCharsets.UTF_8));
        for (UpgradeStat stat : stats) {
            ResourceLocation attributeId = ForgeRegistries.ATTRIBUTES.getKey(stat.attribute());
            if (attributeId == null) {
                continue;
            }
            UUID modifierId = UUID.nameUUIDFromBytes((stackId + ":" + attributeId + ":"
                    + event.getSlotType().getName()).getBytes(StandardCharsets.UTF_8));
            event.addModifier(stat.attribute(), new AttributeModifier(modifierId,
                    UpgradeCatalog.UPGRADE_MODIFIER_PREFIX + "item." + rank + "." + attributeId,
                    stat.value() * 0.50 * rank, AttributeModifier.Operation.ADDITION));
        }
    }

    private static boolean hasLegacyBonuses(
            com.google.common.collect.Multimap<net.minecraft.world.entity.ai.attributes.Attribute,
                    AttributeModifier> modifiers) {
        return modifiers.values().stream()
                .anyMatch(modifier -> modifier.getName().startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX));
    }

    private static void restoreBaseModifiers(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        boolean hasNonBlackSmithModifiers = event.getOriginalModifiers().values().stream()
                .anyMatch(modifier -> !modifier.getName().startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX));
        event.clearModifiers();
        if (!stack.hasTag() || !stack.getTag().contains(ATTRIBUTE_MODIFIERS_TAG, Tag.TAG_LIST)) {
            return;
        }

        ListTag storedModifiers = stack.getTag().getList(ATTRIBUTE_MODIFIERS_TAG, Tag.TAG_COMPOUND);
        for (int index = 0; index < storedModifiers.size(); index++) {
            CompoundTag stored = storedModifiers.getCompound(index);
            if (!stored.getString("Name").startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX)) {
                if (!stored.hasUUID("UUID")) {
                    continue;
                }
                AttributeModifier modifier = new AttributeModifier(stored.getUUID("UUID"),
                        stored.getString("Name"), stored.getDouble("Amount"),
                        AttributeModifier.Operation.fromValue(stored.getInt("Operation")));
                ResourceLocation attributeId = ResourceLocation.tryParse(stored.getString("AttributeName"));
                var attribute = attributeId == null ? null : ForgeRegistries.ATTRIBUTES.getValue(attributeId);
                if (attribute != null) {
                    event.addModifier(attribute, modifier);
                }
            }
        }
        if (!hasNonBlackSmithModifiers) {
            stack.getItem().getDefaultAttributeModifiers(event.getSlotType()).forEach(event::addModifier);
        }
    }

    public static ItemStack withoutLegacyModifiers(ItemStack source) {
        ItemStack stack = source.copy();
        if (!stack.hasTag() || !stack.getTag().contains(ATTRIBUTE_MODIFIERS_TAG, Tag.TAG_LIST)) {
            return stack;
        }
        CompoundTag tag = stack.getTag();
        ListTag modifiers = tag.getList(ATTRIBUTE_MODIFIERS_TAG, Tag.TAG_COMPOUND);
        ListTag retained = new ListTag();
        for (int index = 0; index < modifiers.size(); index++) {
            CompoundTag modifier = modifiers.getCompound(index);
            if (!modifier.getString("Name").startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX)) {
                retained.add(modifier.copy());
            }
        }
        if (retained.isEmpty()) {
            tag.remove(ATTRIBUTE_MODIFIERS_TAG);
        } else {
            tag.put(ATTRIBUTE_MODIFIERS_TAG, retained);
        }
        return stack;
    }
}