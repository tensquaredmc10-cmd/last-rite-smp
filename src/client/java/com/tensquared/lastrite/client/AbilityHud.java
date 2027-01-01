package com.tensquared.lastrite.client;

import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.MythicType;
import com.tensquared.lastrite.Txt;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Bottom right corner: every ability of the held weapons, its key and how long until it is ready. */
public final class AbilityHud {
    private static final int W = 148, H = 13;

    private AbilityHud() {}

    public static void render(GuiGraphics g, DeltaTracker d) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        MythicType main = ClientState.main(mc.player), off = ClientState.off(mc.player);
        // On small screens, sit above the hotbar instead of on top of it.
        int y = g.guiHeight() - (g.guiWidth() - W - 5 < g.guiWidth() / 2 + 122 ? 52 : 6);
        if (off != null) y = weapon(g, mc.font, off, Binds.Hand.OFF, y) - 4;
        if (main != null) weapon(g, mc.font, main, Binds.Hand.MAIN, y);
    }

    private static int weapon(GuiGraphics g, Font f, MythicType t, Binds.Hand h, int bottom) {
        var list = t.abilities();
        int x = g.guiWidth() - W - 5, y = bottom - list.size() * (H + 1) - 11, c = 0xFF000000 | t.color;
        String kills = ClientState.weapon(t).getIntOr("kills", 0) + " kills";
        g.drawString(f, t.display + (h == Binds.Hand.OFF ? " (offhand)" : ""), x, y, c, true);
        g.drawString(f, kills, x + W - f.width(kills), y, 0xFFB0B0B0, true);
        int top = y;
        y += 11;
        for (Ability a : list) {
            int left = ClientState.left(a), total = Math.max(1, ClientState.ability(a).getIntOr("total", 1));
            boolean open = ClientState.open(a), again = ClientState.again(a), ready = open && (left == 0 || again);
            g.fill(x, y, x + W, y + H, 0xA0100E14);
            if (open && left > 0 && !again) g.fill(x, y, x + Math.round(W * (1 - Math.min(1f, left / (float) total))), y + H, 0x60000000 | t.color & 0xFFFFFF);
            g.fill(x, y, x + 2, y + H, ready ? c : 0xFF55505C);
            g.drawString(f, a.display, x + 5, y + 3, ready ? 0xFFFFFFFF : 0xFF8C8894, false);
            String r = !open ? ClientState.ability(a).getIntOr("need", 0) + " kills" : again ? (a == Ability.MJOLNIR ? "recall" : "dash") : left > 0 ? Txt.clock(left / 20.0)
                    : a.bindable() ? Binds.label(h, Binds.keyOf(h, a)) : "auto";
            g.drawString(f, r, x + W - 4 - f.width(r), y + 3, ready ? c : 0xFF8C8894, false);
            y += H + 1;
        }
        return top;
    }
}
