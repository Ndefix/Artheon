
package com.ndefix.artheon.registry;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModItems;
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
                .icon(() -> new ItemStack(ModItems.RELIC_CORE))
                .displayItems((parameters, output) -> {
                    output.accept(ModItems.RELIC_CORE);
                    output.accept(ModItems.WAYFARERS_ANCHOR);
                    output.accept(ModItems.HEART_OF_SINGULARITY);
                    output.accept(ModItems.SEAL_OF_A_HUNDRED_BLADES);
                    output.accept(ModItems.AEGIS_OF_THE_UNBROKEN);
                    output.accept(ModItems.STORMCALLERS_SIGIL);
                    output.accept(ModItems.ARC_OF_THE_DAWN);
                    output.accept(ModItems.VEINSEEKERS_EYE);
                    output.accept(ModItems.EYE_OF_THE_ABYSS);

                    output.accept(com.ndefix.artheon.registry.ModItems.ASCENSION_ALTAR);
                })

                .build();
    }
}