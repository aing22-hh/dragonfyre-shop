package com.dragonfyreshop;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.event.CurioAttributeModifierEvent;
import top.theillusivec4.curios.api.type.capability.ICuriosItemHandler;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class CuriosIntegration {
    private CuriosIntegration() {
    }

    public static void registerAttributeModifierHandler() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,
            CuriosIntegration::onCurioAttributeModifiers);
    }

    private static void onCurioAttributeModifiers(CurioAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (hasLegacyUpgradeModifiers(stack)) {
            ItemStack cleanStack = withoutLegacyUpgradeModifiers(stack);
            var restoredModifiers = CuriosApi.getAttributeModifiers(event.getSlotContext(),
                    event.getUuid(), cleanStack);
            event.clearModifiers();
            restoredModifiers.forEach(event::addModifier);
            return;
        }
        int rank = stack.hasTag() ? Math.max(0, stack.getTag().getInt(UpgradeService.rankTagKey())) : 0;
        if (rank == 0) {
            return;
        }
        List<UpgradeStat> stats = new ArrayList<>(UpgradeCatalog.calculateStats(
            event.getModifiers(), event.getSlotContext().identifier()));
        for (UpgradeStat stat : UpgradeCatalog.upgradeStats(stack)) {
            stats.add(new UpgradeStat(stat.attribute(), stat.value(), event.getSlotContext().identifier()));
        }
        UUID stackId = stack.hasTag() && stack.getTag().hasUUID(UpgradeService.stackIdTagKey())
                ? stack.getTag().getUUID(UpgradeService.stackIdTagKey())
                : UUID.nameUUIDFromBytes(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()
                        .getBytes(java.nio.charset.StandardCharsets.UTF_8));
        String slotId = event.getSlotContext().identifier();
        for (UpgradeStat stat : combineStats(stats, slotId)) {
            String attributeId = String.valueOf(ForgeRegistries.ATTRIBUTES.getKey(stat.attribute()));
            UUID modifierId = UUID.nameUUIDFromBytes((stackId + ":" + attributeId + ":" + slotId)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            event.addModifier(stat.attribute(), new AttributeModifier(modifierId,
                    UpgradeCatalog.UPGRADE_MODIFIER_PREFIX + "curios." + rank + "." + attributeId,
                    stat.value() * 0.50 * rank, AttributeModifier.Operation.ADDITION));
        }
    }

    public static List<CuriosEquipment> getEquipped(ServerPlayer player) {
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (inventory == null) {
            return List.of();
        }
        List<CuriosEquipment> equipment = new ArrayList<>();
        inventory.getCurios().forEach((slotId, stacksHandler) -> {
            var stacks = stacksHandler.getStacks();
            for (int index = 0; index < stacks.getSlots(); index++) {
                ItemStack stack = stacks.getStackInSlot(index);
                if (stack.isEmpty()) {
                    continue;
                }
                List<UpgradeStat> stats = stats(player, slotId, index, true, stack);
                equipment.add(new CuriosEquipment(slotId, index, stack, stats));
            }
        });
        return List.copyOf(equipment);
    }

    public static List<CuriosOption> getOptions(LivingEntity player, ItemStack stack) {
        if (stack.isEmpty()) {
            return List.of();
        }
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (inventory == null) {
            return List.of();
        }
        List<CuriosOption> options = new ArrayList<>();
        inventory.getCurios().forEach((slotId, stacksHandler) -> {
            if (stacksHandler.getSlots() == 0) {
                return;
            }
            try {
                SlotContext context = new SlotContext(slotId, player, 0, false, true);
                if (!CuriosApi.isStackValid(context, stack)) {
                    return;
                }
                List<UpgradeStat> stats = stats(player, slotId, 0, true, stack);
                options.add(new CuriosOption(slotId, stats));
            } catch (RuntimeException exception) {
                throw new IllegalStateException("Failed to inspect Curios slot '" + slotId + "'.", exception);
            }
        });
        return List.copyOf(options);
    }

    public static ItemStack getEquipped(ServerPlayer player, String slotId, int index) {
        ICuriosItemHandler inventory = CuriosApi.getCuriosInventory(player).resolve().orElse(null);
        if (inventory == null) {
            return ItemStack.EMPTY;
        }
        ICurioStacksHandler stacksHandler = inventory.getStacksHandler(slotId).orElse(null);
        if (stacksHandler == null || index < 0 || index >= stacksHandler.getStacks().getSlots()) {
            return ItemStack.EMPTY;
        }
        return stacksHandler.getStacks().getStackInSlot(index);
    }

    public static List<UpgradeStat> stats(LivingEntity player, String slotId, int index,
                                          boolean visible, ItemStack stack) {
        SlotContext context = new SlotContext(slotId, player, Math.max(0, index), false, true);
        UUID slotUuid = CuriosApi.getSlotUuid(context);
        ItemStack cleanStack = withoutLegacyUpgradeModifiers(stack);
        return UpgradeCatalog.calculateStats(
                CuriosApi.getAttributeModifiers(context, slotUuid, cleanStack), slotId);
    }

    public static ItemStack withoutLegacyUpgradeModifiers(ItemStack source) {
        ItemStack stack = source.copy();
        if (!stack.hasTag() || !stack.getTag().contains("CurioAttributeModifiers", ListTag.TAG_LIST)) {
            return stack;
        }
        CompoundTag tag = stack.getTag();
        ListTag modifiers = tag.getList("CurioAttributeModifiers", ListTag.TAG_COMPOUND);
        ListTag retained = new ListTag();
        for (int index = 0; index < modifiers.size(); index++) {
            CompoundTag modifier = modifiers.getCompound(index);
            if (!modifier.getString("Name").startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX)) {
                retained.add(modifier.copy());
            }
        }
        if (retained.isEmpty()) {
            tag.remove("CurioAttributeModifiers");
        } else {
            tag.put("CurioAttributeModifiers", retained);
        }
        return stack;
    }

    private static boolean hasLegacyUpgradeModifiers(ItemStack stack) {
        if (!stack.hasTag() || !stack.getTag().contains("CurioAttributeModifiers", ListTag.TAG_LIST)) {
            return false;
        }
        ListTag modifiers = stack.getTag().getList("CurioAttributeModifiers", ListTag.TAG_COMPOUND);
        for (int index = 0; index < modifiers.size(); index++) {
            if (modifiers.getCompound(index).getString("Name")
                    .startsWith(UpgradeCatalog.UPGRADE_MODIFIER_PREFIX)) {
                return true;
            }
        }
        return false;
    }

    private static List<UpgradeStat> combineStats(List<UpgradeStat> stats, String slotId) {
        var combined = new java.util.LinkedHashMap<String, UpgradeStat>();
        for (UpgradeStat stat : stats) {
            String attributeId = String.valueOf(ForgeRegistries.ATTRIBUTES.getKey(stat.attribute()));
            String key = attributeId + ":" + slotId;
            combined.merge(key, new UpgradeStat(stat.attribute(), stat.value(), slotId),
                    (left, right) -> new UpgradeStat(left.attribute(), left.value() + right.value(), slotId));
        }
        return List.copyOf(combined.values());
    }

    public static void addModifier(ItemStack stack, Attribute attribute, String name, UUID id,
                                   double value, AttributeModifier.Operation operation, String slotId) {
        CuriosApi.addModifier(stack, attribute, name, id, value, operation, slotId);
    }

    public static void setEquipped(ServerPlayer player, String slotId, int index, ItemStack stack) {
        CuriosApi.getCuriosInventory(player).ifPresent(inventory ->
                inventory.setEquippedCurio(slotId, index, stack));
    }
}