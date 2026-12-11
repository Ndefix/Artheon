package com.ndefix.artheon;

import com.ndefix.artheon.client.ArtifactKeyMappings;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import com.ndefix.artheon.client.render.SingularityRenderer;
import com.ndefix.artheon.registry.ModEntities;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;

public class ArtheonModFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {

        EntityRendererRegistry.register(ModEntities.SINGULARITY, SingularityRenderer::new);
        KeyBindingHelper.registerKeyBinding(ArtifactKeyMappings.ACTIVATE);

        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (ArtifactKeyMappings.pollActivation(minecraft)) {
                ClientPlayNetworking.send(ActivateArtifactPayload.INSTANCE);
            }
        });
    }
}