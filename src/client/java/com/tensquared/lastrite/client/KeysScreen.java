package com.tensquared.lastrite.client;

import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.MythicType;
import com.tensquared.lastrite.Registry;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Choose a key for each ability, separately for each weapon and hand. */
public final class KeysScreen extends Screen {
    private static final int W = 300, H = 212;
    private MythicType type = MythicType.BREEZE_BLADE;
    private Binds.Hand hand = Binds.Hand.MAIN;

    public KeysScreen() { super(Component.literal("Keybinds")); }

    private int x() { return (width - W) / 2; }
    private int y() { return (height - H) / 2; }

    @Override protected void init() {
        if (minecraft.player != null) {
            MythicType m = ClientState.main(minecraft.player), o = ClientState.off(minecraft.player);
            if (m != null) type = m; else if (o != null) { type = o; hand = Binds.Hand.OFF; }
        }
        addRenderableWidget(Button.builder(label(), b -> { hand = hand == Binds.Hand.MAIN ? Binds.Hand.OFF : Binds.Hand.MAIN; b.setMessage(label()); }).bounds(x() + 52, y() + 26, 130, 18).build());
    }

    private Component label() { return Component.literal("Hand: " + (hand == Binds.Hand.MAIN ? "main hand" : "offhand")); }

    private List<Ability> list() { return type.abilities().stream().filter(Ability::bindable).toList(); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) { Ui.panel(g, x(), y(), W, H); }

    @Override public void render(GuiGraphics g, int mx, int my, float d) {
        super.render(g, mx, my, d);
        int x = x(), y = y();
        for (MythicType t : MythicType.values()) {
            Ui.slot(g, x + 10, y + 10 + t.ordinal() * 32, 30, t == type, 0xFF000000 | t.color);
            Ui.item(g, Registry.picture(t), x + 13, y + 13 + t.ordinal() * 32, 1.5f);
        }
        g.drawString(font, type.display, x + 52, y + 12, 0xFF000000 | type.color, true);
        int ay = y + 52;
        for (Ability a : list()) {
            boolean over = Ui.in(mx, my, x + 52, ay, W - 64, 24);
            g.fill(x + 52, ay, x + W - 12, ay + 24, over ? 0xFF2E2838 : 0xFF17141C);
            g.drawString(font, a.display, x + 58, ay + 8, Ui.TEXT, false);
            String k = Binds.label(hand, Binds.keyOf(hand, a));
            g.drawString(font, k, x + W - 18 - font.width(k), ay + 8, 0xFF000000 | type.color, false);
            ay += 27;
        }
        g.drawString(font, "Left-click: next key. Right-click: previous.", x + 52, y + H - 34, Ui.DIM, false);
        g.drawString(font, "Letter keys change in Options > Controls.", x + 52, y + H - 22, Ui.DIM, false);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        for (MythicType t : MythicType.values()) if (Ui.in(e.x(), e.y(), x() + 10, y() + 10 + t.ordinal() * 32, 30, 30)) { type = t; return true; }
        int ay = y() + 52;
        for (Ability a : list()) {
            if (Ui.in(e.x(), e.y(), x() + 52, ay, W - 64, 24)) { Binds.cycle(hand, a, e.button() == 1 ? -1 : 1); return true; }
            ay += 27;
        }
        return super.mouseClicked(e, twice);
    }

    @Override public boolean isPauseScreen() { return false; }
}
