package com.aing22.dragonfyreshop;

import com.aing22.dragonfyreshop.network.ShopNetwork;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;

@Mod(DragonfyreShop.MOD_ID)
public class DragonfyreShop {
    public static final String MOD_ID = "dragonfyreshop";
    public static final ForgeConfigSpec COMMON_SPEC;
    public static final ForgeConfigSpec.ConfigValue<String> CURRENCY_OBJECTIVE;
    public static final ForgeConfigSpec.IntValue ITEM_PRICE;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("shop");
        CURRENCY_OBJECTIVE = builder.comment("Scoreboard objective used as shop currency.")
                .define("currencyObjective", "dragonfyre_coins");
        ITEM_PRICE = builder.comment("Default price for one item. Set individual entries in config/dragonfyreshop-prices.json in a later update.")
                .defineInRange("defaultItemPrice", 10, 0, 2147483647);
        builder.pop();
        COMMON_SPEC = builder.build();
    }

    public DragonfyreShop() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON_SPEC);
        ShopNetwork.register();
    }

    @Mod.EventBusSubscriber(modid = MOD_ID)
    public static class Events {
        @SubscribeEvent
        public static void registerCommands(RegisterCommandsEvent event) {
            event.getDispatcher().register(Commands.literal("shop")
                    .executes(context -> {
                        if (context.getSource().getEntity() instanceof ServerPlayer player) {
                            ShopNetwork.openShop(player);
                            return 1;
                        }
                        context.getSource().sendFailure(Component.literal("Only players can open the shop."));
                        return 0;
                    }));
        }

        @SubscribeEvent
        public static void serverStarting(ServerStartingEvent event) {
            Scoreboard scoreboard = event.getServer().getScoreboard();
            String name = CURRENCY_OBJECTIVE.get();
            if (scoreboard.getObjective(name) == null) {
                scoreboard.addObjective(name, ObjectiveCriteria.DUMMY, Component.literal("Coins"), ObjectiveCriteria.RenderType.INTEGER);
            }
        }
    }
}
