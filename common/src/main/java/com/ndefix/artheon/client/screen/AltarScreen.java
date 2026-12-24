package com.ndefix.artheon.client.screen;

import com.ndefix.artheon.altar.AltarLayout;
import com.ndefix.artheon.altar.AltarMenu;
import com.ndefix.artheon.altar.AltarStats;
import com.ndefix.artheon.component.ArtifactUpgrades;
import com.mojang.blaze3d.systems.RenderSystem;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.upgrade.UpgradeBranch;
import com.ndefix.artheon.upgrade.UpgradeTrees;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Client-only. Cosmic blue-gold altar screen, drawn entirely in code (no textures): gradient sky, twinkling stars,
 * gold frame. The tree is built from UpgradeTrees: one column per branch, one node per level, scrollable when a
 * branch has more levels than fit. It only sends button ids; the server (AltarMenu) validates everything.
 * Never reference from server-side code.
 */
public class AltarScreen extends AbstractContainerScreen<AltarMenu> {

    private static final int GOLD = 0xFFE2B33C;
    private static final int GOLD_LIGHT = 0xFFFFE08A;
    private static final int GOLD_DARK = 0xFF7C5A12;
    private static final int OUTLINE = 0xFF2A1A04;
    private static final int PANEL = 0xFF0A1236;
    private static final int LINE_DIM = 0xFF2C3A7A;
    private static final int TEXT_GOLD = 0xFFF5D77A;
    private static final int TEXT_BLUE = 0xFFA8D8FF;

    private static final int NODE_SIZE = 20;
    private static final int NODE_STEP = 24;
    /** Height reserved above the first node for the branch name. */
    private static final int TITLE_ROW = 12;
    /** Above the item model, so overlays and text are not hidden by the depth buffer. */
    private static final float Z_OVER = 200.0F;
    private static final long FLASH_MS = 600L;

    private static final int STAR_COUNT = 90;
    private static final int[] STAR_X = new int[STAR_COUNT];
    private static final int[] STAR_Y = new int[STAR_COUNT];
    private static final int[] STAR_SIZE = new int[STAR_COUNT];
    private static final int[] STAR_COLOR = new int[STAR_COUNT];
    private static final float[] STAR_PHASE = new float[STAR_COUNT];

    static {
        // Fixed seed: the sky looks the same every time the screen opens.
        Random random = new Random(0xA27E0L);
        int[] palette = {0xCFE3FF, 0xFFD98A, 0xB9A6FF};
        for (int i = 0; i < STAR_COUNT; i++) {
            STAR_X[i] = 5 + random.nextInt(AltarLayout.WIDTH - 10);
            STAR_Y[i] = 5 + random.nextInt(AltarLayout.HEIGHT - 10);
            STAR_SIZE[i] = random.nextInt(6) == 0 ? 2 : 1;
            STAR_COLOR[i] = palette[random.nextInt(palette.length)];
            STAR_PHASE[i] = random.nextFloat() * Mth.TWO_PI;
        }
    }

    private record NodeRef(int branch, int level) {
    }

    private float scroll;
    private Item trackedItem;
    private int[] lastLevels = new int[0];
    private long[] flashStart = new long[0];
    private int[] flashLevel = new int[0];

    public AltarScreen(AltarMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = AltarLayout.WIDTH;
        this.imageHeight = AltarLayout.HEIGHT;
    }

    // ------------------------------------------------------------------------------------------------------
    // Data helpers
    // ------------------------------------------------------------------------------------------------------

    private List<UpgradeBranch> branches() {
        ItemStack artifact = this.menu.getArtifact();
        return artifact.isEmpty() ? List.of() : UpgradeTrees.branchesOf(artifact.getItem());
    }

    private int levelOf(UpgradeBranch branch) {
        ArtifactUpgrades upgrades = this.menu.getArtifact()
                .getOrDefault(ModDataComponents.ARTIFACT_UPGRADES, ArtifactUpgrades.EMPTY);
        return Math.min(upgrades.level(branch.id()), branch.maxLevel());
    }

