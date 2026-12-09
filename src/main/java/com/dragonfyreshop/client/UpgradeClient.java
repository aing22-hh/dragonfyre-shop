package com.dragonfyreshop.client;

import com.dragonfyreshop.UpgradeOpenPacket;
import net.minecraft.client.Minecraft;

public final class UpgradeClient {
    private UpgradeClient() {
    }

    public static void open(UpgradeOpenPacket packet) {
        Minecraft.getInstance().setScreen(new UpgradeScreen(packet));
    }
}