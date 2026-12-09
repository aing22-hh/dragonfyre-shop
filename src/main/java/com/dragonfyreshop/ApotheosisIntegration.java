package com.dragonfyreshop;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.function.Predicate;

public final class ApotheosisIntegration {
    private static final String GEM_REGISTRY_CLASS =
        "dev.shadowsoffire.apotheosis.adventure.socket.gem.GemRegistry";

    private ApotheosisIntegration() {
    }

    public static ItemStack createGem(ServerLevel level) {
        if (!ModList.get().isLoaded("apotheosis")) {
            return ItemStack.EMPTY;
        }

        try {
            Method createRandomGemStack = Class.forName(GEM_REGISTRY_CLASS).getMethod(
                "createRandomGemStack", RandomSource.class, ServerLevel.class, float.class,
                Predicate[].class);
            Object result = createRandomGemStack.invoke(
                null, RandomSource.create(), level, 0.0F, new Predicate<?>[0]);
            return result instanceof ItemStack stack ? stack.copy() : ItemStack.EMPTY;
        }
        catch (ClassNotFoundException | NoSuchMethodException | IllegalAccessException
               | InvocationTargetException exception) {
            throw new IllegalStateException("Unable to create an Apotheosis gem.", exception);
        }
    }
}