    /** Resets scroll and flash state when the artifact changes, and starts a flash when a level goes up. */
    private void trackUpgrades() {
        ItemStack artifact = this.menu.getArtifact();
        Item item = artifact.isEmpty() ? null : artifact.getItem();
        List<UpgradeBranch> branches = branches();
        if (item != trackedItem || lastLevels.length != branches.size()) {
            trackedItem = item;
            scroll = 0.0F;
            lastLevels = new int[branches.size()];
            flashStart = new long[branches.size()];
            flashLevel = new int[branches.size()];
            for (int i = 0; i < branches.size(); i++) {
                lastLevels[i] = levelOf(branches.get(i));
            }
            return;
        }
        for (int i = 0; i < branches.size(); i++) {
            int level = levelOf(branches.get(i));
            if (level > lastLevels[i]) {
                flashStart[i] = Util.getMillis();
                flashLevel[i] = level;
            }
            lastLevels[i] = level;
        }
    }

    private boolean canExchange() {
        return this.minecraft != null && this.minecraft.player != null
                && this.minecraft.player.experienceLevel >= AltarStats.LEVELS_PER_STARDUST
                && this.menu.getStardust() < AltarStats.MAX_STARDUST;
    }

    private boolean canBuy(NodeRef node) {
        UpgradeBranch branch = branches().get(node.branch());
        return levelOf(branch) + 1 == node.level() && this.menu.getStardust() >= branch.costOf(node.level());
    }

    // ------------------------------------------------------------------------------------------------------
    // Layout helpers
    // ------------------------------------------------------------------------------------------------------

    private int columnX(int index, int count) {
        int spacing = Math.min(70, (AltarLayout.WIDTH - 24) / count);
        return this.leftPos + AltarLayout.WIDTH / 2 + Math.round((index - (count - 1) / 2.0F) * spacing);
    }

    private int nodeY(int level) {
        return this.topPos + AltarLayout.VIEW_TOP + TITLE_ROW + (level - 1) * NODE_STEP - Math.round(this.scroll);
    }

    private float maxScroll(List<UpgradeBranch> branches) {
        int levels = 0;
        for (UpgradeBranch branch : branches) {
            levels = Math.max(levels, branch.maxLevel());
        }
        int content = TITLE_ROW + levels * NODE_STEP - (NODE_STEP - NODE_SIZE);
        return Math.max(0, content - (AltarLayout.VIEW_BOTTOM - AltarLayout.VIEW_TOP));
    }

    private boolean inView(double mouseX, double mouseY) {
        return mouseX >= this.leftPos + 4 && mouseX < this.leftPos + AltarLayout.WIDTH - 4
                && mouseY >= this.topPos + AltarLayout.VIEW_TOP && mouseY < this.topPos + AltarLayout.VIEW_BOTTOM;
    }

    private NodeRef nodeAt(double mouseX, double mouseY) {
        if (!inView(mouseX, mouseY)) {
            return null;
        }
        List<UpgradeBranch> branches = branches();
        for (int i = 0; i < branches.size(); i++) {
            int x = columnX(i, branches.size()) - NODE_SIZE / 2;
            if (mouseX < x || mouseX >= x + NODE_SIZE) {
                continue;
            }
            for (int level = 1; level <= branches.get(i).maxLevel(); level++) {
                int y = nodeY(level);
                if (mouseY >= y && mouseY < y + NODE_SIZE) {
                    return new NodeRef(i, level);
                }
            }
        }
        return null;
    }

    private boolean overExchangeButton(double mouseX, double mouseY) {
        int x = this.leftPos + AltarLayout.BUTTON_X;
        int y = this.topPos + AltarLayout.BUTTON_Y;
        return mouseX >= x && mouseX < x + AltarLayout.BUTTON_W && mouseY >= y && mouseY < y + AltarLayout.BUTTON_H;
    }

