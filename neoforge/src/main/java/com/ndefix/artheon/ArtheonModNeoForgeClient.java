package com.ndefix.artheon;

import com.ndefix.artheon.client.ArtifactKeyMappings;
import com.ndefix.artheon.client.render.*;
import com.ndefix.artheon.client.screen.AltarScreen;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.network.ReleaseArtifactPayload;
import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.registry.ModMenus;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import com.ndefix.artheon.artifact.ArtifactBanner;
import com.ndefix.artheon.client.ArtifactBannerTooltip;

/** Client-only NeoForge wiring. Only ever loaded when running on the physical client. */
final class ArtheonModNeoForgeClient {

    private ArtheonModNeoForgeClient() {
    }

    static void init(IEventBus modEventBus) {
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterKeyMappings);
        NeoForge.EVENT_BUS.addListener(ArtheonModNeoForgeClient::onClientTick);
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterRenderers);
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterTooltipComponents);
        modEventBus.addListener(ArtheonModNeoForgeClient::onRegisterMenuScreens);
        NeoForge.EVENT_BUS.addListener(ArtheonModNeoForgeClient::onRenderLevel);
    }

    private static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(ArtifactKeyMappings.ACTIVATE);
    }

    private static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (ArtifactKeyMappings.pollActivation(minecraft)) {
            PacketDistributor.sendToServer(ActivateArtifactPayload.INSTANCE);
        }
        ReleaseArtifactPayload release = ArtifactKeyMappings.pollRelease(minecraft);
        if (release != null) {
            PacketDistributor.sendToServer(release);
        }
    }

    private static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.SINGULARITY, SingularityRenderer::new);
        event.registerEntityRenderer(ModEntities.BLADE_SEAL, BladeSealRenderer::new);
        event.registerEntityRenderer(ModEntities.FALLING_BLADE, FallingBladeRenderer::new);
        event.registerEntityRenderer(ModEntities.AEGIS_DOME, AegisDomeRenderer::new);
        event.registerEntityRenderer(ModEntities.STORM_ARC, StormArcRenderer::new);
        event.registerEntityRenderer(ModEntities.DAWN_BOW, DawnBowRenderer::new);
        event.registerEntityRenderer(ModEntities.DAWN_ARROW, DawnArrowRenderer::new);
        event.registerEntityRenderer(ModEntities.ASCENSION_EFFECT, AscensionEffectRenderer::new);
        event.registerEntityRenderer(ModEntities.ABYSS_EYE, AbyssEyeRenderer::new);
        event.registerEntityRenderer(ModEntities.ABYSS_BEAM, AbyssBeamRenderer::new);
    }

    private static void onRegisterTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(ArtifactBanner.class, ArtifactBannerTooltip::new);
    }

    private static void onRegisterMenuScreens(RegisterMenuScreensEvent event) {
        event.register(ModMenus.altar(), AltarScreen::new);
    }

    private static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_PARTICLES) {
            VeinHighlightRenderer.render(event.getPoseStack(), event.getCamera().getPosition());
        }
    }

}