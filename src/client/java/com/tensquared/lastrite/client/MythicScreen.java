package com.tensquared.lastrite.client;

import com.tensquared.lastrite.Ability;
import com.tensquared.lastrite.MythicType;
import com.tensquared.lastrite.Registry;
import com.tensquared.lastrite.Txt;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** All six weapons: owner, kills, abilities and recipe. Opened at a table it can also take ingredients and start the ritual. */
public final class MythicScreen extends Screen {
    private static final int W = 330, H = 212;
    private static MythicType selected = MythicType.BREEZE_BLADE;
    private final BlockPos table;
    private Button start;

    public MythicScreen(BlockPos table) { super(Component.literal("Mythic Weapons")); this.table = table; }

    private int x() { return (width - W) / 2; }
    private int y() { return (height - H) / 2; }

    private void send(String kind) {
        if (table == null) return;
        CompoundTag t = new CompoundTag();
        t.putLong("table", table.asLong());
        t.putString("weapon", selected.id);
        LastRiteClient.send(kind, t);
    }

    @Override protected void init() {
        if (table == null) return;
        int y = y() + H - 26;
        addRenderableWidget(Button.builder(Component.literal("Deposit"), b -> send("deposit")).bounds(x() + 52, y, 70, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Take back"), b -> send("back")).bounds(x() + 126, y, 70, 18).build());
        start = addRenderableWidget(Button.builder(Component.literal("Start the ritual"), b -> send("start")).bounds(x() + 200, y, 120, 18).build());
        send("preview");
    }

    @Override public void removed() { if (table != null) LastRiteClient.send("close", new CompoundTag()); }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) { Ui.panel(g, x(), y(), W, H); }

    @Override public void render(GuiGraphics g, int mx, int my, float d) {
        CompoundTag recipe = ClientState.recipes.getCompoundOrEmpty(selected.id);
        String why = recipe.getStringOr("why", "Waiting for the server");
        if (start != null) start.active = why.isEmpty();
        super.render(g, mx, my, d);
        int x = x(), y = y();
        for (MythicType t : MythicType.values()) {
            int sy = y + 10 + t.ordinal() * 32;
            Ui.slot(g, x + 10, sy, 30, t == selected, 0xFF000000 | t.color);
            Ui.item(g, Registry.picture(t), x + 13, sy + 3, 1.5f);
            if (Ui.in(mx, my, x + 10, sy, 30, 30)) g.setTooltipForNextFrame(font, Component.literal(t.display), mx, my);
        }
        int tx = x + 52, ty = y + 12, c = 0xFF000000 | selected.color;
        CompoundTag w = ClientState.weapon(selected);
        g.pose().pushMatrix();
        g.pose().translate(tx, ty);
        g.pose().scale(1.5f);
        g.drawString(font, selected.display, 0, 0, c, true);
        g.pose().popMatrix();
        String status = switch (w.getStringOr("status", "")) {
            case "ALIVE" -> "Owner: " + (w.getStringOr("owner", "").isEmpty() ? "nobody yet" : w.getStringOr("owner", "")) + ", " + w.getIntOr("kills", 0) + " kills";
            case "RITUAL" -> "Ritual in progress";
            case "DESTROYED" -> "Destroyed. Gone forever";
            case "NOT_FORGED" -> "Not forged yet";
            default -> "";
        } + (w.getBooleanOr("locked", false) ? " (locked)" : "");
        g.drawString(font, status, tx, ty + 15, w.getStringOr("status", "").equals("DESTROYED") ? Ui.BAD : Ui.GOLD, false);
        g.drawString(font, selected.passive, tx, ty + 27, Ui.DIM, false);
        ty += 42;
        for (Ability a : selected.abilities()) {
            CompoundTag s = ClientState.ability(a);
            g.drawString(font, a.display, tx, ty, c, false);
            String r = s.getIntOr("need", 0) + " kills, " + Txt.clock(s.getIntOr("total", 0) / 20.0);
            g.drawString(font, r, x + W - 12 - font.width(r), ty, Ui.DIM, false);
            g.drawString(font, a.description, tx + 6, ty + 10, Ui.TEXT, false);
            ty += 22;
        }
        ty = y + H - 76;
        g.fill(tx, ty - 5, x + W - 12, ty - 4, 0xFF4A3F26);
        ListTag parts = recipe.getListOrEmpty("parts");
        for (int i = 0; i < parts.size(); i++) {
            CompoundTag p = parts.getCompoundOrEmpty(i);
            int px = tx + i * 29, have = p.getIntOr("have", 0), need = p.getIntOr("need", 1);
            ItemStack s = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(p.getStringOr("item", "air"))));
            Ui.slot(g, px, ty, 22, table != null && have >= need, Ui.GOOD);
            Ui.item(g, s, px + 3, ty + 3, 1);
            String n = table == null ? "x" + need : have + "/" + need;
            g.pose().pushMatrix();
            g.pose().translate(px + 11, ty + 25);
            g.pose().scale(0.75f);
            g.drawCenteredString(font, n, 0, 0, table == null ? Ui.TEXT : have >= need ? Ui.GOOD : Ui.BAD);
            g.pose().popMatrix();
            if (Ui.in(mx, my, px, ty, 22, 22)) g.setTooltipForNextFrame(font, List.of(Component.literal(need + "x " + p.getStringOr("label", ""))), Optional.empty(), mx, my);
        }
        if (table != null && !why.isEmpty()) g.drawString(font, why, tx, y + H - 37, Ui.BAD, false);
    }

    @Override public boolean mouseClicked(MouseButtonEvent e, boolean twice) {
        for (MythicType t : MythicType.values()) if (Ui.in(e.x(), e.y(), x() + 10, y() + 10 + t.ordinal() * 32, 30, 30)) { selected = t; send("preview"); return true; }
        return super.mouseClicked(e, twice);
    }

    @Override public boolean isPauseScreen() { return false; }

    /** Used by the play test. */
    public static void select(MythicType t) { selected = t; }
}
