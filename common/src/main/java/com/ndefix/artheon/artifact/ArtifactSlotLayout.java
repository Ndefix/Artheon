package com.ndefix.artheon.artifact;

/** Constants describing the artifact slot(s) added to the player inventory menu. */
public final class ArtifactSlotLayout {

    /** Number of artifact slots. Changing it requires a new on-screen layout (see slotX/slotY). */
    public static final int SLOT_COUNT = 1;

    /** Menu index of the first artifact slot: vanilla InventoryMenu uses indices 0-45. */
    public static final int FIRST_MENU_INDEX = 46;

    /** Vanilla InventoryMenu ranges: main inventory 9-35 and hotbar 36-44 (end is exclusive). */
    public static final int PLAYER_INVENTORY_START = 9;
    public static final int PLAYER_INVENTORY_END = 45;

    /** Top-left of the item area, relative to the inventory GUI origin. Adjust after checking in-game. */
    private static final int BASE_X = 152;
    private static final int BASE_Y = 62;

    /** Persistent NBT key on the player. Do not change after worlds exist. */
    public static final String NBT_KEY = "artheon_artifacts";

    private ArtifactSlotLayout() {
    }

    public static int slotX(int index) {
        return BASE_X;
    }

    public static int slotY(int index) {
        return BASE_Y + index * 18;
    }
}