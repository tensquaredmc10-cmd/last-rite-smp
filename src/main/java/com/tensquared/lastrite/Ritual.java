package com.tensquared.lastrite;

import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

public final class Ritual implements Listener {
    private final LastRite plugin;
    private BossBar bar;
    private ItemDisplay weapon;
    private BlockDisplay beam;
    private float angle;

    public Ritual(LastRite plugin) { this.plugin = plugin; }

    public Store.RitualData data() { return plugin.store.ritual; }

    private Location table() {
        World w = Bukkit.getWorld(data().world);
        return w == null ? null : new Location(w, data().x, data().y, data().z);
    }

    public boolean isTable(Block b) {
        Store.RitualData d = data();
        return d != null && b.getX() == d.x && b.getY() == d.y && b.getZ() == d.z && b.getWorld().getName().equals(d.world);
    }

    /** Returns null when the ritual started, or the reason it could not. */
    public String start(MythicType t, Block table, java.util.UUID starter, String name, List<ItemStack> items) {
        MythicState s = plugin.store.state(t);
        if (data() != null) return "Another ritual is already running";
        if (s.locked) return t.display + " is locked by an admin";
        if (s.status == MythicState.Status.DESTROYED) return t.display + " was destroyed and is gone forever";
        if (s.status != MythicState.Status.NOT_FORGED) return t.display + " already exists";
        if (table.getType() != Material.CRAFTING_TABLE) return "The crafting table is gone";
        Store.RitualData d = new Store.RitualData();
        d.type = t;
        d.starter = starter;
        d.starterName = name;
        d.world = table.getWorld().getName();
        d.x = table.getX(); d.y = table.getY(); d.z = table.getZ();
        d.total = Math.max(20, Math.round(plugin.cfg.d("ritual.minutes." + t.id) * 1200));
        for (ItemStack i : items) d.items.add(i.clone());
        s.status = MythicState.Status.RITUAL;
        plugin.store.ritual = d;
        plugin.store.save(false);
        begin();
        Txt.broadcast(Txt.of(name + " has started the ritual of ", NamedTextColor.YELLOW).append(Txt.name(t))
                .append(Txt.of(" in " + dimension(table.getWorld()) + "!", NamedTextColor.YELLOW)));
        for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, Sound.ENTITY_ENDER_DRAGON_GROWL, 0.7f, 0.7f);
        return null;
    }

    private static String dimension(World w) {
        return switch (w.getEnvironment()) { case NETHER -> "the Nether"; case THE_END -> "the End"; default -> "the Overworld"; };
    }

    /** Also called after a restart to pick up where it stopped. */
    public void begin() {
        if (data() == null) return;
        Location l = table();
        if (l == null) { plugin.getLogger().severe("The ritual world " + data().world + " is missing. The ritual is paused."); return; }
        l.getWorld().addPluginChunkTicket(l.getBlockX() >> 4, l.getBlockZ() >> 4, plugin);
        bar = BossBar.bossBar(Component.empty(), 1, BossBar.Color.PURPLE, BossBar.Overlay.PROGRESS);
    }

    public void tick() {
        Store.RitualData d = data();
        if (d == null || bar == null) return;
        Location l = table();
        if (l == null) return;
        d.elapsed++;
        double f = Math.min(1, (double) d.elapsed / d.total);
        if (d.elapsed % 20 == 0) {
            bar.name(Txt.name(d.type).append(Txt.of("  " + Txt.time((d.total - d.elapsed) / 20), NamedTextColor.WHITE)));
            bar.progress((float) Math.clamp(1 - f, 0, 1));
            for (Player p : Bukkit.getOnlinePlayers()) p.showBossBar(bar);
            if (l.getBlock().getType() != Material.CRAFTING_TABLE) l.getBlock().setType(Material.CRAFTING_TABLE);
            plugin.store.touch();
        }
        leaks(d, l, f);
        animate(d, l, f);
        if (d.elapsed >= d.total) finish(d, l);
    }

    private void leaks(Store.RitualData d, Location l, double f) {
        int stage = f >= 0.75 ? 3 : f >= 0.5 ? 2 : f >= 0.25 ? 1 : 0;
        while (d.leaks < stage) {
            d.leaks++;
            Component start = Txt.of("The ritual of ", NamedTextColor.YELLOW).append(Txt.name(d.type));
            Txt.broadcast(switch (d.leaks) {
                case 1 -> start.append(Txt.of(" is " + direction(l) + " of spawn.", NamedTextColor.YELLOW));
                case 2 -> start.append(Txt.of(" is at X " + d.x + ".", NamedTextColor.YELLOW));
                default -> start.append(Txt.of(" is at X " + d.x + ", Z " + d.z + ". Look for the light.", NamedTextColor.YELLOW));
            });
            for (Player p : Bukkit.getOnlinePlayers()) p.playSound(p, Sound.BLOCK_BELL_RESONATE, 1, 0.7f);
            plugin.store.save(false);
        }
    }

    public static String compass(double dx, double dz) {
        String[] n = {"south", "south-west", "west", "north-west", "north", "north-east", "east", "south-east"};
        double a = Math.toDegrees(Math.atan2(-dx, dz));
        return n[(int) Math.floorMod(Math.round(a / 45), 8L)];
    }

    private static String direction(Location l) {
        Location s = l.getWorld().getSpawnLocation();
        return compass(l.getX() - s.getX(), l.getZ() - s.getZ());
    }

    private void animate(Store.RitualData d, Location l, double f) {
        Location c = l.clone().add(0.5, 1.4 + f * plugin.cfg.d("ritual.rise"), 0.5);
        if (weapon == null || !weapon.isValid()) {
            weapon = spawnWeapon(plugin, d.type, c);
        }
        if (d.elapsed % 2 == 0) {
            angle += (float) Math.toRadians(4 + 46 * f);
            weapon.teleport(c);
            weapon.setInterpolationDelay(0);
            weapon.setTransformation(spin(angle, 1 + (float) f * 0.6f));
            weapon.setGlowing(f > 0.3);
            weapon.setGlowColorOverride(Color.fromRGB(d.type.color.value()));
            Fx.dust(c, d.type.color.value(), 1 + (float) f, 1 + (int) (f * 14), 0.3 + f * 0.5);
            Fx.ring(l.clone().add(0.5, 1.05, 0.5), 1.5 - f * 0.5, 2 + (int) (f * 10), x -> Fx.puff(x, Particle.ENCHANT, 1, 0.05, 0.2));
        }
        if (d.elapsed % 60 == 0) l.getWorld().playSound(c, Sound.BLOCK_BEACON_AMBIENT, 1 + (float) f * 2, 0.5f + (float) f);
        if (d.leaks >= 3 && (beam == null || !beam.isValid())) {
            beam = l.getWorld().spawn(l.clone().add(0.5, 1, 0.5), BlockDisplay.class, b -> {
                b.setBlock(Material.WHITE_STAINED_GLASS.createBlockData());
                b.setPersistent(false);
                b.setBrightness(new Display.Brightness(15, 15));
                b.setViewRange(20);
                b.setGlowing(true);
                b.setGlowColorOverride(Color.fromRGB(d.type.color.value()));
                b.setTransformation(new Transformation(new Vector3f(-0.3f, 0, -0.3f), new Quaternionf(), new Vector3f(0.6f, 320, 0.6f), new Quaternionf()));
            });
        }
    }

    public static ItemDisplay spawnWeapon(LastRite plugin, MythicType t, Location c) {
        return c.getWorld().spawn(c, ItemDisplay.class, x -> {
            x.setItemStack(plugin.items.display(t));
            x.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.FIXED);
            x.setPersistent(false);
            x.setInterpolationDuration(2);
            x.setTeleportDuration(2);
            x.setViewRange(3);
            x.setBrightness(new Display.Brightness(15, 15));
            x.setTransformation(spin(0, 1));
        });
    }

    public static Transformation spin(float angle, float size) {
        return new Transformation(new Vector3f(), new Quaternionf().rotateY(angle), new Vector3f(size), new Quaternionf());
    }

    private void finish(Store.RitualData d, Location l) {
        ItemStack base = d.items.stream().filter(i -> i.getType() == d.type.base).findFirst().orElse(null);
        Location c = l.clone().add(0.5, 1.5, 0.5);
        cleanup(l);
        // One save removes the ritual and creates the weapon together, so a crash cannot leave both.
        plugin.store.ritual = null;
        ItemStack mythic = plugin.guardian.create(d.type, base);
        c.getWorld().strikeLightningEffect(c);
        Fx.puff(c, Particle.EXPLOSION_EMITTER, 1, 0, 0);
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.playSound(p, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 1, 0.8f);
            p.playSound(p, Sound.UI_TOAST_CHALLENGE_COMPLETE, 1, 0.7f);
        }
        c.getWorld().dropItem(c, mythic, i -> { i.setVelocity(new Vector(0, plugin.cfg.d("ritual.pop-up-speed"), 0)); i.setPickupDelay(20); });
        Txt.broadcast(Txt.name(d.type).append(Txt.of(" has been forged. First to grab it owns it!", NamedTextColor.GOLD)));
    }

    private void cleanup(Location l) {
        if (bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
        bar = null;
        if (weapon != null) weapon.remove();
        if (beam != null) beam.remove();
        weapon = null;
        beam = null;
        if (l != null) l.getWorld().removePluginChunkTicket(l.getBlockX() >> 4, l.getBlockZ() >> 4, plugin);
    }

    /** Admin stop: the ingredients drop at the table. */
    public boolean stop() {
        Store.RitualData d = data();
        if (d == null) return false;
        Location l = table();
        cleanup(l);
        plugin.store.ritual = null;
        plugin.store.state(d.type).status = MythicState.Status.NOT_FORGED;
        plugin.store.save(false);
        if (l != null) for (ItemStack i : d.items) l.getWorld().dropItem(l.clone().add(0.5, 1.2, 0.5), i);
        Txt.broadcast(Txt.of("The ritual of ", NamedTextColor.YELLOW).append(Txt.name(d.type)).append(Txt.of(" was stopped.", NamedTextColor.YELLOW)));
        return true;
    }

    public void hide() {
        if (bar != null) for (Player p : Bukkit.getOnlinePlayers()) p.hideBossBar(bar);
        if (weapon != null) weapon.remove();
        if (beam != null) beam.remove();
    }

    // ---- the table cannot be broken, moved or exploded ----

    @EventHandler(priority = EventPriority.LOW) public void onBreak(BlockBreakEvent e) { if (isTable(e.getBlock())) e.setCancelled(true); }
    @EventHandler(priority = EventPriority.HIGH) public void onExplode(EntityExplodeEvent e) { e.blockList().removeIf(this::isTable); }
    @EventHandler(priority = EventPriority.HIGH) public void onExplode(BlockExplodeEvent e) { e.blockList().removeIf(this::isTable); }
    @EventHandler public void onPush(BlockPistonExtendEvent e) { if (e.getBlocks().stream().anyMatch(this::isTable)) e.setCancelled(true); }
    @EventHandler public void onPull(BlockPistonRetractEvent e) { if (e.getBlocks().stream().anyMatch(this::isTable)) e.setCancelled(true); }
    @EventHandler public void onBurn(BlockBurnEvent e) { if (isTable(e.getBlock())) e.setCancelled(true); }
    @EventHandler public void onChange(EntityChangeBlockEvent e) { if (isTable(e.getBlock())) e.setCancelled(true); }
}
