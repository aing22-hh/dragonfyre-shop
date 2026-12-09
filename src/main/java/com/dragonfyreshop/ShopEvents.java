package com.dragonfyreshop;

import com.mojang.brigadier.Command;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.Score;
import net.minecraft.world.scores.Scoreboard;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.minecraft.tags.TagKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = DragonfyreShop.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ShopEvents {
    private static final String STARTER_COINS_GRANTED = DragonfyreShop.MOD_ID + ":starter_coins_granted";
    private static final int STARTER_COINS = 1000;
    private static final int MONSTER_KILL_COINS = 100;
    private static final int BOSS_KILL_MIN_COINS = 400;
    private static final int BOSS_KILL_MAX_COINS = 500;
    private static final TagKey<EntityType<?>> MODPACK_BOSSES = TagKey.create(Registries.ENTITY_TYPE,
            new ResourceLocation(DragonfyreShop.MOD_ID, "bosses"));

    private ShopEvents() {
    }

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("shop")
                .executes(context -> {
                    ServerPlayer player = context.getSource().getPlayerOrException();
                    ShopNetwork.openShop(player);
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("reload")
                        .requires(source -> source.hasPermission(2))
                        .executes(context -> {
                            ShopCatalog.reload(context.getSource().getServer());
                            UpgradeCatalog.reload();
                            ensureCurrencyObjective(context.getSource().getServer(),
                                    ShopCatalog.get().currencyObjective());
                            context.getSource().sendSuccess(
                                    () -> Component.literal("Dragonfyre Shop catalog reloaded."), true);
                            return Command.SINGLE_SUCCESS;
                        })));
        event.getDispatcher().register(Commands.literal("upgrade")
                .executes(context -> UpgradeService.open(context.getSource().getPlayerOrException())));
    }

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        ShopCatalog.reload(event.getServer());
        UpgradeCatalog.reload();
        ensureCurrencyObjective(event.getServer(), ShopCatalog.get().currencyObjective());
    }

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.getPersistentData().getBoolean(STARTER_COINS_GRANTED)) {
            return;
        }

        Objective objective = ensureCurrencyObjective(player.getServer(),
                ShopCatalog.get().currencyObjective());
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Score score = scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective);
        if (score.getScore() <= Integer.MAX_VALUE - STARTER_COINS) {
            score.setScore(score.getScore() + STARTER_COINS);
        }
        player.getPersistentData().putBoolean(STARTER_COINS_GRANTED, true);
        ShopNetwork.syncBalance(player);
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getOriginal().getPersistentData().getBoolean(STARTER_COINS_GRANTED)) {
            event.getEntity().getPersistentData().putBoolean(STARTER_COINS_GRANTED, true);
        }
    }

    @SubscribeEvent
    public static void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        EntityType<?> entityType = event.getEntity().getType();
        boolean boss = entityType.is(Tags.EntityTypes.BOSSES) || entityType.is(MODPACK_BOSSES);
        if (!boss && entityType.getCategory() != MobCategory.MONSTER) {
            return;
        }

        Objective objective = ensureCurrencyObjective(player.getServer(),
                ShopCatalog.get().currencyObjective());
        Scoreboard scoreboard = player.getServer().getScoreboard();
        Score score = scoreboard.getOrCreatePlayerScore(player.getScoreboardName(), objective);
        int reward = boss ? player.getRandom().nextInt(BOSS_KILL_MAX_COINS - BOSS_KILL_MIN_COINS + 1)
                + BOSS_KILL_MIN_COINS : MONSTER_KILL_COINS;
        if (score.getScore() > Integer.MAX_VALUE - reward) {
            return;
        }

        score.setScore(score.getScore() + reward);
        ShopNetwork.syncBalance(player);
    }

    private static Objective ensureCurrencyObjective(MinecraftServer server, String name) {
        Scoreboard scoreboard = server.getScoreboard();
        Objective objective = scoreboard.getObjective(name);
        Component displayName = Component.literal("Coins");
        if (objective == null) {
            objective = scoreboard.addObjective(name, ObjectiveCriteria.DUMMY,
                    displayName, ObjectiveCriteria.RenderType.INTEGER);
        } else if (!objective.getDisplayName().equals(displayName)) {
            objective.setDisplayName(displayName);
            scoreboard.onObjectiveChanged(objective);
        }
        return objective;
    }
}
