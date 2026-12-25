package com.ndefix.artheon;

import com.ndefix.artheon.altar.AltarMenu;
import com.ndefix.artheon.client.ArtifactKeyMappings;
import com.ndefix.artheon.client.render.*;
import com.ndefix.artheon.client.screen.AltarScreen;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.network.VeinPulsePayload;
import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.registry.ModMenus;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import com.ndefix.artheon.artifact.ArtifactBanner;
import com.ndefix.artheon.client.ArtifactBannerTooltip;
import net.fabricmc.fabric.api.client.rendering.v1.TooltipComponentCallback;
import net.minecraft.client.gui.screens.MenuScreens;
import com.ndefix.artheon.network.ReleaseArtifactPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.ndefix.artheon.client.VeinHighlights;
import com.ndefix.artheon.network.VeinPulsePayload;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;


public class ArtheonModFabricClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {



        EntityRendererRegistry.register(ModEntities.SINGULARITY, SingularityRenderer::new);
        EntityRendererRegistry.register(ModEntities.BLADE_SEAL, BladeSealRenderer::new);
        EntityRendererRegistry.register(ModEntities.FALLING_BLADE, FallingBladeRenderer::new);
        EntityRendererRegistry.register(ModEntities.AEGIS_DOME, AegisDomeRenderer::new);
        EntityRendererRegistry.register(ModEntities.STORM_ARC, StormArcRenderer::new);
        EntityRendererRegistry.register(ModEntities.DAWN_BOW, DawnBowRenderer::new);
        EntityRendererRegistry.register(ModEntities.DAWN_ARROW, DawnArrowRenderer::new);
        EntityRendererRegistry.register(ModEntities.ASCENSION_EFFECT, AscensionEffectRenderer::new);
        EntityRendererRegistry.register(ModEntities.ABYSS_EYE, AbyssEyeRenderer::new);
        EntityRendererRegistry.register(ModEntities.ABYSS_BEAM, AbyssBeamRenderer::new);

        KeyBindingHelper.registerKeyBinding(ArtifactKeyMappings.ACTIVATE);

        // Explicit generics: the compiler cannot infer them for this method.
        MenuScreens.<AltarMenu, AltarScreen>register(ModMenus.altar(), AltarScreen::new);

        TooltipComponentCallback.EVENT.register(data ->
                data instanceof ArtifactBanner banner ? new ArtifactBannerTooltip(banner) : null);

        ClientTickEvents.END_CLIENT_TICK.register(minecraft -> {
            if (ArtifactKeyMappings.pollActivation(minecraft)) {
                ClientPlayNetworking.send(ActivateArtifactPayload.INSTANCE);
            }
            ReleaseArtifactPayload release = ArtifactKeyMappings.pollRelease(minecraft);
            if (release != null) {
                ClientPlayNetworking.send(release);
            }
        });

        ClientPlayNetworking.registerGlobalReceiver(VeinPulsePayload.TYPE,
                (payload, context) -> VeinHighlights.start(payload));

        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> {
            PoseStack poseStack = context.matrixStack();
            if (poseStack != null) {
                VeinHighlightRenderer.render(poseStack, context.camera().getPosition());
            }
        });
    }
}