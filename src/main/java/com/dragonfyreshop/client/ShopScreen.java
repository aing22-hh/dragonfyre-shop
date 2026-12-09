package com.dragonfyreshop.client;

import com.dragonfyreshop.ShopNetwork;
import com.dragonfyreshop.ShopCatalog;
import com.dragonfyreshop.ShopOffer;
import com.dragonfyreshop.CuriosIntegration;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;

public final class ShopScreen extends Screen {
    private static final int MAX_COLUMNS = 10;
    private static final int DISCOVERY_BATCH_SIZE = 32;
    private static final CompletableFuture<List<DiscoveredItem>> DISCOVERED_ITEMS =
            CompletableFuture.supplyAsync(ShopScreen::discoverItems);

    private final List<ShopOffer> allOffers = new ArrayList<>();
    private final List<String> categories = new ArrayList<>();
    private final List<ShopOffer> visibleOffers = new ArrayList<>();
    private final Map<String, String> searchableTerms = new HashMap<>();
    private final Map<String, ShopOffer> priceOverrides = new HashMap<>();
    private final int defaultPrice;
    private final int moddedEquipmentPrice;
    private final int uncraftableEquipmentPrice;
    private final int moddedOrePrice;
    private final TreeSet<String> discoveredNamespaces = new TreeSet<>();
    private Set<ResourceLocation> craftableItems = Set.of();

    private String selectedCategory = "all";
    private String search = "";
    private Iterator<DiscoveredItem> itemIterator;
    private boolean offersLoaded;
    private int balance;
    private int itemScroll;
    private int categoryScroll;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int sidebarWidth;
    private int cellWidth;
    private int cellHeight;
    private int categoryRowHeight;
    private int gridX;
    private int gridY;
    private int columns;
    private int rows;
    private EditBox searchBox;

    public ShopScreen(int defaultPrice, int moddedEquipmentPrice, int uncraftableEquipmentPrice,
                      int moddedOrePrice,
                      int balance, List<ShopOffer> overrides) {
        super(Component.translatable("screen.dragonfyreshop.title"));
        this.balance = balance;
        this.defaultPrice = defaultPrice;
        this.moddedEquipmentPrice = moddedEquipmentPrice;
        this.uncraftableEquipmentPrice = uncraftableEquipmentPrice;
        this.moddedOrePrice = moddedOrePrice;
        for (ShopOffer offer : overrides) {
            priceOverrides.put(offer.offerKey(), offer);
            if (ShopCatalog.isGem(offer.itemId()) && "apotheosis".equals(offer.itemId().getNamespace())) {
                allOffers.add(offer);
                discoveredNamespaces.add(offer.itemId().getNamespace());
                searchableTerms.put(offer.offerKey(),
                    ("gem apotheosis " + offer.item().getHoverName().getString() + " " + offer.itemId())
                        .toLowerCase(Locale.ROOT));
            }
        }
    }

    @Override
    protected void init() {
        craftableItems = discoverCraftableItems();
        categories.clear();
        categories.add("all");
        if (offersLoaded) {
            populateCategories();
        }

        panelWidth = Math.min(1200, width - 16);
        panelHeight = Math.min(900, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        sidebarWidth = Math.max(56, Math.min(panelWidth / 3, width / 5));
        cellWidth = Math.max(30, Math.min(58, width / 14));
        cellHeight = Math.max(40, Math.min(58, height / 10));
        categoryRowHeight = Math.max(11, Math.min(20, height / 25));
        gridX = left + sidebarWidth + 8;
        gridY = top + 44;
        columns = Math.max(1, Math.min(MAX_COLUMNS,
                (panelWidth - sidebarWidth - 18) / cellWidth));
        rows = Math.max(1, (panelHeight - 70) / cellHeight);

        searchBox = new EditBox(font, gridX, top + 12,
                Math.max(40, panelWidth - sidebarWidth - 20), 18,
                Component.translatable("screen.dragonfyreshop.search"));
        searchBox.setMaxLength(64);
        searchBox.setHint(Component.translatable("screen.dragonfyreshop.search"));
        searchBox.setValue(search);
        searchBox.setEditable(offersLoaded);
        searchBox.setResponder(value -> {
            search = value;
            refreshOffers();
        });
        addRenderableWidget(searchBox);
        refreshOffers();
    }

    private void populateCategories() {
        categories.clear();
        categories.add("all");
        categories.addAll(discoveredNamespaces);
    }

    private void advanceOfferDiscovery() {
        if (offersLoaded) {
            return;
        }
        if (itemIterator == null) {
            if (!DISCOVERED_ITEMS.isDone()) {
                return;
            }
            itemIterator = DISCOVERED_ITEMS.join().iterator();
        }

        int discovered = 0;
        while (itemIterator.hasNext() && discovered < DISCOVERY_BATCH_SIZE) {
            DiscoveredItem discoveredItem = itemIterator.next();
            discovered++;
            ResourceLocation itemId = discoveredItem.itemId();
            if (ShopCatalog.isGem(itemId) && "apotheosis".equals(itemId.getNamespace())) {
                continue;
            }
            ItemStack stack = discoveredItem.item().getDefaultInstance();
            if (stack.isEmpty()) {
                continue;
            }
            if (!ShopCatalog.isSaleable(itemId, stack, craftableItems)) {
                continue;
            }
            ShopOffer override = priceOverrides.get(itemId.toString());
                boolean curioEquipment = minecraft.player != null && ModList.get().isLoaded("curios")
                    && !CuriosIntegration.getOptions(minecraft.player, stack).isEmpty();
            ShopOffer offer = override == null
                    ? new ShopOffer(itemId, stack, ShopCatalog.priceFor(itemId, stack,
                        craftableItems.contains(itemId), defaultPrice, moddedEquipmentPrice,
                        uncraftableEquipmentPrice, moddedOrePrice, curioEquipment), 1)
                    : new ShopOffer(itemId, stack, override.price(), override.count());
            allOffers.add(offer);
            discoveredNamespaces.add(itemId.getNamespace());
            String name = stack.getHoverName().getString();
            String searchable = (name + " " + itemId).toLowerCase(Locale.ROOT);
            searchableTerms.put(offer.offerKey(), searchable);
            if (matches(offer, searchable)) {
                visibleOffers.add(offer);
            }
        }

        if (!itemIterator.hasNext()) {
            offersLoaded = true;
            populateCategories();
            searchBox.setEditable(true);
            refreshOffers();
        }
    }

    private static List<DiscoveredItem> discoverItems() {
        List<DiscoveredItem> discovered = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(item);
            if (itemId == null) {
                continue;
            }
            discovered.add(new DiscoveredItem(itemId, item));
        }
        discovered.sort(Comparator.comparing(item -> item.itemId().toString()));
        return List.copyOf(discovered);
    }

