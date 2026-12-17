package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.aegis.AegisSpawner;
import com.ndefix.artheon.aegis.AegisStats;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactTooltip;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.client.ClientLevelAccess;
import com.ndefix.artheon.singularity.SingularityStats;
import com.ndefix.artheon.teleport.AnchorEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import java.util.Optional;
import com.ndefix.artheon.artifact.TooltipIcon;

import java.util.List;

/** Aegis of the Unbroken. Works only from the artifact slot, like every artifact of the mod. */
public class AegisOfTheUnbrokenItem extends Item implements SlotActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".aegis_of_the_unbroken.";
    private static final String TOOLTIP = "tooltip." + Constants.MOD_ID + ".aegis_of_the_unbroken.";

    public AegisOfTheUnbrokenItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable(MESSAGE + "use_slot_hint",
                    Component.keybind(ArtifactActivation.KEY_TRANSLATION)).withStyle(ChatFormatting.YELLOW), true);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public boolean activateFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack) {
        long now = level.getGameTime();

        int remaining = ArtifactCooldown.remaining(stack, now, AegisStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        AegisSpawner.Result result = AegisSpawner.trySpawn(level, player);
        if (!result.isSuccess()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return true;
        }

        // Cooldown starts at activation and only after the dome was raised.
        ArtifactCooldown.start(player, this, stack, now, AegisStats.COOLDOWN_TICKS);
        return true;
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return SingularityStats.COOLDOWN_TICKS;
    }

    @Override
    public ChatFormatting accent() {
        return ChatFormatting.AQUA;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return ArtifactTooltip.banner(ChatFormatting.AQUA);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        tooltip.add(Component.translatable(TOOLTIP + "description",
                Component.keybind(ArtifactActivation.KEY_TRANSLATION)).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable(TOOLTIP + "effect").withStyle(ChatFormatting.AQUA));

        Level level = null;
        try {
            level = ClientLevelAccess.get();
        } catch (LinkageError ignored) {
            // Client classes unavailable (tooltip requested on a dedicated server): skip the cooldown line.
        }
        if (level != null) {
            int remaining = ArtifactCooldown.remaining(stack, level.getGameTime(), AegisStats.COOLDOWN_TICKS);
            if (remaining > 0) {
                tooltip.add(Component.translatable(TOOLTIP + "cooldown", ArtifactCooldown.format(remaining))
                        .withStyle(ChatFormatting.RED));
            }
        }
    }
}