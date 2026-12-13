
package com.ndefix.artheon.registry;

import com.ndefix.artheon.Constants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class ModCreativeTabs {

    private ModCreativeTabs() {
    }

    /** Configures a loader-created builder. Add every new item of the mod in displayItems. */
    public static CreativeModeTab build(CreativeModeTab.Builder builder) {
        return builder
                .title(Component.translatable("itemGroup." + Constants.MOD_ID + ".main"))
                .icon(() -> new ItemStack(com.ndefix.artheon.registry.ModItems.RELIC_CORE))
                .displayItems((parameters, output) -> {
                    output.accept(com.ndefix.artheon.registry.ModItems.RELIC_CORE);
                    output.accept(com.ndefix.artheon.registry.ModItems.WAYFARERS_ANCHOR);
                    output.accept(com.ndefix.artheon.registry.ModItems.HEART_OF_SINGULARITY);
                    output.accept(com.ndefix.artheon.registry.ModItems.SEAL_OF_A_HUNDRED_BLADES);
                    output.accept(com.ndefix.artheon.registry.ModItems.AEGIS_OF_THE_UNBROKEN);
                    output.accept(com.ndefix.artheon.registry.ModItems.STORMCALLERS_SIGIL);
                })

                .build();
    }
}