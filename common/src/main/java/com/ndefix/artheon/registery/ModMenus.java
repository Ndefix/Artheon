package com.ndefix.artheon.registry;

import com.ndefix.artheon.altar.AltarMenu;
import net.minecraft.world.inventory.MenuType;

/**
 * Holder of the menu types. The MenuType constructor is not accessible from common, so each loader creates
 * the instance and hands it over through ModRegistries#registerMenuTypes.
 */
public final class ModMenus {

    private static MenuType<AltarMenu> altar;

    private ModMenus() {
    }

    static void bindAltar(MenuType<AltarMenu> type) {
        altar = type;
    }

    public static MenuType<AltarMenu> altar() {
        if (altar == null) {
            throw new IllegalStateException("Menu types are not registered yet");
        }
        return altar;
    }
}