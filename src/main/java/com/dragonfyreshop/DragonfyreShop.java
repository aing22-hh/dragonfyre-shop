package com.dragonfyreshop;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;

@Mod(DragonfyreShop.MOD_ID)
public final class DragonfyreShop {
    public static final String MOD_ID = "dragonfyreshop";

    public DragonfyreShop() {
        ShopNetwork.register();
        UpgradeAttributeEvents.register();
        if (ModList.get().isLoaded("curios")) {
            CuriosIntegration.registerAttributeModifierHandler();
        }
    }
}
