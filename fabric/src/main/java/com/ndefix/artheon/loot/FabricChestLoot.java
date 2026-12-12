package com.ndefix.artheon.loot;

import com.ndefix.artheon.Constants;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.entries.NestedLootTable;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

import java.util.HashSet;
import java.util.Set;

/**
 * Fabric side of the Relic Core chest loot. The drop chances live in the shared loot tables
 * (data/artheon/loot_table/inject/*.json); this class only decides which vanilla chests get a reference to them.
 * NeoForge does the same through global loot modifiers (neoforge/src/main/resources/data/...).
 * When you add a structure here, add its id to the matching modifier JSON on NeoForge as well.
 */
public final class FabricChestLoot {

    private static final ResourceKey<LootTable> COMMON_TABLE =
            ResourceKey.create(Registries.LOOT_TABLE, Constants.id("inject/relic_core_common"));
    private static final ResourceKey<LootTable> RICH_TABLE =
            ResourceKey.create(Registries.LOOT_TABLE, Constants.id("inject/relic_core_rich"));

    private static final Set<ResourceLocation> COMMON_CHESTS = chests(
            "abandoned_mineshaft", "simple_dungeon", "desert_pyramid", "jungle_temple", "shipwreck_treasure",
            "buried_treasure", "pillager_outpost", "ruined_portal", "stronghold_corridor", "stronghold_crossing",
            "stronghold_library");

    private static final Set<ResourceLocation> RICH_CHESTS = chests(
            "ancient_city", "bastion_treasure", "end_city_treasure", "woodland_mansion", "trial_chambers/reward");

    private FabricChestLoot() {
    }

    public static void register() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            ResourceLocation id = key.location();
            if (COMMON_CHESTS.contains(id)) {
                addPool(tableBuilder, COMMON_TABLE);
            } else if (RICH_CHESTS.contains(id)) {
                addPool(tableBuilder, RICH_TABLE);
            }
        });
    }

    /** One extra pool that rolls the shared table once; the table itself decides whether anything drops. */
    private static void addPool(LootTable.Builder tableBuilder, ResourceKey<LootTable> injected) {
        tableBuilder.withPool(LootPool.lootPool()
                .setRolls(ConstantValue.exactly(1.0F))
                .add(NestedLootTable.lootTableReference(injected)));
    }

    private static Set<ResourceLocation> chests(String... names) {
        Set<ResourceLocation> ids = new HashSet<>();
        for (String name : names) {
            ids.add(ResourceLocation.withDefaultNamespace("chests/" + name));
        }
        return Set.copyOf(ids);
    }
}