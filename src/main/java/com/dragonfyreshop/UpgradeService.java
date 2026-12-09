package com.dragonfyreshop;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class UpgradeService {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);
    private static final String RANK_TAG = DragonfyreShop.MOD_ID + ":upgrade_rank";
    private static final String STACK_ID_TAG = DragonfyreShop.MOD_ID + ":upgrade_id";
    private static final int MAIN_INVENTORY_SLOTS = 36;

    private UpgradeService() {
    }

    public static String rankTagKey() {
        return RANK_TAG;
    }

    public static String stackIdTagKey() {
        return STACK_ID_TAG;
    }

    public static int open(ServerPlayer player) {
        UpgradeCatalog catalog = UpgradeCatalog.get();
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Objective objective = scoreboard.getObjective(ShopCatalog.get().currencyObjective());
        if (objective == null) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.missing_objective",
                    ShopCatalog.get().currencyObjective()));
        }
        int balance = objective == null ? 0
            : scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective).getScore();
        List<UpgradeCandidate> candidates = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            String type = UpgradeCatalog.classify(stack);
            List<CuriosOption> curiosOptions = List.of();
            if (ModList.get().isLoaded("curios")) {
                try {
                    curiosOptions = CuriosIntegration.getOptions(player, stack);
                } catch (RuntimeException exception) {
                    LOGGER.warn("Could not inspect Curios-compatible items in {}'s inventory.",
                            player.getScoreboardName(), exception);
                }
            }
            if (type != null && !(UpgradeCatalog.RELIC.equals(type) && !curiosOptions.isEmpty())) {
                int rank = rank(stack);
                List<UpgradeStat> stats = UpgradeCatalog.upgradeStats(stack);
                candidates.add(new UpgradeCandidate(slot, null, -1, stack, type, rank, catalog.maxRank(),
                    rank < catalog.maxRank() ? catalog.coinCost() : 0,
                    rank < catalog.maxRank() ? catalog.materials(type) : List.of(), stats));
            }
            for (CuriosOption option : curiosOptions) {
                int curiosRank = rank(stack);
                candidates.add(new UpgradeCandidate(slot, option.slotId(), -1, stack,
                        UpgradeCatalog.RELIC, curiosRank, catalog.maxRank(),
                        curiosRank < catalog.maxRank() ? catalog.coinCost() : 0,
                        curiosRank < catalog.maxRank() ? catalog.materials(UpgradeCatalog.RELIC) : List.of(),
                        option.stats()));
            }
        }
        if (ModList.get().isLoaded("curios")) {
            try {
                for (CuriosEquipment equipped : CuriosIntegration.getEquipped(player)) {
                    ItemStack stack = equipped.stack();
                    int rank = rank(stack);
                    candidates.add(new UpgradeCandidate(-1, equipped.slotId(), equipped.index(), stack,
                            UpgradeCatalog.RELIC, rank, catalog.maxRank(),
                            rank < catalog.maxRank() ? catalog.coinCost() : 0,
                            rank < catalog.maxRank() ? catalog.materials(UpgradeCatalog.RELIC) : List.of(),
                            equipped.stats()));
                }
            } catch (RuntimeException exception) {
                LOGGER.warn("Could not inspect equipped Curios for {}.", player.getScoreboardName(), exception);
            }
        }
        try {
            ShopNetwork.sendUpgradeOpen(player, new UpgradeOpenPacket(balance, candidates));
        } catch (RuntimeException exception) {
            LOGGER.error("Could not send smithy data to {}.", player.getScoreboardName(), exception);
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_open_failed"));
            return 0;
        }
        return 1;
    }

    public static void upgrade(ServerPlayer player, int slot, String curiosSlot, int curiosIndex) {
        try {
            completeUpgrade(player, slot, curiosSlot, curiosIndex);
        } finally {
            ShopNetwork.syncBalance(player);
        }
    }

    private static void completeUpgrade(ServerPlayer player, int slot, String curiosSlot, int curiosIndex) {
        if (curiosSlot == null && (slot < 0 || slot >= player.getInventory().getContainerSize())) {
            return;
        }
        boolean curiosEquipped = curiosSlot != null && curiosIndex >= 0;
        if (curiosSlot != null && (!ModList.get().isLoaded("curios") || curiosIndex < -1
            || (curiosEquipped && slot != -1))) {
            return;
        }
        if (!curiosEquipped && (slot < 0 || slot >= player.getInventory().getContainerSize())) {
            return;
        }
        ItemStack stack = !curiosEquipped ? player.getInventory().getItem(slot)
                : CuriosIntegration.getEquipped(player, curiosSlot, curiosIndex);
        String type = curiosSlot == null ? UpgradeCatalog.classify(stack) : UpgradeCatalog.RELIC;
        if (type == null || stack.getCount() != 1) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_invalid_item"));
            return;
        }

        UpgradeCatalog catalog = UpgradeCatalog.get();
        List<UpgradeStat> stats = curiosSlot == null ? UpgradeCatalog.upgradeStats(stack)
            : CuriosIntegration.stats(player, curiosSlot, curiosIndex, true, stack);
        if (stats.isEmpty()) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_no_supported_stats"));
            return;
        }
        int currentRank = rank(stack);
        if (currentRank >= catalog.maxRank()) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_max_rank"));
            return;
        }
        int nextRank = currentRank + 1;
        List<UpgradeMaterial> materials = catalog.materials(type);
        Map<ResourceLocation, Integer> required = requiredMaterials(materials);
        if (!hasMaterials(player, curiosEquipped ? -1 : slot, required)) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_missing_materials"));
            return;
        }

        String objectiveName = ShopCatalog.get().currencyObjective();
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Objective objective = scoreboard.getObjective(objectiveName);
        if (objective == null) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.missing_objective", objectiveName));
            return;
        }
        Score score = scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective);
        int cost = catalog.coinCost();
        if (score.getScore() < cost) {
            player.sendSystemMessage(Component.translatable("message.dragonfyreshop.insufficient_funds",
                    cost, score.getScore()));
            return;
        }

        consumeMaterials(player, slot, required);
        score.setScore(score.getScore() - cost);
        ItemStack upgradedStack = curiosSlot == null ? UpgradeAttributeEvents.withoutLegacyModifiers(stack)
            : CuriosIntegration.withoutLegacyUpgradeModifiers(stack);
        applyBonus(upgradedStack);
        upgradedStack.getOrCreateTag().putInt(RANK_TAG, nextRank);
        if (!curiosEquipped) {
            player.getInventory().setItem(slot, upgradedStack);
        } else {
            CuriosIntegration.setEquipped(player, curiosSlot, curiosIndex, upgradedStack);
        }
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(Component.translatable("message.dragonfyreshop.upgrade_success",
            upgradedStack.getHoverName(), nextRank));
        open(player);
    }

    private static int rank(ItemStack stack) {
        return stack.hasTag() ? Math.max(0, stack.getTag().getInt(RANK_TAG)) : 0;
    }

    private static Map<ResourceLocation, Integer> requiredMaterials(List<UpgradeMaterial> materials) {
        Map<ResourceLocation, Integer> required = new HashMap<>();
        for (UpgradeMaterial material : materials) {
            required.merge(material.itemId(), material.count(), Math::addExact);
        }
        return required;
    }

    private static boolean hasMaterials(ServerPlayer player, int targetSlot,
                                         Map<ResourceLocation, Integer> required) {
        Map<ResourceLocation, Integer> available = new HashMap<>();
        for (int slot = 0; slot < MAIN_INVENTORY_SLOTS; slot++) {
            if (slot == targetSlot) {
                continue;
            }
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) {
                available.merge(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()),
                        stack.getCount(), Integer::sum);
            }
        }
        return required.entrySet().stream()
                .allMatch(entry -> available.getOrDefault(entry.getKey(), 0) >= entry.getValue());
    }

    private static void consumeMaterials(ServerPlayer player, int targetSlot,
                                         Map<ResourceLocation, Integer> required) {
        for (Map.Entry<ResourceLocation, Integer> entry : required.entrySet()) {
            int remaining = entry.getValue();
            for (int slot = 0; slot < MAIN_INVENTORY_SLOTS && remaining > 0; slot++) {
                if (slot == targetSlot) {
                    continue;
                }
                ItemStack stack = player.getInventory().getItem(slot);
                if (stack.isEmpty() || !entry.getKey().equals(
                        net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()))) {
                    continue;
                }
                int consumed = Math.min(remaining, stack.getCount());
                stack.shrink(consumed);
                remaining -= consumed;
            }
        }
    }

    private static void applyBonus(ItemStack stack) {
        var tag = stack.getOrCreateTag();
        if (!tag.hasUUID(STACK_ID_TAG)) {
            tag.putUUID(STACK_ID_TAG, UUID.randomUUID());
        }
    }
}