    private Set<ResourceLocation> discoverCraftableItems() {
        if (minecraft.level == null) {
            return Set.of();
        }
        return minecraft.level.getRecipeManager().getRecipes().stream()
                .map(recipe -> recipe.getResultItem(minecraft.level.registryAccess()))
                .filter(stack -> !stack.isEmpty())
                .map(stack -> BuiltInRegistries.ITEM.getKey(stack.getItem()))
                .collect(java.util.stream.Collectors.toUnmodifiableSet());
    }

    private boolean matches(ShopOffer offer, String searchable) {
        return (selectedCategory.equals("all")
                || offer.itemId().getNamespace().equals(selectedCategory))
                && (search.isEmpty() || searchable.contains(search.toLowerCase(Locale.ROOT)));
    }

    private record DiscoveredItem(ResourceLocation itemId, Item item) {
    }

    private void refreshOffers() {
        visibleOffers.clear();
        if (!offersLoaded) {
            return;
        }
        String query = search.toLowerCase(Locale.ROOT);
        for (ShopOffer offer : allOffers) {
            if (!selectedCategory.equals("all")
                    && !offer.itemId().getNamespace().equals(selectedCategory)) {
                continue;
            }

            String searchable = searchableTerms.get(offer.offerKey());
            if (query.isEmpty() || (searchable != null && searchable.contains(query))) {
                visibleOffers.add(offer);
            }
        }
        itemScroll = 0;
    }

