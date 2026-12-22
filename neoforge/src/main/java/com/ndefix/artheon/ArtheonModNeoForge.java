package com.ndefix.artheon;

import com.ndefix.artheon.altar.AltarMenu;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.client.VeinHighlights;
import com.ndefix.artheon.network.ActivateArtifactPayload;
import com.ndefix.artheon.network.ReleaseArtifactPayload;
import com.ndefix.artheon.network.VeinPulsePayload;
import com.ndefix.artheon.registry.ModRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(Constants.MOD_ID)
public class ArtheonModNeoForge {

    public ArtheonModNeoForge(IEventBus eventBus, Dist dist) {

        Constants.LOG.info("Hello NeoForge world!");

        eventBus.addListener(ArtheonModNeoForge::onRegister);
        eventBus.addListener(ArtheonModNeoForge::onRegisterPayloads);

        // Client classes are touched only inside this branch, so a dedicated server never loads them.
        if (dist.isClient()) {
            ArtheonModNeoForgeClient.init(eventBus);
        }

        CommonClass.init();
    }

    private static void onRegister(RegisterEvent event) {

        event.register(Registries.ENTITY_TYPE,
                helper -> ModRegistries.registerEntityTypes((id, type) -> helper.register(id, type)));

        event.register(Registries.BLOCK,
                helper -> ModRegistries.registerBlocks((id, block) -> helper.register(id, block)));
        event.register(Registries.MENU,
                helper -> ModRegistries.registerMenuTypes(new MenuType<>(AltarMenu::new, FeatureFlags.DEFAULT_FLAGS),
                        (id, type) -> helper.register(id, type)));

        event.register(Registries.DATA_COMPONENT_TYPE,
                helper -> ModRegistries.registerDataComponents((id, type) -> helper.register(id, type)));
        event.register(Registries.ITEM,
                helper -> ModRegistries.registerItems((id, item) -> helper.register(id, item)));
        event.register(Registries.CREATIVE_MODE_TAB,
                helper -> ModRegistries.registerCreativeTabs(CreativeModeTab::builder,
                        (id, tab) -> helper.register(id, tab)));
    }



    private static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {

        // The argument is the network protocol version. Increase it when the packet format changes.
        PayloadRegistrar registrar = event.registrar("2");
        registrar.playToServer(ActivateArtifactPayload.TYPE, ActivateArtifactPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ArtifactActivation.handle(player);
                    }
                });
        registrar.playToClient(VeinPulsePayload.TYPE, VeinPulsePayload.STREAM_CODEC,
                (payload, context) -> VeinHighlights.start(payload));
        registrar.playToServer(ReleaseArtifactPayload.TYPE, ReleaseArtifactPayload.STREAM_CODEC,
                (payload, context) -> {
                    if (context.player() instanceof ServerPlayer player) {
                        ArtifactActivation.handleRelease(player, payload.cancelled());
                    }
                });
    }
}