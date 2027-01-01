package com.tensquared.lastrite;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** config/lastrite.json5. Anything missing or broken falls back to the built-in default. */
public final class Cfg {
    private static JsonObject user = new JsonObject();
    private static JsonObject defaults = new JsonObject();

    private Cfg() {}

    /** Returns null when fine, or what is wrong with the file. */
    public static String load() {
        try (InputStream in = Cfg.class.getResourceAsStream("/lastrite-default.json5")) {
            String text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            defaults = parse(text);
            Path file = FabricLoader.getInstance().getConfigDir().resolve("lastrite.json5");
            if (!Files.exists(file)) {
                Files.createDirectories(file.getParent());
                Files.writeString(file, text);
                user = new JsonObject();
                return null;
            }
            user = parse(Files.readString(file));
            return null;
        } catch (Exception e) {
            LastRite.LOG.error("config/lastrite.json5 could not be read", e);
            return e.getMessage();
        }
    }

    private static JsonObject parse(String s) {
        JsonReader r = new JsonReader(new StringReader(s));
        r.setStrictness(com.google.gson.Strictness.LENIENT);
        return JsonParser.parseReader(r).getAsJsonObject();
    }

    private static JsonElement find(JsonObject root, String path) {
        JsonElement e = root;
        for (String k : path.split("\\.")) {
            if (e == null || !e.isJsonObject()) return null;
            e = e.getAsJsonObject().get(k);
        }
        return e;
    }

    private static <T> T read(String path, java.util.function.Function<JsonElement, T> f) {
        JsonElement e = find(user, path);
        if (e != null) try { return f.apply(e); } catch (RuntimeException x) { LastRite.LOG.warn("Bad config value at {}", path); }
        e = find(defaults, path);
        if (e == null) throw new IllegalStateException("No config value called " + path);
        return f.apply(e);
    }

    public static double d(String p) { return read(p, JsonElement::getAsDouble); }
    public static int i(String p) { return read(p, JsonElement::getAsInt); }
    public static boolean b(String p) { return read(p, JsonElement::getAsBoolean); }
    public static int ticks(String p) { return (int) Math.round(d(p) * 20); }

    public static List<String> list(String p) {
        JsonArray a = read(p, JsonElement::getAsJsonArray);
        List<String> out = new ArrayList<>();
        a.forEach(x -> out.add(x.getAsString()));
        return out;
    }
}
