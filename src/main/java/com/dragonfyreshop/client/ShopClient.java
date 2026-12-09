package com.dragonfyreshop.client;

import com.dragonfyreshop.ShopOpenPacket;
import net.minecraft.client.Minecraft;

public final class ShopClient {
    private ShopClient() {
    }

    public static void open(ShopOpenPacket packet) {
        Minecraft.getInstance().setScreen(new ShopScreen(
            packet.defaultPrice(), packet.moddedEquipmentPrice(), packet.uncraftableEquipmentPrice(),
            packet.moddedOrePrice(), packet.balance(), packet.offers()));
    }

    public static void updateBalance(int balance) {
        if (Minecraft.getInstance().screen instanceof ShopScreen screen) {
            screen.updateBalance(balance);
        }
    }
}
