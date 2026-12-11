package com.ndefix.artheon.registry;

import com.ndefix.artheon.Constants;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Loader-agnostic registration entry points. Each loader calls these with its own
 * "register" callback, so the list of registered objects exists only once.
 */
public final class ModRegistries {

    private ModRegistries() {
    }

    public static void registerDataComponents(BiConsumer<ResourceLocation, DataComponentType<?>> register) {
        register.accept(Constants.id("anchor_location"), com.ndefix.artheon.registry.ModDataComponents.ANCHOR_LOCATION);
        register.accept(Constants.id("ready_at_tick"), com.ndefix.artheon.registry.ModDataComponents.READY_AT_TICK);
    }

    public static void registerItems(BiConsumer<ResourceLocation, Item> register) {
        register.accept(Constants.id("wayfarers_anchor"), com.ndefix.artheon.registry.ModItems.WAYFARERS_ANCHOR);
        register.accept(Constants.id("heart_of_singularity"), com.ndefix.artheon.registry.ModItems.HEART_OF_SINGULARITY);
    }

    public static void registerEntityTypes(BiConsumer<ResourceLocation, EntityType<?>> register) {
        register.accept(Constants.id("singularity"), com.ndefix.artheon.registry.ModEntities.SINGULARITY);
    }

    public static void registerCreativeTabs(Supplier<CreativeModeTab.Builder> loaderBuilder,
                                            BiConsumer<ResourceLocation, CreativeModeTab> register) {
        register.accept(Constants.id("main"), com.ndefix.artheon.registry.ModCreativeTabs.build(loaderBuilder.get()));
    }
}