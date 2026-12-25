package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactTooltip;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.artifact.TooltipIcon;
import com.ndefix.artheon.eye.AbyssEyeSpawner;
import com.ndefix.artheon.eye.AbyssEyeStats;
import com.ndefix.artheon.teleport.AnchorEffects;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Eye of the Abyss. Works only from the artifact slot, like every artifact of the mod. */
public class EyeOfTheAbyssItem extends Item implements SlotActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".eye_of_the_abyss.";
    private static final ChatFormatting ACCENT = ChatFormatting.DARK_PURPLE;

    public EyeOfTheAbyssItem(Properties properties) {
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

        int remaining = ArtifactCooldown.remaining(stack, now, AbyssEyeStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        AbyssEyeSpawner.Result result = AbyssEyeSpawner.trySpawn(level, player, activeTicks(stack),
                Ascension.isAscended(stack));
        if (!result.isSuccess()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return true;
        }

        // Cooldown starts at activation and only after the eye was summoned.
        ArtifactCooldown.start(player, this, stack, now, AbyssEyeStats.COOLDOWN_TICKS);
        return true;
    }

    private static int activeTicks(ItemStack stack) {
        return AbyssEyeStats.ACTIVE_TICKS + 20 * (int) UpgradeEffects.total(stack, UpgradeStat.DURATION);
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return AbyssEyeStats.COOLDOWN_TICKS;
    }

    @Override
    public ChatFormatting accent() {
        return ACCENT;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return ArtifactTooltip.banner(ACCENT);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        ArtifactTooltip.header(tooltip);
        ArtifactTooltip.description(tooltip, "eye_of_the_abyss.description");
        ArtifactTooltip.effect(tooltip, ACCENT, "eye_of_the_abyss.effect.1", "eye_of_the_abyss.effect.2");

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DAMAGE, "stat.damage",
                Component.literal(Integer.toString(Math.round(AbyssEyeStats.BEAM_DAMAGE))));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RANGE, "stat.range", ArtifactTooltip.blocks(AbyssEyeStats.RANGE));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DURATION, "stat.duration",
                ArtifactTooltip.seconds(activeTicks(stack)));
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, AbyssEyeStats.COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, AbyssEyeStats.COOLDOWN_TICKS);
    }
}
