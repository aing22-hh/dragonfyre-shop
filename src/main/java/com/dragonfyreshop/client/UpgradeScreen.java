package com.dragonfyreshop.client;

import com.dragonfyreshop.ShopNetwork;
import com.dragonfyreshop.UpgradeCandidate;
import com.dragonfyreshop.UpgradeCatalog;
import com.dragonfyreshop.UpgradeMaterial;
import com.dragonfyreshop.UpgradeOpenPacket;
import com.dragonfyreshop.UpgradeStat;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;

public final class UpgradeScreen extends Screen {
    private static final int GRID_CELL = 30;
    private final List<UpgradeCandidate> candidates;
    private final int balance;
    private int selectedIndex;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;
    private int listWidth;
    private int gridX;
    private int gridY;
    private int gridColumns;
    private int gridRows;
    private int itemScroll;
    private Button upgradeButton;

    public UpgradeScreen(UpgradeOpenPacket packet) {
        super(Component.translatable("screen.dragonfyreshop.upgrade_title"));
        candidates = packet.candidates();
        balance = packet.balance();
    }

    @Override
    protected void init() {
        panelWidth = Math.min(560, width - 16);
        panelHeight = Math.min(320, height - 16);
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        listWidth = Math.max(112, Math.min(190, panelWidth / 3));
        gridX = left + 10;
        gridY = top + 44;
        gridColumns = Math.max(1, (listWidth - 16) / GRID_CELL);
        gridRows = Math.max(1, (panelHeight - 76) / GRID_CELL);
        int buttonWidth = Math.min(124, Math.max(80, panelWidth - listWidth - 28));
        upgradeButton = Button.builder(Component.translatable("button.dragonfyreshop.upgrade"), button -> {
            UpgradeCandidate candidate = selectedCandidate();
            if (candidate != null && isReady(candidate)) {
                ShopNetwork.upgrade(candidate.slot(), candidate.curiosSlot(), candidate.curiosIndex());
            }
        }).bounds(left + panelWidth - buttonWidth - 12, top + panelHeight - 29,
                buttonWidth, 20).build();
        addRenderableWidget(upgradeButton);
        refreshButton();
    }

    private UpgradeCandidate selectedCandidate() {
        return selectedIndex >= 0 && selectedIndex < candidates.size() ? candidates.get(selectedIndex) : null;
    }

    private void refreshButton() {
        UpgradeCandidate candidate = selectedCandidate();
        upgradeButton.active = candidate != null && isReady(candidate);
    }

    private boolean isReady(UpgradeCandidate candidate) {
        if (minecraft.player == null || candidate.stack().getCount() != 1
            || candidate.stats().isEmpty()
            || candidate.rank() >= candidate.maxRank()
                || balance < candidate.coinCost()) {
            return false;
        }
        return candidate.materials().stream().allMatch(material -> countMaterial(candidate, material) >= material.count());
    }

