package com.tensquared.lastrite.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** Shared look of the mod's screens: dark stone with a thin gold edge. */
final class Ui {
    static final int GOLD = 0xFFD8B45A, TEXT = 0xFFE8E4DC, DIM = 0xFF9A948A, GOOD = 0xFF7BE07B, BAD = 0xFFFF6B6B;

    private Ui() {}

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
        g.fillGradient(x, y, x + w, y + h, 0xF01C1822, 0xF0100D15);
        g.renderOutline(x + 1, y + 1, w - 2, h - 2, 0xFF6E5A2C);
    }

    static void slot(GuiGraphics g, int x, int y, int s, boolean lit, int color) {
        g.fill(x, y, x + s, y + s, lit ? 0xFF2E2838 : 0xFF17141C);
        g.renderOutline(x, y, s, s, lit ? color : 0xFF3A3444);
    }

    static void item(GuiGraphics g, ItemStack s, float x, float y, float scale) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale);
        g.renderItem(s, 0, 0);
        g.pose().popMatrix();
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }
}
