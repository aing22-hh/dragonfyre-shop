package com.dragonfyreshop;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class UpgradeCatalog {
    public static final String WEAPON = "weapon";
    public static final String ARMOR = "armor";
    public static final String RELIC = "relic";
    public static final String UPGRADE_MODIFIER_PREFIX = DragonfyreShop.MOD_ID + ".upgrade.";
    private static final Logger LOGGER = LoggerFactory.getLogger(DragonfyreShop.MOD_ID);
    private static final Path CONFIG_FILE = FMLPaths.CONFIGDIR.get().resolve("dragonfyre-upgrades.json");
    private static final TagKey<Item> RELICS = TagKey.create(net.minecraft.core.registries.Registries.ITEM,
            new ResourceLocation(DragonfyreShop.MOD_ID, "relics"));
    private static volatile UpgradeCatalog current = new UpgradeCatalog(100, 10,
            defaultMaterials());

    private final int maxRank;
    private final int coinCost;
    private final Map<String, List<UpgradeMaterial>> materials;

    private UpgradeCatalog(int maxRank, int coinCost, Map<String, List<UpgradeMaterial>> materials) {
        this.maxRank = maxRank;
        this.coinCost = coinCost;
        this.materials = Map.copyOf(materials);
    }

    public static UpgradeCatalog get() {
        return current;
    }

    public static UpgradeCatalog reload() {
        current = load();
        return current;
    }

    public int maxRank() {
        return maxRank;
    }

    public int coinCost() {
        return coinCost;
    }

    public List<UpgradeMaterial> materials(String type) {
        return materials.get(type);
    }

    public static String classify(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (stack.is(RELICS)) {
            return RELIC;
        }
        if (stack.getItem() instanceof ArmorItem) {
            return ARMOR;
        }
        if (stack.getAttributeModifiers(EquipmentSlot.MAINHAND)
                .containsKey(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) {
            return WEAPON;
        }
        if (!upgradeStats(stack).isEmpty()) {
            return RELIC;
        }
        return null;
    }

    public static List<UpgradeStat> upgradeStats(ItemStack stack) {
        List<UpgradeStat> stats = new ArrayList<>();
        ItemStack baseStack = UpgradeAttributeEvents.withoutLegacyModifiers(stack);
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            stats.addAll(calculateStats(baseStack.getAttributeModifiers(slot), slot.getName()));
        }
        return List.copyOf(stats);
    }

    public static List<UpgradeStat> calculateStats(
            com.google.common.collect.Multimap<Attribute, AttributeModifier> modifiers, String slot) {
        List<UpgradeStat> stats = new ArrayList<>();
        Map<Attribute, List<AttributeModifier>> modifiersByAttribute = new LinkedHashMap<>();
        modifiers.forEach((attribute, modifier) -> {
            if (!modifier.getName().startsWith(UPGRADE_MODIFIER_PREFIX)
                    && ForgeRegistries.ATTRIBUTES.getKey(attribute) != null) {
                modifiersByAttribute.computeIfAbsent(attribute, ignored -> new ArrayList<>()).add(modifier);
            }
        });
        modifiersByAttribute.forEach((attribute, attributeModifiers) -> {
            double value = attribute.getDefaultValue();
            for (AttributeModifier modifier : attributeModifiers) {
                if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                    value += modifier.getAmount();
                }
            }
            double afterAddition = value;
            double multiplyBase = attributeModifiers.stream()
                    .filter(modifier -> modifier.getOperation() == AttributeModifier.Operation.MULTIPLY_BASE)
                    .mapToDouble(AttributeModifier::getAmount)
                    .sum();
            value += afterAddition * multiplyBase;
            for (AttributeModifier modifier : attributeModifiers) {
                if (modifier.getOperation() == AttributeModifier.Operation.MULTIPLY_TOTAL) {
                    value *= 1.0 + modifier.getAmount();
                }
            }
            double itemContribution = value - attribute.getDefaultValue();
            if (itemContribution <= 0 && value > 0) {
                itemContribution = value;
            }
            if (attribute.getDefaultValue() == 0 && itemContribution <= 0) {
                itemContribution = attributeModifiers.stream()
                        .mapToDouble(AttributeModifier::getAmount)
                        .filter(amount -> amount > 0)
                        .sum();
            }
            if (Double.isFinite(itemContribution) && itemContribution > 0) {
                stats.add(new UpgradeStat(attribute, itemContribution, slot));
            }
        });
        return List.copyOf(stats);
    }

    private static UpgradeCatalog load() {
        try {
            if (Files.notExists(CONFIG_FILE)) {
                writeDefaultConfig();
            }
            try (var reader = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
                JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                int maxRank = root.has("maxRank") ? root.get("maxRank").getAsInt() : 100;
                int coinCost = root.has("coinCost") ? root.get("coinCost").getAsInt()
                    : root.has("coinCostPerRank") ? root.get("coinCostPerRank").getAsInt() : 10;
                if (maxRank < 1 || maxRank > 100 || coinCost < 0) {
                    throw new IllegalArgumentException("maxRank must be 1-100 and coinCost non-negative.");
                }

                Map<String, List<UpgradeMaterial>> materials = defaultMaterials();
                JsonObject configuredMaterials = root.getAsJsonObject("materials");
                if (configuredMaterials != null) {
                    for (String type : List.of(WEAPON, ARMOR, RELIC)) {
                        if (!configuredMaterials.has(type)) {
                            continue;
                        }
                        JsonArray entries = configuredMaterials.getAsJsonArray(type);
                        List<UpgradeMaterial> parsed = parseMaterials(entries, type);
                        if (parsed.isEmpty()) {
                            throw new IllegalArgumentException("materials." + type + " must not be empty.");
                        }
                        materials.put(type, List.copyOf(parsed));
                    }
                }
                return new UpgradeCatalog(maxRank, coinCost, materials);
            }
        } catch (IOException | RuntimeException exception) {
            LOGGER.error("Unable to load upgrade catalog from {}.", CONFIG_FILE, exception);
            throw new IllegalStateException("Dragonfyre Shop could not load its upgrade catalog.", exception);
        }
    }

    private static List<UpgradeMaterial> parseMaterials(JsonArray entries, String type) {
        if (entries.size() > 4) {
            throw new IllegalArgumentException("materials." + type + " supports at most 4 entries.");
        }
        List<UpgradeMaterial> parsed = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            JsonObject entry = entries.get(index).getAsJsonObject();
            ResourceLocation id = ResourceLocation.tryParse(entry.get("item").getAsString());
            int count = entry.get("count").getAsInt();
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            if (item == Items.AIR || count < 1 || count > 64) {
                throw new IllegalArgumentException("Invalid material at materials." + type + "[" + index + "].");
            }
            parsed.add(new UpgradeMaterial(id, new ItemStack(item), count));
        }
        return parsed;
    }

    private static Map<String, List<UpgradeMaterial>> defaultMaterials() {
        Map<String, List<UpgradeMaterial>> defaults = new LinkedHashMap<>();
        for (String type : List.of(WEAPON, ARMOR, RELIC)) {
            defaults.put(type, List.of(new UpgradeMaterial(new ResourceLocation("minecraft", "iron_ingot"),
                    new ItemStack(Items.IRON_INGOT), 10)));
        }
        return defaults;
    }

    private static void writeDefaultConfig() throws IOException {
        Files.createDirectories(CONFIG_FILE.getParent());
        JsonObject root = new JsonObject();
        root.addProperty("maxRank", 100);
        root.addProperty("coinCost", 10);
        JsonObject allMaterials = new JsonObject();
        for (String type : List.of(WEAPON, ARMOR, RELIC)) {
            JsonArray entries = new JsonArray();
            JsonObject iron = new JsonObject();
            iron.addProperty("item", "minecraft:iron_ingot");
            iron.addProperty("count", 10);
            entries.add(iron);
            allMaterials.add(type, entries);
        }
        root.add("materials", allMaterials);
        try (BufferedWriter writer = Files.newBufferedWriter(CONFIG_FILE, StandardCharsets.UTF_8)) {
            new GsonBuilder().setPrettyPrinting().create().toJson(root, writer);
        }
        LOGGER.info("Created default upgrade catalog at {}.", CONFIG_FILE);
    }
}