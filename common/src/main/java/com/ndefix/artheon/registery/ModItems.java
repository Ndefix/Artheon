package com.ndefix.artheon.registry;

import com.ndefix.artheon.item.*;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;

public final class ModItems {

    /** Crafting component of every artifact. Found in structure chests and craftable from one diamond. */
    public static final Item RELIC_CORE = new Item(new Item.Properties().rarity(Rarity.UNCOMMON));

    public static final Item WAYFARERS_ANCHOR = new WayfarersAnchorItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final Item HEART_OF_SINGULARITY = new HeartOfSingularityItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item SEAL_OF_A_HUNDRED_BLADES = new SealOfAHundredBladesItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item AEGIS_OF_THE_UNBROKEN = new AegisOfTheUnbrokenItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item STORMCALLERS_SIGIL = new StormcallersSigilItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item ARC_OF_THE_DAWN = new ArcOfTheDawnItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item VEINSEEKERS_EYE = new VeinseekersEyeItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE));

    public static final Item EYE_OF_THE_ABYSS = new EyeOfTheAbyssItem(
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));

    public static final Item ASCENSION_ALTAR = new BlockItem(ModBlocks.ASCENSION_ALTAR,
            new Item.Properties().rarity(Rarity.RARE));

    private ModItems() {
    }
}