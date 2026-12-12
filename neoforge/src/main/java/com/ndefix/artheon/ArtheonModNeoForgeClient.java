package com.ndefix.artheon;

import com.ndefix.artheon.client.ArtifactKeyMappings;
import com.ndefix.artheon.client.render.AegisDomeRenderer;
import com.ndefix.artheon.client.render.BladeSealRenderer;
import com.ndefix.artheon.client.render.FallingBladeRenderer;
import com.ndefix.artheon.client.render.SingularityRenderer;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/** Client-only NeoForge wiring. Only ever loaded when running on the physical client. */
final class ArtheonModNeoForgeClient {

    private ArtheonModNeoForgeClient() {
    }

    static void init(IEventBus modEventBus) {
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(ArtheonModNeoForgeClient::onClientTick);
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterRenderers);
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ArtifactKeyMappings.ACTIVATE);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        if (ArtifactKeyMappings.pollActivation(Minecraft.getInstance())) {
            PacketDistributor.sendToServer(ActivateArtifactPayload.INSTANCE);
        }
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SINGULARITY, SingularityRenderer::new);
        event.registerEntityRenderer(ModEntities.BLADE_SEAL, BladeSealRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLING_BLADE, FallingBladeRenderer::new);
        event.registerEntityRenderer(ModEntities.AEGIS_DOME, AegisDomeRenderer::new);
    }
}