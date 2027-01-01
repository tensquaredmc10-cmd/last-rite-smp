package com.tensquared.lastrite.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

/** First page of a crafting table. */
public final class TableScreen extends Screen {
    private final BlockPos table;

    public TableScreen(BlockPos table) { super(Component.literal("Crafting Table")); this.table = table; }

    @Override protected void init() {
        int x = width / 2 - 75, y = height / 2 - 24;
        addRenderableWidget(Button.builder(Component.literal("Normal crafting"), b -> { CompoundTag t = new CompoundTag(); t.putLong("table", table.asLong()); LastRiteClient.send("craft", t); }).bounds(x, y, 150, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Mythic weapons"), b -> minecraft.setScreen(new MythicScreen(table))).bounds(x, y + 26, 150, 20).build());
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float d) {
        Ui.panel(g, width / 2 - 90, height / 2 - 48, 180, 86);
        g.drawCenteredString(font, title, width / 2, height / 2 - 40, Ui.GOLD);
    }

    @Override public boolean isPauseScreen() { return false; }
}
