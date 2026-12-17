package com.ndefix.artheon.artifact;

import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** Data of the tooltip banner (divider under the item name). Common-safe: the drawing lives in client code. */
public record ArtifactBanner(int rgb) implements TooltipComponent {
}