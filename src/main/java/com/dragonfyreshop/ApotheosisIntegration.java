package com.dragonfyreshop;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class ApotheosisIntegration {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);
    private static final String GEM_REGISTRY_CLASS =
        "dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry";
    private static final String RARITY_REGISTRY_CLASS =
        "dev.shadowsoffire.apotheosis.adventure.loot.RarityRegistry";
    private static final ResourceLocation GEM_ID = new ResourceLocation("apotheosis", "gem");

    private ApotheosisIntegration() {
    }

    public static List<ShopOffer> createGemOffers() {
        if (!ModList.get().isLoaded("apotheosis")) {
            return List.of();
        }

        try {
            Class<?> gemRegistryClass = Class.forName(GEM_REGISTRY_CLASS);
            Object gemRegistry = gemRegistryClass.getField("INSTANCE").get(null);
            Collection<?> gems = (Collection<?>) gemRegistryClass.getMethod("getValues").invoke(gemRegistry);

            Class<?> rarityRegistryClass = Class.forName(RARITY_REGISTRY_CLASS);
            Object rarityRegistry = rarityRegistryClass.getField("INSTANCE").get(null);
            Collection<?> rarities = (Collection<?>) rarityRegistryClass
                .getMethod("getOrderedRarities").invoke(rarityRegistry);

            Method gemId = gemRegistryClass.getMethod("getKey", Object.class);
            Method rarityId = rarityRegistryClass.getMethod("getKey", Object.class);
            Method clamp = gemRegistryClass.getClassLoader().loadClass(
                "dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem")
                .getMethod("clamp", rarityRegistryClass.getClassLoader().loadClass(
                    "dev.shadowsoffire.apotheosis.adventure.loot.LootRarity"));
            Method holderGet = Class.forName("dev.shadowsoffire.placebo.reload.DynamicHolder")
                .getMethod("get");
            Method createGemStack = gemRegistryClass.getMethod(
                "createGemStack",
                gemRegistryClass.getClassLoader().loadClass(
                    "dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem"),
                rarityRegistryClass.getClassLoader().loadClass(
                    "dev.shadowsoffire.apotheosis.adventure.loot.LootRarity"));

            List<ShopOffer> offers = new ArrayList<>();
            for (Object gem : gems) {
                ResourceLocation gemLocation = (ResourceLocation) gemId.invoke(gemRegistry, gem);
                for (Object rarityHolder : rarities) {
                    Object rarity = holderGet.invoke(rarityHolder);
                    ResourceLocation rarityLocation = (ResourceLocation) rarityId.invoke(rarityRegistry, rarity);
                    if (clamp.invoke(gem, rarity) != rarity) {
                        continue;
                    }
                    ItemStack stack = (ItemStack) createGemStack.invoke(null, gem, rarity);
                    if (!stack.isEmpty()) {
                        String offerKey = gemLocation + "|" + rarityLocation;
                        offers.add(new ShopOffer(GEM_ID, stack, ShopCatalog.GEM_PRICE, 1, offerKey));
                    }
                }
            }
            return List.copyOf(offers);
        }
        catch (ReflectiveOperationException exception) {
            LOGGER.error("Unable to enumerate Apotheosis gems; the shop will open without them.", exception);
            return List.of();
        }
    }

    public static ShopOffer findGemOffer(String offerKey) {
        if (!ModList.get().isLoaded("apotheosis") || offerKey == null
                || offerKey.indexOf('|') <= 0) {
            return null;
        }

        try {
            String[] parts = offerKey.split("\\|", -1);
            if (parts.length != 2) {
                return null;
            }
            ResourceLocation gemLocation = ResourceLocation.tryParse(parts[0]);
            ResourceLocation rarityLocation = ResourceLocation.tryParse(parts[1]);
            if (gemLocation == null || rarityLocation == null) {
                return null;
            }

            Class<?> gemRegistryClass = Class.forName(GEM_REGISTRY_CLASS);
            Object gemRegistry = gemRegistryClass.getField("INSTANCE").get(null);
            Method gemHolder = gemRegistryClass.getMethod("holder", ResourceLocation.class);
            Object gem = gemRegistryClass.getClassLoader().loadClass(
                "dev.shadowsoffire.placebo.reload.DynamicHolder").getMethod("get")
                .invoke(gemHolder.invoke(gemRegistry, gemLocation));

            Class<?> rarityRegistryClass = Class.forName(RARITY_REGISTRY_CLASS);
            Object rarityRegistry = rarityRegistryClass.getField("INSTANCE").get(null);
            Method rarityHolder = rarityRegistryClass.getMethod("holder", ResourceLocation.class);
            Object rarity = rarityRegistryClass.getClassLoader().loadClass(
                "dev.shadowsoffire.placebo.reload.DynamicHolder").getMethod("get")
                .invoke(rarityHolder.invoke(rarityRegistry, rarityLocation));

            Method createGemStack = gemRegistryClass.getMethod(
                "createGemStack",
                gemRegistryClass.getClassLoader().loadClass(
                    "dev.shadowsoffire.apotheosis.adventure.socket.gem.Gem"),
                rarityRegistryClass.getClassLoader().loadClass(
                    "dev.shadowsoffire.apotheosis.adventure.loot.LootRarity"));
            ItemStack stack = (ItemStack) createGemStack.invoke(null, gem, rarity);
            return stack.isEmpty()
                ? null
                : new ShopOffer(GEM_ID, stack, ShopCatalog.GEM_PRICE, 1, offerKey);
        }
        catch (ReflectiveOperationException exception) {
            LOGGER.error("Unable to create selected Apotheosis gem {}.", offerKey, exception);
            return null;
        }
    }
}