    // ------------------------------------------------------------------------------------------------------
    // Rendering
    // ------------------------------------------------------------------------------------------------------

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        this.renderTooltip(g, mouseX, mouseY);
        if (overExchangeButton(mouseX, mouseY)) {
            g.renderComponentTooltip(this.font, exchangeTooltip(), mouseX, mouseY);
            return;
        }
        if (overAscension(mouseX, mouseY)) {
            g.renderComponentTooltip(this.font, ascensionTooltip(), mouseX, mouseY);
            return;
        }
        NodeRef node = nodeAt(mouseX, mouseY);
        if (node != null) {
            g.renderComponentTooltip(this.font, nodeTooltip(node), mouseX, mouseY);
        }
    }

    /** The title and the "Inventory" label are drawn by renderBg in the altar style. */
    @Override
    protected void renderLabels(GuiGraphics g, int mouseX, int mouseY) {
    }

    @Override
    protected void renderBg(GuiGraphics g, float partialTick, int mouseX, int mouseY) {
        trackUpgrades();
        long now = Util.getMillis();
        int x0 = this.leftPos;
        int y0 = this.topPos;
        int x1 = x0 + this.imageWidth;
        int y1 = y0 + this.imageHeight;

        drawBackdrop(g, x0, y0, x1, y1, now);
        drawFrame(g, x0, y0, x1, y1);
        drawHeader(g, mouseX, mouseY);
        drawSlotFrames(g);
        drawTree(g, mouseX, mouseY, now);
    }

    private static void drawBackdrop(GuiGraphics g, int x0, int y0, int x1, int y1, long now) {
        g.fillGradient(x0, y0, x1, y1, 0xFF060A22, 0xFF1B0F3F);
        // Soft nebula bands.
        g.fillGradient(x0, y0 + 30, x1, y0 + 100, 0x002F55FF, 0x482F55FF);
        g.fillGradient(x0, y0 + 100, x1, y0 + 170, 0x482F55FF, 0x002F55FF);
        g.fillGradient(x0, y0 + 150, x1, y0 + 215, 0x007A3CFF, 0x387A3CFF);

        double time = (now % 3_600_000L) / 1000.0;
        for (int i = 0; i < STAR_COUNT; i++) {
            float twinkle = 0.55F + 0.45F * Mth.sin((float) (time * (0.8 + (i % 5) * 0.35) + STAR_PHASE[i]));
            int alpha = Mth.clamp((int) (twinkle * 255.0F), 0, 255);
            int sx = x0 + STAR_X[i];
            int sy = y0 + STAR_Y[i];
            g.fill(sx, sy, sx + STAR_SIZE[i], sy + STAR_SIZE[i], (alpha << 24) | STAR_COLOR[i]);
        }
    }

    private static void drawFrame(GuiGraphics g, int x0, int y0, int x1, int y1) {
        border(g, x0, y0, x1, y1, 1, OUTLINE);
        border(g, x0 + 1, y0 + 1, x1 - 1, y1 - 1, 2, GOLD);
        g.fill(x0 + 1, y0 + 1, x1 - 1, y0 + 2, GOLD_LIGHT);
        g.fill(x0 + 1, y0 + 1, x0 + 2, y1 - 1, GOLD_LIGHT);
        border(g, x0 + 3, y0 + 3, x1 - 3, y1 - 3, 1, GOLD_DARK);
        border(g, x0 + 4, y0 + 4, x1 - 4, y1 - 4, 1, 0xFF03051A);

        ornament(g, x0 + 4, y0 + 4);
        ornament(g, x1 - 5, y0 + 4);
        ornament(g, x0 + 4, y1 - 5);
        ornament(g, x1 - 5, y1 - 5);
    }

    private static void ornament(GuiGraphics g, int cx, int cy) {
        g.fill(cx - 3, cy - 1, cx + 4, cy + 2, GOLD);
        g.fill(cx - 1, cy - 3, cx + 2, cy + 4, GOLD);
        g.fill(cx, cy, cx + 1, cy + 1, GOLD_LIGHT);
    }

    private static void border(GuiGraphics g, int x0, int y0, int x1, int y1, int thickness, int color) {
        g.fill(x0, y0, x1, y0 + thickness, color);
        g.fill(x0, y1 - thickness, x1, y1, color);
        g.fill(x0, y0 + thickness, x0 + thickness, y1 - thickness, color);
        g.fill(x1 - thickness, y0 + thickness, x1, y1 - thickness, color);
    }

    private static void divider(GuiGraphics g, int x1, int x2, int y) {
        g.fill(x1, y, x2, y + 1, GOLD_DARK);
        g.fill(x1, y + 1, x2, y + 2, 0x40FFE08A);
    }

    private static void drawStar(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx, cy - 3, cx + 1, cy + 4, color);
        g.fill(cx - 3, cy, cx + 4, cy + 1, color);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);
    }

    private void drawHeader(GuiGraphics g, int mouseX, int mouseY) {
        int x0 = this.leftPos;
        int y0 = this.topPos;
        g.drawCenteredString(this.font, this.title, x0 + AltarLayout.WIDTH / 2, y0 + AltarLayout.TITLE_Y, TEXT_GOLD);

        drawStar(g, x0 + 14, y0 + AltarLayout.BALANCE_Y + 4, TEXT_BLUE);
        g.drawString(this.font, Component.translatable("gui.artheon.altar.stardust", this.menu.getStardust()),
                x0 + 23, y0 + AltarLayout.BALANCE_Y, TEXT_BLUE, true);

        boolean enabled = canExchange();
        boolean hovered = enabled && overExchangeButton(mouseX, mouseY);
        int bx = x0 + AltarLayout.BUTTON_X;
        int by = y0 + AltarLayout.BUTTON_Y;
        int bx2 = bx + AltarLayout.BUTTON_W;
        int by2 = by + AltarLayout.BUTTON_H;
        g.fill(bx, by, bx2, by2, enabled ? GOLD : 0xFF4A4F5C);
        int top = !enabled ? 0xFF222833 : hovered ? 0xFF2A4BC8 : 0xFF1B3190;
        int bottom = !enabled ? 0xFF14171F : hovered ? 0xFF16286E : 0xFF0E1A55;
        g.fillGradient(bx + 1, by + 1, bx2 - 1, by2 - 1, top, bottom);
        Component label = hasShiftDown()
                ? Component.translatable("gui.artheon.altar.exchange_bulk", AltarStats.BULK_STARDUST)
                : Component.translatable("gui.artheon.altar.exchange");
        g.drawCenteredString(this.font, label, bx + AltarLayout.BUTTON_W / 2, by + 4, enabled ? TEXT_GOLD : 0xFF7F8794);

        divider(g, x0 + 8, x0 + AltarLayout.WIDTH - 8, y0 + AltarLayout.HEADER_LINE_Y);
        divider(g, x0 + 8, x0 + AltarLayout.WIDTH - 8, y0 + AltarLayout.VIEW_BOTTOM + 2);
    }

    private void drawSlotFrames(GuiGraphics g) {
        for (int col = 0; col < 9; col++) {
            slotFrame(g, this.leftPos + AltarLayout.INV_X + col * 18, this.topPos + AltarLayout.HOTBAR_Y);
            for (int row = 0; row < 3; row++) {
                slotFrame(g, this.leftPos + AltarLayout.INV_X + col * 18,
                        this.topPos + AltarLayout.INV_Y + row * 18);
            }
        }
    }

    /** x, y = origin of the 16x16 item area; the frame is one pixel outside it. */
    private static void slotFrame(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF6B5216);
        g.fill(x, y, x + 16, y + 16, 0xFF070C26);
        g.fill(x, y, x + 16, y + 1, 0xFF03061A);
        g.fill(x, y, x + 1, y + 16, 0xFF03061A);
    }

    private static void drawArtifactSlotFrame(GuiGraphics g, int x, int y, long now) {
        float pulse = 0.5F + 0.5F * Mth.sin((now % 6283L) / 500.0F);
        g.fill(x - 4, y - 4, x + 20, y + 20, 0x30FFD060);
        g.fill(x - 2, y - 2, x + 18, y + 18, mix(0xFFB8892A, GOLD_LIGHT, pulse));
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF070C26);
        g.fill(x, y, x + 16, y + 16, 0xFF0B1238);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 0xFF) + (((b >> 16) & 0xFF) - ((a >> 16) & 0xFF)) * t);
        int gr = (int) (((a >> 8) & 0xFF) + (((b >> 8) & 0xFF) - ((a >> 8) & 0xFF)) * t);
        int bl = (int) ((a & 0xFF) + ((b & 0xFF) - (a & 0xFF)) * t);
        return 0xFF000000 | (r << 16) | (gr << 8) | bl;
    }

    private void drawTree(GuiGraphics g, int mouseX, int mouseY, long now) {
        int slotX = this.leftPos + AltarLayout.ARTIFACT_X;
        int slotY = this.topPos + AltarLayout.ARTIFACT_Y;
        drawArtifactSlotFrame(g, slotX, slotY, now);
        drawAscension(g, mouseX, mouseY, now);

        List<UpgradeBranch> branches = branches();
        if (branches.isEmpty()) {
            boolean empty = this.menu.getArtifact().isEmpty();
            g.drawCenteredString(this.font,
                    Component.translatable(empty ? "gui.artheon.altar.insert" : "gui.artheon.altar.no_upgrades"),
                    this.leftPos + AltarLayout.WIDTH / 2, this.topPos + AltarLayout.VIEW_TOP + 30, 0xFF8FA3D9);
            return;
        }

        this.scroll = Mth.clamp(this.scroll, 0.0F, maxScroll(branches));
        int count = branches.size();
        int junction = this.topPos + AltarLayout.JUNCTION_Y;
        g.fill(slotX + 7, slotY + 18, slotX + 9, junction + 2, GOLD);
        g.fill(columnX(0, count) - 1, junction, columnX(count - 1, count) + 1, junction + 2, GOLD);

        NodeRef hover = nodeAt(mouseX, mouseY);
        g.enableScissor(this.leftPos + 4, junction + 2, this.leftPos + AltarLayout.WIDTH - 4,
                this.topPos + AltarLayout.VIEW_BOTTOM);
        for (int i = 0; i < count; i++) {
            drawBranch(g, branches.get(i), i, count, hover, now);
        }
        g.disableScissor();
    }

    private void drawBranch(GuiGraphics g, UpgradeBranch branch, int index, int count, NodeRef hover, long now) {
        int cx = columnX(index, count);
        int level = levelOf(branch);
        int scrollPx = Math.round(this.scroll);

        // Connector: dim along the whole branch, gold up to the last unlocked node.
        int lineTop = this.topPos + AltarLayout.JUNCTION_Y - scrollPx;
        g.fill(cx - 1, lineTop, cx + 1, nodeY(branch.maxLevel()) + NODE_SIZE / 2, LINE_DIM);
        if (level > 0) {
            g.fill(cx - 1, lineTop, cx + 1, nodeY(level) + NODE_SIZE / 2, GOLD);
        }

        // Branch name, as a label sitting on the connector.
        Component name = branch.name();
        int width = this.font.width(name);
        int ty = this.topPos + AltarLayout.VIEW_TOP - scrollPx + 1;
        g.fill(cx - width / 2 - 3, ty - 1, cx + (width + 1) / 2 + 3, ty + 9, GOLD_DARK);
        g.fill(cx - width / 2 - 2, ty, cx + (width + 1) / 2 + 2, ty + 8, PANEL);
        g.drawString(this.font, name, cx - width / 2, ty, TEXT_GOLD, false);

        for (int nodeLevel = 1; nodeLevel <= branch.maxLevel(); nodeLevel++) {
            int y = nodeY(nodeLevel);
            if (y + NODE_SIZE < this.topPos + AltarLayout.JUNCTION_Y || y > this.topPos + AltarLayout.VIEW_BOTTOM) {
                continue;
            }
            boolean hovered = hover != null && hover.branch() == index && hover.level() == nodeLevel;
            drawNode(g, branch, index, nodeLevel, level, cx - NODE_SIZE / 2, y, hovered, now);
        }
    }

    private void drawNode(GuiGraphics g, UpgradeBranch branch, int index, int nodeLevel, int branchLevel,
                          int x, int y, boolean hovered, long now) {
        boolean bought = branchLevel >= nodeLevel;
        boolean next = branchLevel + 1 == nodeLevel;
        boolean affordable = next && this.menu.getStardust() >= branch.costOf(nodeLevel);

        float pulse = 0.5F + 0.5F * Mth.sin((now % 6283L) / 300.0F);
        int border = bought ? GOLD
                : next ? (affordable ? mix(GOLD, 0xFFFFFFFF, pulse * 0.6F) : 0xFF7F8FC8)
                  : 0xFF29315E;
        g.fill(x, y, x + NODE_SIZE, y + NODE_SIZE, border);
        g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, bought ? 0xFF3A2C0C : PANEL);

        RenderSystem.enableBlend();
        g.blit(branch.icon(), x + 2, y + 2, 0, 0, 16, 16, 16, 16);

        g.pose().pushPose();
        g.pose().translate(0.0F, 0.0F, Z_OVER);
        if (!bought) {
            g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, next ? 0x30000000 : 0x99050A1E);
        }
        if (hovered) {
            g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, 0x30FFFFFF);
        }
        if (next) {
            String cost = Integer.toString(branch.costOf(nodeLevel));
            g.drawString(this.font, cost, x + NODE_SIZE - this.font.width(cost) - 1, y + NODE_SIZE - 9,
                    affordable ? 0xFF7CFF9A : 0xFFFF6B6B, true);
        }
        if (index < flashStart.length && flashLevel[index] == nodeLevel) {
            long elapsed = now - flashStart[index];
            if (elapsed >= 0 && elapsed < FLASH_MS) {
                float inverse = 1.0F - elapsed / (float) FLASH_MS;
                int grow = Math.round(6.0F * (1.0F - inverse * inverse));
                int alpha = Mth.clamp((int) (inverse * 255.0F), 0, 255);
                border(g, x - grow, y - grow, x + NODE_SIZE + grow, y + NODE_SIZE + grow, 1, (alpha << 24) | 0xFFE08A);
                int glow = Mth.clamp((int) (inverse * inverse * 140.0F), 0, 255);
                g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, (glow << 24) | 0xFFFFFF);
            }
        }
        g.pose().popPose();
    }

    // ------------------------------------------------------------------------------------------------------
    // Tooltips
    // ------------------------------------------------------------------------------------------------------

    private List<Component> exchangeTooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.artheon.altar.exchange.tooltip", AltarStats.LEVELS_PER_STARDUST)
                .withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("gui.artheon.altar.exchange.tooltip.bulk", AltarStats.BULK_STARDUST)
                .withStyle(ChatFormatting.GRAY));
        if (this.menu.getStardust() >= AltarStats.MAX_STARDUST) {
            lines.add(Component.translatable("gui.artheon.altar.exchange.full").withStyle(ChatFormatting.RED));
        } else if (!canExchange()) {
            lines.add(Component.translatable("gui.artheon.altar.exchange.no_xp").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    private List<Component> nodeTooltip(NodeRef node) {
        UpgradeBranch branch = branches().get(node.branch());
        int level = levelOf(branch);
        List<Component> lines = new ArrayList<>();
        lines.add(branch.name().withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        lines.add(Component.translatable("gui.artheon.altar.level", level, branch.maxLevel())
                .withStyle(ChatFormatting.GRAY));
        lines.add(branch.describe(node.level()).withStyle(ChatFormatting.AQUA));
        if (node.level() <= level) {
            lines.add(Component.translatable("gui.artheon.altar.unlocked").withStyle(ChatFormatting.GREEN));
        } else if (node.level() == level + 1) {
            boolean affordable = this.menu.getStardust() >= branch.costOf(node.level());
            lines.add(Component.translatable("gui.artheon.altar.cost", branch.costOf(node.level()))
                    .withStyle(affordable ? ChatFormatting.GREEN : ChatFormatting.RED));
            if (!affordable) {
                lines.add(Component.translatable("gui.artheon.altar.not_enough").withStyle(ChatFormatting.RED));
            }
        } else {
            lines.add(Component.translatable("gui.artheon.altar.requires").withStyle(ChatFormatting.RED));
        }
        return lines;
    }

    // ------------------------------------------------------------------------------------------------------
    // Input
    // ------------------------------------------------------------------------------------------------------

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (overAscension(mouseX, mouseY)) {
                if (Ascension.isReady(this.menu.getArtifact()) && this.menu.getStardust() >= Ascension.COST) {
                    playClick();
                    sendButton(AltarMenu.BUTTON_ASCEND);
                }
                return true;
            }
            if (overExchangeButton(mouseX, mouseY)) {
                if (canExchange()) {
                    playClick();
                    sendButton(hasShiftDown() ? AltarMenu.BUTTON_EXCHANGE_BULK : AltarMenu.BUTTON_EXCHANGE_ONE);
                }
                return true;
            }
            NodeRef node = nodeAt(mouseX, mouseY);
            if (node != null) {
                if (canBuy(node)) {
                    playClick();
                    sendButton(AltarMenu.BUTTON_BUY_BASE + node.branch());
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        List<UpgradeBranch> branches = branches();
        if (!branches.isEmpty() && inView(mouseX, mouseY) && maxScroll(branches) > 0.0F) {
            this.scroll = Mth.clamp(this.scroll - (float) scrollY * 12.0F, 0.0F, maxScroll(branches));
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    // ------------------------------------------------------------------------------------------------------
    // Ascension node, to the right of the artifact slot
    // ------------------------------------------------------------------------------------------------------

    private static final int ASCENSION_X = 140;
    private static final int ASCENSION_Y = 38;

    private boolean overAscension(double mouseX, double mouseY) {
        if (branches().isEmpty()) {
            return false;
        }
        int x = this.leftPos + ASCENSION_X;
        int y = this.topPos + ASCENSION_Y;
        return mouseX >= x && mouseX < x + NODE_SIZE && mouseY >= y && mouseY < y + NODE_SIZE;
    }

    private void drawAscension(GuiGraphics g, int mouseX, int mouseY, long now) {
        ItemStack artifact = this.menu.getArtifact();
        if (branches().isEmpty() || Ascension.abilityId(artifact.getItem()) == null) {
            return;
        }
        boolean ascended = Ascension.isAscended(artifact);
        boolean ready = Ascension.isReady(artifact);
        int x = this.leftPos + ASCENSION_X;
        int y = this.topPos + ASCENSION_Y;
        float pulse = 0.5F + 0.5F * Mth.sin((now % 6283L) / 250.0F);

        // Progress of all paths on the left side.
        String progress = Ascension.boughtLevels(artifact) + "/" + Ascension.totalLevels(artifact);
        g.drawString(this.font, progress, this.leftPos + 60, this.topPos + AltarLayout.ARTIFACT_Y + 5,
                ascended || ready ? TEXT_GOLD : TEXT_BLUE, true);

        g.fill(this.leftPos + AltarLayout.ARTIFACT_X + 19, y + 9, x, y + 11,
                ascended ? mix(GOLD, 0xFFFFFFFF, pulse) : ready ? GOLD : LINE_DIM);

        if (ascended || ready) {
            int glow = (int) (40 + 60 * pulse);
            g.fill(x - 4, y - 4, x + NODE_SIZE + 4, y + NODE_SIZE + 4, (glow << 24) | 0xFFD060);
            g.fill(x - 2, y - 2, x + NODE_SIZE + 2, y + NODE_SIZE + 2, ((glow + 60) << 24) | 0xB070FF);
        }
        int border = ascended ? mix(GOLD, 0xFFFFFFFF, pulse) : ready ? mix(GOLD, 0xFFB070FF, pulse) : 0xFF29315E;
        g.fill(x, y, x + NODE_SIZE, y + NODE_SIZE, border);
        g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, ascended ? 0xFF4A2A70 : PANEL);
        RenderSystem.enableBlend();
        g.blit(Ascension.icon(artifact.getItem()), x + 2, y + 2, 0, 0, 16, 16, 16, 16);

        if (!ascended && !ready) {
            g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, 0xA0050A1E);
        }
        if (overAscension(mouseX, mouseY)) {
            g.fill(x + 1, y + 1, x + NODE_SIZE - 1, y + NODE_SIZE - 1, 0x30FFFFFF);
        }
        if (ascended) {
            // Sparks circling the node.
            for (int i = 0; i < 6; i++) {
                double angle = (now % 6283L) / 600.0 + i * Math.PI / 3.0;
                drawStar(g, x + NODE_SIZE / 2 + (int) Math.round(Math.cos(angle) * 17.0),
                        y + NODE_SIZE / 2 + (int) Math.round(Math.sin(angle) * 13.0), GOLD_LIGHT);
            }
        }
    }

    private List<Component> ascensionTooltip() {
        ItemStack artifact = this.menu.getArtifact();
        String key = "ascension.artheon." + Ascension.abilityId(artifact.getItem());
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable(key).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        lines.add(Component.translatable(key + ".desc1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(key + ".desc2").withStyle(ChatFormatting.GRAY));
        if (Ascension.isAscended(artifact)) {
            lines.add(Component.translatable("gui.artheon.altar.ascended").withStyle(ChatFormatting.GOLD));
        } else if (!Ascension.isReady(artifact)) {
            lines.add(Component.translatable("gui.artheon.altar.ascension_locked").withStyle(ChatFormatting.RED));
        } else {
            lines.add(Component.translatable("gui.artheon.altar.cost", Ascension.COST)
                    .withStyle(this.menu.getStardust() >= Ascension.COST ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        return lines;
    }

    private void sendButton(int id) {
        if (this.minecraft != null && this.minecraft.gameMode != null) {
            this.minecraft.gameMode.handleInventoryButtonClick(this.menu.containerId, id);
        }
    }

    private void playClick() {
        if (this.minecraft != null) {
            this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }
    }
}