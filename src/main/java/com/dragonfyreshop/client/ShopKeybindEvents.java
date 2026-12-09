package com.dragonfyreshop.client;

import com.dragonfyreshop.DragonfyreShop;
import com.dragonfyreshop.ShopNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DragonfyreShop.MOD_ID, value = Dist.CLIENT)
public final class ShopKeybindEvents {
    private ShopKeybindEvents() {
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        while (ShopKeybinds.OPEN_SHOP.consumeClick()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.screen == null) {
                ShopNetwork.requestOpenShop();
            }
        }
        while (ShopKeybinds.OPEN_UPGRADE.consumeClick()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && minecraft.screen == null) {
                ShopNetwork.requestOpenUpgrade();
            }
        }
    }
}