    private int countMaterial(UpgradeCandidate candidate, UpgradeMaterial material) {
        if (minecraft.player == null) {
            return 0;
        }
        int count = 0;
        for (int slot = 0; slot < Math.min(36, minecraft.player.getInventory().getContainerSize()); slot++) {
            if (slot == candidate.slot()) {
                continue;
            }
            ItemStack stack = minecraft.player.getInventory().getItem(slot);
            if (!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(material.itemId())) {
                count += stack.getCount();
            }
        }
        return count;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xE6271C15);
        graphics.fill(left + 2, top + 2, left + panelWidth - 2, top + 28, 0xD9483020);
        graphics.fill(left + listWidth + 5, top + 31, left + listWidth + 6,
                top + panelHeight - 8, 0xFF927449);
        drawBorder(graphics);
        graphics.drawString(font, getTitle(), left + 12, top + 10, 0xFFFFE6B0);
        graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_balance", balance),
                left + panelWidth - 104, top + 10, 0xFFFFD978);
        renderCandidates(graphics, mouseX, mouseY);
        renderDetails(graphics);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private void drawBorder(GuiGraphics graphics) {
        int color = 0xFFB4955B;
        graphics.fill(left, top, left + panelWidth, top + 1, color);
        graphics.fill(left, top + panelHeight - 1, left + panelWidth, top + panelHeight, color);
        graphics.fill(left, top, left + 1, top + panelHeight, color);
        graphics.fill(left + panelWidth - 1, top, left + panelWidth, top + panelHeight, color);
    }

    private void renderCandidates(GuiGraphics graphics, int mouseX, int mouseY) {
        if (candidates.isEmpty()) {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_no_items"),
                    gridX, gridY, 0xFFCCCCCC);
            return;
        }
        int first = itemScroll * gridColumns;
        int end = Math.min(candidates.size(), first + gridColumns * gridRows);
        for (int index = first; index < end; index++) {
            int local = index - first;
            int x = gridX + local % gridColumns * GRID_CELL;
            int y = gridY + local / gridColumns * GRID_CELL;
            boolean selected = index == selectedIndex;
            boolean hovered = mouseX >= x && mouseX < x + 26 && mouseY >= y && mouseY < y + 26;
            graphics.fill(x, y, x + 26, y + 26,
                    selected ? 0xFF82612F : hovered ? 0xFF594735 : 0xAA302821);
            graphics.renderItem(candidates.get(index).stack(), x + 5, y + 5);
            if (hovered) {
                graphics.renderTooltip(font, candidates.get(index).stack(), mouseX, mouseY);
            }
        }
        int maxScroll = Math.max(0, (int) Math.ceil((double) candidates.size() / gridColumns) - gridRows);
        if (maxScroll > 0) {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_scroll"),
                    gridX, top + panelHeight - 20, 0xFFBBAF9D);
        }
    }

    private void renderDetails(GuiGraphics graphics) {
        int x = left + listWidth + 18;
        int right = left + panelWidth - 12;
        int y = top + 38;
        UpgradeCandidate candidate = selectedCandidate();
        if (candidate == null) {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_select_item"),
                    x, y, 0xFFDDDDDD);
            return;
        }

        graphics.renderItem(candidate.stack(), x, y - 3);
        String itemName = candidate.stack().getHoverName().getString();
        drawClipped(graphics, itemName, x + 23, y + 1, right - x - 24, 0xFFFFFFFF);
        y += 24;
        graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_rank",
                candidate.rank(), Math.min(candidate.rank() + 1, candidate.maxRank())), x, y, 0xFFCF86FF);
        y += 15;
        graphics.drawString(font, typeLabel(candidate.type()), x, y, 0xFFD8CBB6);
        y += 16;
        if (candidate.rank() < candidate.maxRank()) {
            Map<String, Component> passiveStats = new LinkedHashMap<>();
            for (UpgradeStat stat : candidate.stats()) {
                String key = stat.attribute().getDescriptionId() + ":" + stat.slot();
                Component label = Component.translatable(stat.attribute().getDescriptionId());
                passiveStats.putIfAbsent(key, label);
            }
            if (passiveStats.isEmpty()) {
                graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_no_stats"),
                        x, y, 0xFFAAAAAA);
                y += 14;
            } else {
                int shown = 0;
                for (Component statName : passiveStats.values()) {
                    if (shown == 8) {
                        break;
                    }
                    Component bonusText = Component.translatable("screen.dragonfyreshop.upgrade_bonus",
                            50, statName);
                    drawClipped(graphics, bonusText.getString(), x, y, right - x, 0xFF55F26A);
                    y += 12;
                    shown++;
                }
                if (passiveStats.size() > shown) {
                    graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_more_stats",
                            passiveStats.size() - shown), x, y, 0xFFAAAAAA);
                    y += 12;
                }
            }
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_recipes"),
                    x, y, 0xFFFFFFFF);
            y += 17;
                int tileGap = 3;
                int tileWidth = Math.max(1, (right - x - tileGap * (candidate.materials().size() - 1))
                    / candidate.materials().size());
                for (int index = 0; index < candidate.materials().size(); index++) {
                UpgradeMaterial material = candidate.materials().get(index);
                int tileX = x + index * (tileWidth + tileGap);
                int have = countMaterial(candidate, material);
                int color = have >= material.count() ? 0xFF5AF06D : 0xFFFF5555;
                graphics.fill(tileX, y - 3, tileX + tileWidth, y + 39, 0x775C4934);
                graphics.renderItem(material.item(), tileX + 2, y - 1);
                graphics.drawString(font, have + "/" + material.count(), tileX + 21, y + 3, color);
                drawClipped(graphics, material.item().getHoverName().getString(),
                    tileX + 2, y + 22, tileWidth - 4, 0xFFE7DDD0);
            }
                y += 45;
                boolean canAfford = balance >= candidate.coinCost();
                graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_cost",
                    candidate.coinCost()), x, Math.min(y, top + panelHeight - 43),
                    canAfford ? 0xFFFFD978 : 0xFFFF5555);
            if (!isReady(candidate)) {
                Component status = candidate.stack().getCount() != 1
                    ? Component.translatable("screen.dragonfyreshop.upgrade_split_stack")
                        : candidate.stats().isEmpty()
                    ? Component.translatable("screen.dragonfyreshop.upgrade_unsupported_stats")
                    : Component.translatable("screen.dragonfyreshop.upgrade_missing");
                drawClipped(graphics, status.getString(), right - 118,
                    top + panelHeight - 43, 118, 0xFFFF5555);
            }
        } else {
            graphics.drawString(font, Component.translatable("screen.dragonfyreshop.upgrade_max_rank"),
                    x, y, 0xFFFFD978);
        }
    }

    private Component typeLabel(String type) {
        return Component.translatable("screen.dragonfyreshop.upgrade_type." + type);
    }

    private void drawClipped(GuiGraphics graphics, String text, int x, int y, int maxWidth, int color) {
        if (maxWidth <= 0) {
            return;
        }
        while (!text.isEmpty() && font.width(text) > maxWidth) {
            text = text.substring(0, text.length() - 1);
        }
        graphics.drawString(font, text, x, y, color);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0 || candidates.isEmpty()) {
            return false;
        }
        int first = itemScroll * gridColumns;
        int end = Math.min(candidates.size(), first + gridColumns * gridRows);
        for (int index = first; index < end; index++) {
            int local = index - first;
            int x = gridX + local % gridColumns * GRID_CELL;
            int y = gridY + local / gridColumns * GRID_CELL;
            if (mouseX >= x && mouseX < x + 26 && mouseY >= y && mouseY < y + 26) {
                selectedIndex = index;
                refreshButton();
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        int maxScroll = Math.max(0, (int) Math.ceil((double) candidates.size() / gridColumns) - gridRows);
        if (maxScroll == 0) {
            return false;
        }
        itemScroll = Math.max(0, Math.min(maxScroll, itemScroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}