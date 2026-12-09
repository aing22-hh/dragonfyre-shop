package com.dragonfyreshop.client;

import com.dragonfyreshop.DragonfyreShop;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

@Mod.EventBusSubscriber(modid = DragonfyreShop.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ShopKeybinds {
    public static final KeyMapping OPEN_SHOP = new KeyMapping(
            "key.dragonfyreshop.open_shop",
            GLFW.GLFW_KEY_LEFT_ALT,
            "key.categories.blacksmith.shop");
        public static final KeyMapping OPEN_UPGRADE = new KeyMapping(
            "key.dragonfyreshop.open_upgrade",
            GLFW.GLFW_KEY_K,
            "key.categories.blacksmith.smithy");

    private ShopKeybinds() {
    }

    @SubscribeEvent
    public static void registerKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_SHOP);
        event.register(OPEN_UPGRADE);
    }
}
