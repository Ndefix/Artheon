package com.ndefix.artheon.artifact;

import com.ndefix.artheon.Constants;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;

/**
 * Generic stat icons, drawn through the bitmap font assets/artheon/font/tooltip_icons.json.
 * The ORDER MUST MATCH the atlas textures/font/tooltip_icons.png (left to right, top to bottom, 4 per row)
 * and the "chars" rows of the font json. Append new icons at the end.
 */
public enum TooltipIcon {
    RADIUS,
    DURATION,
    COOLDOWN,
    DAMAGE,
    RANGE,
    COUNT,
    BOLT,
    LOCATION;

    private static final ResourceLocation FONT = Constants.id("tooltip_icons");
    private static final int FIRST_CODEPOINT = 0xE000;

    /** The icon glyph in the given colour. Never append text to it directly: children inherit the icon font. */
    public MutableComponent component(ChatFormatting color) {
        return Component.literal(String.valueOf((char) (FIRST_CODEPOINT + ordinal())))
                .withStyle(style -> style.withFont(FONT).withColor(color));
    }
}