package com.ndefix.artheon;

import com.ndefix.artheon.altar.AltarMenu;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.loot.FabricChestLoot;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.network.ReleaseArtifactPayload;
import com.ndefix.artheon.network.VeinPulsePayload;
import com.ndefix.artheon.registry.ModRegistries;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public class ArtheonModFabric implements ModInitializer {

    @Override
    public void onInitialize() {

        Constants.LOG.info("Hello Fabric world!");

        // Blocks first: the altar's BlockItem refers to its block.
        ModRegistries.registerBlocks((id, block) -> Registry.register(BuiltInRegistries.BLOCK, id, block));
        ModRegistries.registerDataComponents((id, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type));
        ModRegistries.registerItems((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));

        ModRegistries.registerEntityTypes((id, type) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type));

        ModRegistries.registerMenuTypes(new MenuType<>(AltarMenu::new, FeatureFlags.DEFAULT_FLAGS),
                (id, type) -> Registry.register(BuiltInRegistries.MENU, id, type));

        ModRegistries.registerCreativeTabs(FabricItemGroup::builder,
                (id, tab) -> Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab));

        // Networking: the payload type must be registered on both sides, the receiver only on the server.
        PayloadTypeRegistry.playC2S().register(ActivateArtifactPayload.TYPE, ActivateArtifactPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ActivateArtifactPayload.TYPE,
                (payload, context) -> ArtifactActivation.handle(context.player()));

        PayloadTypeRegistry.playC2S().register(ReleaseArtifactPayload.TYPE, ReleaseArtifactPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ReleaseArtifactPayload.TYPE,
                (payload, context) -> ArtifactActivation.handleRelease(context.player(), payload.cancelled()));

        PayloadTypeRegistry.playS2C().register(VeinPulsePayload.TYPE, VeinPulsePayload.STREAM_CODEC);

        FabricChestLoot.register();

        CommonClass.init();
    }
}