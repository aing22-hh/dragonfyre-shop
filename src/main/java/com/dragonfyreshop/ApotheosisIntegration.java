package com.dragonfyreshop;

import dev.shadowsoffire.apotheosis.adventure.loot.LootRarity;
import dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

public final class ApotheosisIntegration {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);
    private static final ResourceLocation GEM_ID = new ResourceLocation("apotheosis", "gem");

    private ApotheosisIntegration() {
    }

    public static List<ShopOffer> createGemOffers() {
        if (!ModList.get().isLoaded("apotheosis")) {
            return List.of();
        }

        List<ShopOffer> offers = new ArrayList<>();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            ResourceLocation gemLocation = GemRegistry.INSTANCE.getKey(gem);
            for (DynamicHolder<LootRarity> rarityHolder : RarityRegistry.INSTANCE.getOrderedRarities()) {
                LootRarity rarity = rarityHolder.get();
                ResourceLocation rarityLocation = RarityRegistry.INSTANCE.getKey(rarity);
                if (gem.clamp(rarity) != rarity) {
                    continue;
                }
                ItemStack stack = GemRegistry.createGemStack(gem, rarity);
                if (!stack.isEmpty()) {
                    String offerKey = gemLocation + "|" + rarityLocation;
                    offers.add(new ShopOffer(GEM_ID, stack, ShopCatalog.GEM_PRICE, 1, offerKey));
                }
            }
        }
        LOGGER.info("Added {} Apotheosis gem offers.", offers.size());
        return List.copyOf(offers);
    }

    public static ShopOffer findGemOffer(String offerKey) {
        if (!ModList.get().isLoaded("apotheosis") || offerKey == null
                || offerKey.indexOf('|') <= 0) {
            return null;
        }

        String[] parts = offerKey.split("\\|", -1);
        if (parts.length != 2) {
            return null;
        }
        ResourceLocation gemLocation = ResourceLocation.tryParse(parts[0]);
        ResourceLocation rarityLocation = ResourceLocation.tryParse(parts[1]);
        if (gemLocation == null || rarityLocation == null) {
            return null;
        }

        DynamicHolder<Gem> gemHolder = GemRegistry.INSTANCE.holder(gemLocation);
        DynamicHolder<LootRarity> rarityHolder = RarityRegistry.INSTANCE.holder(rarityLocation);
        if (!gemHolder.isBound() || !rarityHolder.isBound()) {
            return null;
        }
        ItemStack stack = GemRegistry.createGemStack(gemHolder.get(), rarityHolder.get());
        return stack.isEmpty()
            ? null
            : new ShopOffer(GEM_ID, stack, ShopCatalog.GEM_PRICE, 1, offerKey);
    }
}
