package com.aing22.dragonfyreshop.client;

import com.aing22.dragonfyreshop.DragonfyreShop;
import com.aing22.dragonfyreshop.network.ShopNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;

public class ShopScreen extends Screen {
    private static final int SIDEBAR_WIDTH = 145;
    private static final int CELL_W = 52;
    private static final int CELL_H = 62;
    private final List<String> categories = new ArrayList<>();
    private final List<Item> visibleItems = new ArrayList<>();
    private String selectedCategory = "all";
    private String search = "";
    private int itemScroll;
    private int categoryScroll;
    private int left;
    private int top;
    private int gridX;
    private int gridY;
    private int columns;
    private int rows;

    public ShopScreen() { super(Component.literal("Dragonfyre Shop")); }

    public static void open() {
        Minecraft.getInstance().setScreen(new ShopScreen());
    }

    @Override
    protected void init() {
        categories.clear();
        categories.add("all");
        TreeSet<String> namespaces = new TreeSet<>();
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
            if (key != null && !item.getDefaultInstance().isEmpty()) namespaces.add(key.getNamespace());
        }
        categories.addAll(namespaces);
        left = Math.max(12, (width - Math.min(width - 24, 760)) / 2);
        top = Math.max(12, (height - Math.min(height - 24, 520)) / 2);
        gridX = left + SIDEBAR_WIDTH + 12;
        gridY = top + 55;
        columns = Math.max(1, Math.min(10, (width - (gridX - left) - 25) / CELL_W));
        rows = Math.max(1, (height - 110) / CELL_H);
        refreshItems();
    }

    private void refreshItems() {
        visibleItems.clear();
        String query = search.toLowerCase(Locale.ROOT);
        for (Item item : ForgeRegistries.ITEMS.getValues()) {
            ResourceLocation key = ForgeRegistries.ITEMS.getKey(item);
            if (key == null || item.getDefaultInstance().isEmpty()) continue;
            if (!selectedCategory.equals("all") && !key.getNamespace().equals(selectedCategory)) continue;
            String name = item.getName(item.getDefaultInstance()).getString();
            String searchable = (name + " " + key).toLowerCase(Locale.ROOT);
            if (!query.isEmpty() && !searchable.contains(query)) continue;
            visibleItems.add(item);
        }
        visibleItems.sort(Comparator.comparing(item -> ForgeRegistries.ITEMS.getKey(item).toString()));
        itemScroll = 0;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        int panelRight = Math.min(width - 12, left + 760);
        int panelBottom = Math.min(height - 12, top + 520);
        graphics.fill(left, top, panelRight, panelBottom, 0xD9080B10);
        graphics.fill(left, top, left + SIDEBAR_WIDTH, panelBottom, 0xA4000000);
        graphics.drawString(font, "DRAGONFYRE SHOP", left + 12, top + 12, 0xFFFFFF, false);
        graphics.drawString(font, "CATEGORIES", left + 14, top + 36, 0xC8D7E8, false);
        graphics.fill(left + SIDEBAR_WIDTH + 6, top + 34, panelRight - 12, top + 51, 0x66333333);
        graphics.drawString(font, search.isEmpty() ? "Search items..." : search, left + SIDEBAR_WIDTH + 12, top + 39,
                search.isEmpty() ? 0x888888 : 0xFFFFFF, false);
        renderCategories(graphics, mouseX, mouseY);
        renderItems(graphics, mouseX, mouseY);
        String money = "Money: " + getBalance();
        graphics.drawString(font, money, left + 14, panelBottom - 28, 0xFFFFFF, false);
        graphics.drawString(font, "Score: " + DragonfyreShop.CURRENCY_OBJECTIVE.get(), left + 14, panelBottom - 15, 0xAAAAAA, false);
        graphics.drawString(font, "Click an item to buy 1 • ESC to close", gridX, panelBottom - 20, 0xC8D7E8, false);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void renderCategories(GuiGraphics graphics, int mouseX, int mouseY) {
        int y = top + 58;
        int bottom = Math.min(height - 58, top + 455);
        for (int i = categoryScroll; i < categories.size() && y + 18 < bottom; i++, y += 20) {
            String id = categories.get(i);
            boolean selected = id.equals(selectedCategory);
            if (selected) graphics.fill(left + 8, y - 2, left + SIDEBAR_WIDTH - 8, y + 14, 0x885B4930);
            String label = id.equals("all") ? "All Items" : id;
            if (label.length() > 19) label = label.substring(0, 18) + "…";
            graphics.drawString(font, label, left + 15, y, selected ? 0xFFD98B : 0xDDDDDD, false);
        }
        graphics.fill(left + SIDEBAR_WIDTH - 4, top + 58, left + SIDEBAR_WIDTH - 2, bottom, 0x66555555);
        graphics.fill(left + SIDEBAR_WIDTH - 4, top + 58 + Math.min(bottom - top - 60, categoryScroll * 3), left + SIDEBAR_WIDTH - 2,
                top + 78 + Math.min(bottom - top - 60, categoryScroll * 3), 0xFFBB77FF);
    }

    private void renderItems(GuiGraphics graphics, int mouseX, int mouseY) {
        int start = itemScroll * columns;
        int end = Math.min(visibleItems.size(), start + columns * rows);
        for (int i = start; i < end; i++) {
            int local = i - start;
            int x = gridX + (local % columns) * CELL_W;
            int y = gridY + (local / columns) * CELL_H;
            boolean hovered = mouseX >= x && mouseX < x + CELL_W - 4 && mouseY >= y && mouseY < y + CELL_H - 3;
            graphics.fill(x, y, x + CELL_W - 4, y + CELL_H - 3, hovered ? 0xAA51452E : 0x55333333);
            ItemStack stack = visibleItems.get(i).getDefaultInstance();
            graphics.renderItem(stack, x + 17, y + 3);
            graphics.drawCenteredString(font, "Buy", x + (CELL_W - 4) / 2, y + 25, 0xFFFFFF);
            graphics.drawCenteredString(font, "● " + DragonfyreShop.ITEM_PRICE.get(), x + (CELL_W - 4) / 2, y + 38, 0xDDDDDD);
            if (hovered) graphics.renderTooltip(font, stack, mouseX, mouseY);
        }
        String count = visibleItems.isEmpty() ? "No items found" : Math.min(visibleItems.size(), start + columns * rows) + " / " + visibleItems.size();
        graphics.drawString(font, count, gridX, top + 24, 0xAAAAAA, false);
    }

    private int getBalance() {
        if (minecraft == null || minecraft.player == null || minecraft.level == null) return 0;
        Scoreboard scoreboard = minecraft.level.getScoreboard();
        Objective objective = scoreboard.getObjective(DragonfyreShop.CURRENCY_OBJECTIVE.get());
        if (objective == null) return 0;
        var score = scoreboard.getPlayerScoreInfo(minecraft.player.getScoreboardName(), objective);
        return score == null ? 0 : score.value();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) return super.mouseClicked(mouseX, mouseY, button);
        int y = top + 58;
        int bottom = Math.min(height - 58, top + 455);
        if (mouseX >= left && mouseX < left + SIDEBAR_WIDTH && mouseY >= y && mouseY < bottom) {
            int index = categoryScroll + (int) ((mouseY - y) / 20);
            if (index >= 0 && index < categories.size()) {
                selectedCategory = categories.get(index);
                refreshItems();
            }
            return true;
        }
        if (mouseX >= gridX && mouseY >= gridY) {
            int col = (int) (mouseX - gridX) / CELL_W;
            int row = (int) (mouseY - gridY) / CELL_H;
            if (col >= 0 && col < columns && row >= 0 && row < rows) {
                int index = itemScroll * columns + row * columns + col;
                if (index < visibleItems.size()) {
                    ResourceLocation id = ForgeRegistries.ITEMS.getKey(visibleItems.get(index));
                    if (id != null) ShopNetwork.sendBuy(id.toString());
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        if (mouseX < left + SIDEBAR_WIDTH) {
            categoryScroll = Math.max(0, Math.min(Math.max(0, categories.size() - 10), categoryScroll - (int) Math.signum(delta)));
        } else {
            int maxScroll = Math.max(0, (int) Math.ceil((double) visibleItems.size() / columns) - rows);
            itemScroll = Math.max(0, Math.min(maxScroll, itemScroll - (int) Math.signum(delta)));
        }
        return true;
    }

    @Override
    public boolean charTyped(char codePoint, int modifiers) {
        if (!Character.isISOControl(codePoint)) {
            search += codePoint;
            refreshItems();
            return true;
        }
        return super.charTyped(codePoint, modifiers);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == 256) { onClose(); return true; }
        if (keyCode == 259 && !search.isEmpty()) {
            search = search.substring(0, search.length() - 1);
            refreshItems();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
