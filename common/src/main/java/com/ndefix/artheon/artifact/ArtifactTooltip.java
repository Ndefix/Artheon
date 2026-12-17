package com.ndefix.artheon.artifact;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.client.ClientLevelAccess;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Shared tooltip layout of every artifact, so all artifacts look the same and the numbers come from the
 * *Stats classes instead of being typed into the language file. All translation keys passed to the methods
 * below are relative to "tooltip.artheon.".
 */
public final class ArtifactTooltip {

    private static final String PREFIX = "tooltip." + Constants.MOD_ID + ".";
    /** Escaped on purpose, so the result does not depend on the source file encoding. */
    private static final String BULLET = "\u2022 ";

    private ArtifactTooltip() {
    }

    /**
     * Value for Item#getTooltipImage: the divider under the item name, tinted with the accent colour.
     * Drawn by the client class ArtifactBannerTooltip, which each loader registers on startup.
     */
    public static Optional<TooltipComponent> banner(ChatFormatting accent) {
        Integer color = accent.getColor();
        return Optional.of(new ArtifactBanner(color != null ? color : 0xFFFFFF));
    }

    /** The activation key, highlighted. Pass it as the first argument of any line that contains "%s". */
    public static MutableComponent activationKey() {
        return Component.keybind(ArtifactActivation.KEY_TRANSLATION).withStyle(ChatFormatting.YELLOW);
    }

    /** Line under the item name. */
    public static void header(List<Component> tooltip) {
        tooltip.add(Component.translatable(PREFIX + "artifact").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void blank(List<Component> tooltip) {
        tooltip.add(Component.empty());
    }

    /** "Works only from the artifact slot" plus the item specific usage lines. Each line receives the key as %s. */
    public static void description(List<Component> tooltip, String... lineKeys) {
        blank(tooltip);
        tooltip.add(Component.translatable(PREFIX + "slot_only").withStyle(ChatFormatting.GRAY));
        for (String key : lineKeys) {
            tooltip.add(Component.translatable(PREFIX + key, activationKey()).withStyle(ChatFormatting.GRAY));
        }
    }

    /** Short effect description in the accent colour of the artifact. Keep every line short; tooltips do not wrap. */
    public static void effect(List<Component> tooltip, ChatFormatting accent, String... lineKeys) {
        blank(tooltip);
        for (String key : lineKeys) {
            tooltip.add(Component.translatable(PREFIX + key).withStyle(accent));
        }
    }

    /** One "• Label: value" line. The translation must contain one %s, the value is drawn in white. */
    public static void stat(List<Component> tooltip, ChatFormatting accent, String key, Component value) {
        tooltip.add(Component.literal(BULLET).withStyle(accent)
                .append(Component.translatable(PREFIX + key, value.copy().withStyle(ChatFormatting.WHITE))
                        .withStyle(ChatFormatting.GRAY)));
    }

    /** Same as above, but with an icon instead of the bullet. */
    public static void stat(List<Component> tooltip, ChatFormatting accent, TooltipIcon icon, String key, Component value) {
        // The empty parent keeps the icon font away from the space and the text (children inherit the parent style).
        tooltip.add(Component.empty()
                .append(icon.component(accent))
                .append(Component.literal(" "))
                .append(Component.translatable(PREFIX + key, value.copy().withStyle(ChatFormatting.WHITE))
                        .withStyle(ChatFormatting.GRAY)));
    }

    public static void cooldownStat(List<Component> tooltip, ChatFormatting accent, int totalTicks) {
        stat(tooltip, accent, TooltipIcon.COOLDOWN, "stat.cooldown", Component.literal(ArtifactCooldown.format(totalTicks)));
    }

    public static MutableComponent blocks(double amount) {
        return Component.translatable(PREFIX + "unit.blocks", number(amount));
    }

    public static MutableComponent seconds(int ticks) {
        return Component.translatable(PREFIX + "unit.seconds", number(ticks / 20.0));
    }

    /** Red "Recharging" line, only while the stack is on cooldown. Client side; safe to call on a dedicated server. */
    public static void recharging(List<Component> tooltip, ItemStack stack, int totalTicks) {
        Level level = null;
        try {
            level = ClientLevelAccess.get();
        } catch (LinkageError ignored) {
            // Client classes unavailable (tooltip requested on a dedicated server): skip the cooldown line.
        }
        if (level == null) {
            return;
        }
        int remaining = ArtifactCooldown.remaining(stack, level.getGameTime(), totalTicks);
        if (remaining > 0) {
            blank(tooltip);
            tooltip.add(Component.translatable(PREFIX + "recharging", ArtifactCooldown.format(remaining))
                    .withStyle(ChatFormatting.RED));
        }
    }

    private static String number(double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.1f", value);
    }
}