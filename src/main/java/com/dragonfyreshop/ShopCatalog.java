package com.dragonfyreshop;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.TieredItem;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraftforge.common.Tags;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

public final class ShopCatalog {
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);
    private static final int GEM_PRICE = 1500;
    private static final Path CONFIG_FILE = FMLPaths.CONFIGDIR.get().resolve("dragonfyre-shop.json");
        private static final TagKey<Item> NOT_FOR_SALE = TagKey.create(Registries.ITEM,
            new ResourceLocation(DragonfyreShop.MOD_ID, "not_for_sale"));
            private static final TagKey<Item> BOSS_DROPS = TagKey.create(Registries.ITEM,
                new ResourceLocation(DragonfyreShop.MOD_ID, "boss_drops"));
        private static volatile ShopCatalog current = new ShopCatalog("dragonfyre_coins", 200,
                5000, 1500, 100, List.of(), Set.of());

    private final String currencyObjective;
    private final int defaultPrice;
        private final int moddedEquipmentPrice;
    private final int uncraftableEquipmentPrice;
        private final int moddedOrePrice;
    private final List<ShopOffer> offers;
        private final Set<ResourceLocation> craftableItems;

        private ShopCatalog(String currencyObjective, int defaultPrice, int moddedEquipmentPrice,
                            int uncraftableEquipmentPrice, int moddedOrePrice,
                            List<ShopOffer> offers, Set<ResourceLocation> craftableItems) {
        this.currencyObjective = currencyObjective;
        this.defaultPrice = defaultPrice;
        this.moddedEquipmentPrice = moddedEquipmentPrice;
        this.uncraftableEquipmentPrice = uncraftableEquipmentPrice;
        this.moddedOrePrice = moddedOrePrice;
        this.offers = List.copyOf(offers);
        this.craftableItems = Set.copyOf(craftableItems);
    }

    public static ShopCatalog get() {
        return current;
    }

    public static ShopCatalog reload(MinecraftServer server) {
        current = load(server);
        return current;
    }

    public String currencyObjective() {
        return currencyObjective;
    }

    public int defaultPrice() {
        return defaultPrice;
    }

    public int moddedEquipmentPrice() {
        return moddedEquipmentPrice;
    }

    public int uncraftableEquipmentPrice() {
        return uncraftableEquipmentPrice;
    }

    public int moddedOrePrice() {
        return moddedOrePrice;
    }

    public List<ShopOffer> offers() {
        return offers;
    }

    public ShopOffer find(ResourceLocation itemId) {
        return find(itemId, false);
    }

    public ShopOffer find(ResourceLocation itemId, boolean curioEquipment) {
        Item item = BuiltInRegistries.ITEM.get(itemId);
        if (item == Items.AIR) {
            return null;
        }
        ItemStack stack = new ItemStack(item);
        if (!isSaleable(itemId, stack, craftableItems)) {
            return null;
        }

        return offers.stream()
                .filter(offer -> offer.itemId().equals(itemId))
                .findFirst()
                .orElseGet(() -> new ShopOffer(itemId, stack,
                        priceFor(itemId, stack, curioEquipment), 1));
    }

    public int priceFor(ResourceLocation itemId, ItemStack stack) {
        return priceFor(itemId, stack, false);
    }

    public int priceFor(ResourceLocation itemId, ItemStack stack, boolean curioEquipment) {
        return priceFor(itemId, stack, craftableItems.contains(itemId),
            defaultPrice, moddedEquipmentPrice, uncraftableEquipmentPrice, moddedOrePrice, curioEquipment);
    }

    public static int priceFor(ResourceLocation itemId, ItemStack stack, boolean craftable,
                               int defaultPrice, int moddedEquipmentPrice, int uncraftableEquipmentPrice,
                               int moddedOrePrice, boolean curioEquipment) {
        boolean modded = !"minecraft".equals(itemId.getNamespace());
        boolean bossDrop = stack.is(BOSS_DROPS);
        if (isGem(itemId)) {
            return GEM_PRICE;
        }
        if (modded && isRequestedModdedEquipment(stack)) {
            return moddedEquipmentPrice;
        }
        boolean equipment = modded && (curioEquipment || isModdedEquipment(stack));
        if (equipment && (bossDrop || !craftable)) {
            return uncraftableEquipmentPrice;
        }
        if (modded && isOre(stack)) {
            return bossDrop || !craftable ? defaultPrice : moddedOrePrice;
        }
        if (bossDrop || (modded && !craftable)) {
            return defaultPrice;
        }
        if (equipment) {
            return moddedEquipmentPrice;
        }
        return defaultPrice;
    }

    public static boolean isSaleable(ResourceLocation itemId, ItemStack stack,
                                     Set<ResourceLocation> craftableItems) {
        if (stack.isEmpty() || stack.is(NOT_FOR_SALE)) {
            return false;
        }
        return true;
    }

    private static boolean isOre(ItemStack stack) {
        return stack.is(Tags.Items.ORES) || stack.is(Tags.Items.RAW_MATERIALS)
                || stack.is(Tags.Items.STORAGE_BLOCKS);
    }

    private static boolean isGem(ResourceLocation itemId) {
        return itemId.getPath().toLowerCase(java.util.Locale.ROOT).contains("gem");
    }

    private static boolean isRequestedModdedEquipment(ItemStack stack) {
        Item item = stack.getItem();
        return item instanceof ArmorItem || item instanceof SwordItem
            || item instanceof ShieldItem || item instanceof BowItem;
    }

    private static boolean isModdedEquipment(ItemStack stack) {
        Item item = stack.getItem();
        return stack.is(Tags.Items.TOOLS) || stack.is(Tags.Items.ARMORS)
            || UpgradeCatalog.classify(stack) != null || item instanceof DiggerItem
                || item instanceof TieredItem || item instanceof ProjectileWeaponItem
                || item instanceof ShieldItem || item instanceof TridentItem;
    }

    private static ShopCatalog load(MinecraftServer server) {
        try {
            if (Files.notExists(CONFIG_FILE)) {
                writeDefaultConfig();
            }
            try (var reader = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                String objective = root.has("currencyObjective")
                        ? root.get("currencyObjective").getAsString()
                        : "dragonfyre_coins";
                if (objective.isBlank() || objective.length() > 16) {
                    throw new IllegalArgumentException("'currencyObjective' must be 1-16 characters.");
                }
                int schemaVersion = root.has("schemaVersion") ? root.get("schemaVersion").getAsInt() : 0;
                int defaultPrice = root.has("defaultPrice") ? root.get("defaultPrice").getAsInt() : 200;
                int moddedEquipmentPrice = root.has("moddedEquipmentPrice")
                        ? root.get("moddedEquipmentPrice").getAsInt() : 5000;
                int uncraftableEquipmentPrice = root.has("uncraftableEquipmentPrice")
                    ? root.get("uncraftableEquipmentPrice").getAsInt() : 1500;
                int moddedOrePrice = root.has("moddedOrePrice") ? root.get("moddedOrePrice").getAsInt() : 100;
                if (schemaVersion == 0 && defaultPrice == 10) {
                    LOGGER.info("Migrating the legacy default shop price from 10 to 200 Coins.");
                    defaultPrice = 200;
                }
                if (defaultPrice < 0 || moddedEquipmentPrice < 0
                    || uncraftableEquipmentPrice < 0 || moddedOrePrice < 0) {
                    throw new IllegalArgumentException("Shop prices must not be negative.");
                }

                JsonArray entries = root.getAsJsonArray("offers");
                List<ShopOffer> offers = new ArrayList<>();
                Set<ResourceLocation> seenItems = new HashSet<>();
                if (entries != null) {
                    for (int i = 0; i < entries.size(); i++) {
                        JsonObject entry = entries.get(i).getAsJsonObject();
                        ResourceLocation id = ResourceLocation.tryParse(entry.get("item").getAsString());
                        int price = entry.get("price").getAsInt();
                        int count = entry.has("count") ? entry.get("count").getAsInt() : 1;
                        if (id == null || price < 0 || count < 1 || count > 64) {
                            LOGGER.warn("Ignoring invalid shop offer at index {} in {}", i, CONFIG_FILE);
                            continue;
                        }
                        if (price > Integer.MAX_VALUE / count) {
                            LOGGER.warn("Ignoring shop offer {}: total price exceeds scoreboard limits.", id);
                            continue;
                        }
                        if (!seenItems.add(id)) {
                            LOGGER.warn("Ignoring duplicate shop offer for {}.", id);
                            continue;
                        }

                        Item item = BuiltInRegistries.ITEM.get(id);
                        if (item == Items.AIR) {
                            LOGGER.warn("Ignoring shop offer for unknown item {}.", id);
                            continue;
                        }
                        offers.add(new ShopOffer(id, new ItemStack(item), price, count));
                    }
                }
                Set<ResourceLocation> craftableItems = server.getRecipeManager().getRecipes().stream()
                    .map(recipe -> recipe.getResultItem(server.registryAccess()))
                    .filter(stack -> !stack.isEmpty())
                    .map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()))
                    .collect(Collectors.toUnmodifiableSet());
                return new ShopCatalog(objective, defaultPrice, moddedEquipmentPrice,
                    uncraftableEquipmentPrice, moddedOrePrice, offers, craftableItems);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Unable to load shop catalog from {}.", CONFIG_FILE, exception);
            throw new IllegalStateException("Dragonfyre Shop could not load its catalog.", exception);
        }
    }

    private static void writeDefaultConfig() throws IOException {
        Files.createDirectories(CONFIG_FILE.getParent());
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", 1);
        root.addProperty("currencyObjective", "dragonfyre_coins");
        root.addProperty("defaultPrice", 200);
        root.addProperty("moddedEquipmentPrice", 5000);
        root.addProperty("uncraftableEquipmentPrice", 1500);
        root.addProperty("moddedOrePrice", 100);
        JsonArray offers = new JsonArray();
        root.add("offers", offers);

        try (BufferedWriter writer = Files.newBufferedWriter(CONFIG_FILE, StandardCharsets.UTF_8)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
        }
        LOGGER.info("Created default shop catalog at {}.", CONFIG_FILE);
    }

}
