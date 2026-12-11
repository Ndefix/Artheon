package com.ndefix.artheon;

import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.registry.ModRegistries;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.CreativeModeTabs;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;

public class ArtheonModFabric implements ModInitializer {

    @Override
    public void onInitialize() {

        Constants.LOG.info("Hello Fabric world!");

        ModRegistries.registerDataComponents((id, type) -> Registry.register(BuiltInRegistries.DATA_COMPONENT_TYPE, id, type));
        ModRegistries.registerItems((id, item) -> Registry.register(BuiltInRegistries.ITEM, id, item));

        ModRegistries.registerEntityTypes((id, type) -> Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type));

        ModRegistries.registerCreativeTabs(FabricItemGroup::builder,
                (id, tab) -> Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id, tab));

        // Networking: the payload type must be registered on both sides, the receiver only on the server.
        PayloadTypeRegistry.playC2S().register(ActivateArtifactPayload.TYPE, ActivateArtifactPayload.STREAM_CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ActivateArtifactPayload.TYPE,
                (payload, context) -> ArtifactActivation.handle(context.player()));

        CommonClass.init();
    }
}