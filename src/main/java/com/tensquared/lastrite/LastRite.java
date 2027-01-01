package com.tensquared.lastrite;

import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;

import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class LastRite extends JavaPlugin implements Listener {
    public Cfg cfg;
    public Store store;
    public MythicItems items;
    public Guardian guardian;
    public Abilities abilities;
    public Keybinds keybinds;
    public Kills kills;
    public Ritual ritual;
    public BreezeBlade breeze;
    public VoidFall voidFall;
    public Thunder thunder;
    public Ignis ignis;
    public WarLord warLord;
    public Doom doom;
    public Clones clones;
    public Combat combat;
    public final Map<MythicType, Recipe> recipes = new EnumMap<>(MythicType.class);
    private boolean ready;

    @Override public void onEnable() {
        cfg = new Cfg(this);
        store = new Store(this);
        store.load();
        ready = true;
        items = new MythicItems(this);
        guardian = new Guardian(this);
        abilities = new Abilities(this);
        keybinds = new Keybinds(this);
        kills = new Kills(this);
        ritual = new Ritual(this);
        breeze = new BreezeBlade(this);
        voidFall = new VoidFall(this);
        thunder = new Thunder(this);
        ignis = new Ignis(this);
        warLord = new WarLord(this);
        doom = new Doom(this);
        clones = new Clones(this);
        combat = new Combat(this);
        loadRecipes();
        for (Listener l : new Listener[]{this, guardian, keybinds, kills, ritual, breeze, voidFall, thunder, ignis, warLord, doom, clones, combat, new CraftMenus(this), new Menu.Clicks()})
            getServer().getPluginManager().registerEvents(l, this);
        Commands commands = new Commands(this);
        for (String c : new String[]{"mythics", "keybinds", "lastrite"}) {
            Objects.requireNonNull(getCommand(c)).setExecutor(commands);
            getCommand(c).setTabCompleter(commands);
        }
        Hud hud = new Hud(this);
        every(1, () -> { Move.track(Bukkit.getOnlinePlayers()); thunder.tick(); doom.tick(); ritual.tick(); });
        every(5, () -> { guardian.scanAll(); hud.tick(); });
        every(20, combat::tick);
        every(100, store::flushIfDirty);
        ritual.begin();
        if (store.crashed) {
            getLogger().warning("The server did not shut down cleanly. Each mythic is checked again the next time it is seen.");
            Bukkit.getScheduler().runTaskLater(this, () -> {
                for (MythicState s : store.states.values())
                    if (s.recovering) Txt.admins(Txt.of(s.type.display + " has not been seen since the crash. Last seen: " + s.lastSeen, NamedTextColor.RED));
            }, 20L * 60 * 5);
        }
    }

    private void every(int ticks, Runnable r) { Bukkit.getScheduler().runTaskTimer(this, r, ticks, ticks); }

    @Override public void onDisable() {
        if (!ready) return;
        if (thunder != null) thunder.endAll();
        if (doom != null) doom.cancel("The server is restarting. The incursion is cancelled.");
        if (clones != null) clones.removeAll();
        if (ritual != null) ritual.hide();
        for (Player p : Bukkit.getOnlinePlayers()) if (p.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu) p.closeInventory();
        store.save(true);
    }

    private void loadRecipes() { for (MythicType t : MythicType.values()) recipes.put(t, Recipe.load(this, t)); }

    public void reloadAll() { cfg.reload(); loadRecipes(); }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent e) {
        if (!cfg.b("resource-pack.enabled") || cfg.s("resource-pack.url").isBlank()) return;
        String url = cfg.s("resource-pack.url");
        byte[] hash = null;
        try { if (cfg.s("resource-pack.sha1").length() == 40) hash = HexFormat.of().parseHex(cfg.s("resource-pack.sha1")); }
        catch (IllegalArgumentException x) { getLogger().warning("resource-pack.sha1 is not valid"); }
        e.getPlayer().setResourcePack(UUID.nameUUIDFromBytes(url.getBytes(StandardCharsets.UTF_8)), url, hash,
                Txt.of("Last Rite SMP uses custom weapon models", NamedTextColor.GOLD), cfg.b("resource-pack.required"));
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent e) {
        UUID id = e.getPlayer().getUniqueId();
        Move.forget(id);
        Hud.forget(id);
        keybinds.forget(id);
    }
}
