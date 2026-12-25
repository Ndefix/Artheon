package com.ndefix.artheon.registry;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.altar.AltarMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

import java.util.function.BiConsumer;
import java.util.function.Supplier;

/**
 * Loader-agnostic registration entry points. Each loader calls these with its own
 * "register" callback, so the list of registered objects exists only once.
 */
public final class ModRegistries {

    private ModRegistries() {
    }

    public static void registerBlocks(BiConsumer<ResourceLocation, Block> register) {
        register.accept(Constants.id("ascension_altar"), ModBlocks.ASCENSION_ALTAR);
    }

    /** The loader creates the MenuType (its constructor is not accessible from common) and passes it here. */
    public static void registerMenuTypes(MenuType<AltarMenu> altar, BiConsumer<ResourceLocation, MenuType<?>> register) {
        ModMenus.bindAltar(altar);
        register.accept(Constants.id("ascension_altar"), altar);
    }

    public static void registerDataComponents(BiConsumer<ResourceLocation, DataComponentType<?>> register) {
        register.accept(Constants.id("anchor_location"), com.ndefix.artheon.registry.ModDataComponents.ANCHOR_LOCATION);
        register.accept(Constants.id("ready_at_tick"), com.ndefix.artheon.registry.ModDataComponents.READY_AT_TICK);
        register.accept(Constants.id("artifact_upgrades"), com.ndefix.artheon.registry.ModDataComponents.ARTIFACT_UPGRADES);
        register.accept(Constants.id("rift_echo"), com.ndefix.artheon.registry.ModDataComponents.RIFT_ECHO);
        register.accept(Constants.id("rift_echo_until"), com.ndefix.artheon.registry.ModDataComponents.RIFT_ECHO_UNTIL);
    }

    public static void registerItems(BiConsumer<ResourceLocation, Item> register) {
        register.accept(Constants.id("relic_core"), com.ndefix.artheon.registry.ModItems.RELIC_CORE);
        register.accept(Constants.id("wayfarers_anchor"), com.ndefix.artheon.registry.ModItems.WAYFARERS_ANCHOR);
        register.accept(Constants.id("heart_of_singularity"), com.ndefix.artheon.registry.ModItems.HEART_OF_SINGULARITY);
        register.accept(Constants.id("seal_of_a_hundred_blades"), com.ndefix.artheon.registry.ModItems.SEAL_OF_A_HUNDRED_BLADES);
        register.accept(Constants.id("aegis_of_the_unbroken"), com.ndefix.artheon.registry.ModItems.AEGIS_OF_THE_UNBROKEN);
        register.accept(Constants.id("stormcallers_sigil"), com.ndefix.artheon.registry.ModItems.STORMCALLERS_SIGIL);
        register.accept(Constants.id("ascension_altar"), com.ndefix.artheon.registry.ModItems.ASCENSION_ALTAR);
        register.accept(Constants.id("arc_of_the_dawn"), com.ndefix.artheon.registry.ModItems.ARC_OF_THE_DAWN);
        register.accept(Constants.id("veinseekers_eye"), com.ndefix.artheon.registry.ModItems.VEINSEEKERS_EYE);
        register.accept(Constants.id("eye_of_the_abyss"), com.ndefix.artheon.registry.ModItems.EYE_OF_THE_ABYSS);
    }

    public static void registerEntityTypes(BiConsumer<ResourceLocation, EntityType<?>> register) {
        register.accept(Constants.id("singularity"), com.ndefix.artheon.registry.ModEntities.SINGULARITY);
        register.accept(Constants.id("blade_seal"), com.ndefix.artheon.registry.ModEntities.BLADE_SEAL);
        register.accept(Constants.id("falling_blade"), com.ndefix.artheon.registry.ModEntities.FALLING_BLADE);
        register.accept(Constants.id("aegis_dome"), com.ndefix.artheon.registry.ModEntities.AEGIS_DOME);
        register.accept(Constants.id("storm_arc"), com.ndefix.artheon.registry.ModEntities.STORM_ARC);
        register.accept(Constants.id("dawn_bow"), com.ndefix.artheon.registry.ModEntities.DAWN_BOW);
        register.accept(Constants.id("dawn_arrow"), com.ndefix.artheon.registry.ModEntities.DAWN_ARROW);
        register.accept(Constants.id("abyss_eye"), com.ndefix.artheon.registry.ModEntities.ABYSS_EYE);
        register.accept(Constants.id("abyss_beam"), com.ndefix.artheon.registry.ModEntities.ABYSS_BEAM);
        register.accept(Constants.id("ascension_effect"),
                com.ndefix.artheon.registry.ModEntities.ASCENSION_EFFECT);
    }

    public static void registerCreativeTabs(Supplier<CreativeModeTab.Builder> loaderBuilder,
                                            BiConsumer<ResourceLocation, CreativeModeTab> register) {
        register.accept(Constants.id("main"), com.ndefix.artheon.registry.ModCreativeTabs.build(loaderBuilder.get()));
    }
}