    public void updateBalance(int balance) {
        this.balance = balance;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        advanceOfferDiscovery();
        renderBackground(graphics);
        int panelRight = left + panelWidth;
        int panelBottom = top + panelHeight;
        graphics.fill(left, top, panelRight, panelBottom, 0xD9080B10);
        graphics.fill(left, top, left + sidebarWidth, panelBottom, 0xA4000000);
        graphics.drawString(font, Component.translatable("screen.dragonfyreshop.categories"),
                left + 12, top + 16, 0xC8D7E8);

        renderCategories(graphics);
        renderItems(graphics, mouseX, mouseY);

        graphics.drawString(font, Component.translatable("screen.dragonfyreshop.balance", balance),
                left + 12, panelBottom - 23, 0xFFFFFF);
        graphics.drawString(font, Component.translatable("screen.dragonfyreshop.click_to_buy"),
                gridX, panelBottom - 23, 0xC8D7E8);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderCategories(GuiGraphics graphics) {
        int categoryTop = top + 37;
        int categoryBottom = top + panelHeight - 34;
        int visibleCategoryCount = Math.max(1, (categoryBottom - categoryTop) / categoryRowHeight);
        int end = Math.min(categories.size(), categoryScroll + visibleCategoryCount);
        for (int index = categoryScroll; index < end; index++) {
            int y = categoryTop + (index - categoryScroll) * categoryRowHeight;
            String id = categories.get(index);
            boolean selected = id.equals(selectedCategory);
            if (selected) {
                graphics.fill(left + 7, y - 2, left + sidebarWidth - 7,
                        y + categoryRowHeight - 1, 0x885B4930);
            }
            String label = id.equals("all")
                    ? Component.translatable("screen.dragonfyreshop.all_items").getString()
                    : id;
            int maxWidth = sidebarWidth - 20;
            if (font.width(label) > maxWidth) {
                while (!label.isEmpty() && font.width(label + "...") > maxWidth) {
                    label = label.substring(0, label.length() - 1);
                }
                label += "...";
            }
            graphics.drawString(font, label, left + 12, y,
                    selected ? 0xFFFFD98B : 0xFFDDDDDD);
        }
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        int first = itemScroll * columns;
        int end = Math.min(visibleOffers.size(), first + columns * rows);
        for (int index = first; index < end; index++) {
            int localIndex = index - first;
            int x = gridX + (localIndex % columns) * cellWidth;
            int y = gridY + (localIndex / columns) * cellHeight;
            int cardWidth = cellWidth - 2;
            int cardHeight = cellHeight - 2;
            boolean hovered = mouseX >= x && mouseX < x + cardWidth
                    && mouseY >= y && mouseY < y + cardHeight;
            graphics.fill(x, y, x + cardWidth, y + cardHeight,
                    hovered ? 0xAA51452E : 0x55333333);

            ShopOffer offer = visibleOffers.get(index);
            ItemStack stack = offer.item();
            graphics.renderItem(stack, x + (cellWidth - 16) / 2, y + 1);
            graphics.drawCenteredString(font, Component.translatable("button.dragonfyreshop.buy"),
                    x + cellWidth / 2, y + 19, 0xFFFFFF);

            int totalPrice = offer.price() * offer.count();
            String priceText = compactPrice(totalPrice);
            int priceWidth = font.width(priceText);
            int priceX = x + (cellWidth - priceWidth - 5) / 2;
            graphics.fill(priceX, y + cellHeight - 8, priceX + 3, y + cellHeight - 5, 0xFFFFD45B);
            graphics.drawString(font, priceText, priceX + 5, y + cellHeight - 11, 0xFFE6D99A);

            if (hovered) {
                graphics.renderTooltip(font, List.of(stack.getHoverName(),
                        Component.translatable("screen.dragonfyreshop.offer_tooltip",
                                offer.count(), totalPrice)), Optional.empty(), stack, mouseX, mouseY);
            }
        }

        if (!offersLoaded) {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.loading"),
                    gridX, gridY + 8, 0xFFAAAAAA);
        } else if (visibleOffers.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.no_items"),
                    gridX, gridY + 8, 0xFFAAAAAA);
        }
    }

    private String compactPrice(int price) {
        String exact = Integer.toString(price);
        if (font.width(exact) <= cellWidth - 8) {
            return exact;
        }
        if (price >= 1_000_000) {
            return (price / 1_000_000) + "m";
        }
        return (price / 1_000) + "k";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (!offersLoaded) {
            return true;
        }
        if (button != 0) {
            return false;
        }

        int categoryTop = top + 37;
        int categoryBottom = top + panelHeight - 34;
        if (mouseX >= left && mouseX < left + sidebarWidth
                && mouseY >= categoryTop && mouseY < categoryBottom) {
            int visibleCategoryCount = Math.max(1, (categoryBottom - categoryTop) / categoryRowHeight);
            int index = categoryScroll + (int) ((mouseY - categoryTop) / categoryRowHeight);
            if (index < categories.size() && index < categoryScroll + visibleCategoryCount) {
                selectedCategory = categories.get(index);
                refreshOffers();
            }
            return true;
        }

        if (mouseX >= gridX && mouseX < gridX + columns * cellWidth
                && mouseY >= gridY && mouseY < top + panelHeight - 32) {
            int column = (int) ((mouseX - gridX) / cellWidth);
            int row = (int) ((mouseY - gridY) / cellHeight);
            int cardY = (int) ((mouseY - gridY) % cellHeight);
            int localIndex = row * columns + column;
            int index = itemScroll * columns + localIndex;
            if (column >= 0 && column < columns && row >= 0 && row < rows
                    && cardY < cellHeight - 2
                    && index >= 0 && index < visibleOffers.size()) {
                ShopNetwork.purchase(visibleOffers.get(index).itemId(),
                    visibleOffers.get(index).offerKey());
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int direction = (int) Math.signum(delta);
        if (direction == 0) {
            return false;
        }

        if (mouseX < left + sidebarWidth) {
            int categoryTop = top + 37;
            int categoryBottom = top + panelHeight - 34;
            int visibleCategoryCount = Math.max(1, (categoryBottom - categoryTop) / categoryRowHeight);
            int maxScroll = Math.max(0, categories.size() - visibleCategoryCount);
            categoryScroll = Math.max(0, Math.min(maxScroll, categoryScroll - direction));
        } else {
            int maxScroll = Math.max(0, (int) Math.ceil((double) visibleOffers.size() / columns) - rows);
            itemScroll = Math.max(0, Math.min(maxScroll, itemScroll - direction));
        }
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
