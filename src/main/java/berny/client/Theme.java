package berny.client;

import java.nio.file.*;
import java.util.Properties;

/** Colores y ajustes, guardados en z7client.properties (el launcher usa el mismo archivo). */
public class Theme {
    public static int accent = 0xE11D2E, bg = 0x0C0A0C, text = 0xF5F5F5;
    public static int openKey = 344, hudX = 4, hudY = 4, columns = 3;
    public static boolean panelStyle = true, customMenus = true, menuParticles = true, glow = true;
    public static int accent2 = 0xFF7A3D, opacity = 235, radius = 10;
    static int mix(float t) {
        int r = (int) (((accent >> 16) & 255) * (1 - t) + ((accent2 >> 16) & 255) * t);
        int g = (int) (((accent >> 8) & 255) * (1 - t) + ((accent2 >> 8) & 255) * t);
        int b = (int) ((accent & 255) * (1 - t) + (accent2 & 255) * t);
        return (r << 16) | (g << 8) | b;
    }
    public static int a(int rgb, int alpha) { return (alpha << 24) | rgb; }

    static Path file() { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("z7client.properties"); }

    static void load() {
        Properties p = new Properties();
        try (var r = Files.newBufferedReader(file())) { p.load(r); } catch (Exception e) { return; }
        try {
            accent = Integer.parseInt(p.getProperty("accent", "E11D2E"), 16);
            bg = Integer.parseInt(p.getProperty("bg", "0C0A0C"), 16);
            text = Integer.parseInt(p.getProperty("text", "F5F5F5"), 16);
            openKey = Integer.parseInt(p.getProperty("openKey", "344"));
            hudX = Integer.parseInt(p.getProperty("hudX", "4"));
            hudY = Integer.parseInt(p.getProperty("hudY", "4"));
            columns = Integer.parseInt(p.getProperty("columns", "3"));
            panelStyle = Boolean.parseBoolean(p.getProperty("glassGui", "true"));
            customMenus = Boolean.parseBoolean(p.getProperty("customMenus", "true"));
            accent2 = Integer.parseInt(p.getProperty("accent2", "FF7A3D"), 16);
            opacity = Integer.parseInt(p.getProperty("opacity", "235"));
            radius = Integer.parseInt(p.getProperty("radius", "10"));
            menuParticles = Boolean.parseBoolean(p.getProperty("menuParticles", "true"));
            glow = Boolean.parseBoolean(p.getProperty("glow", "true"));
        } catch (Exception e) { e.printStackTrace(); }
        for (var w : Hud.WIDGETS) {
            String[] v = p.getProperty("widget." + w.id, "").split(",");
            if (v.length != 4) continue;
            try { w.x = Double.parseDouble(v[0]); w.y = Double.parseDouble(v[1]); w.scale = Float.parseFloat(v[2]); w.visible = Boolean.parseBoolean(v[3]); }
            catch (NumberFormatException e) { e.printStackTrace(); }
        }
        for (Module m : Modules.ALL) {
            String[] s = p.getProperty("esp." + m.name, "").split(",");
            if (s.length != 3) continue;
            try { m.mode = Math.floorMod(Integer.parseInt(s[0]), 4); m.color = Integer.parseInt(s[1]); m.tracer = Boolean.parseBoolean(s[2]); }
            catch (NumberFormatException e) { e.printStackTrace(); }
        }
        Modules.get("TriggerBot").onlyPlayers = Boolean.parseBoolean(p.getProperty("trigger.players", "false"));
        Modules.get("TriggerBot").holdClick = Boolean.parseBoolean(p.getProperty("trigger.hold", "false"));
        Modules.get("AutoCrit").onlyPlayers = Boolean.parseBoolean(p.getProperty("crit.players", "false"));
        for (Module m : Modules.ALL) if (m.category.equals("Bots")) m.onlyPlayers = Boolean.parseBoolean(p.getProperty("bot.mobs." + m.name, "true"));
        try { Modules.get("SkyColor").color = Integer.parseInt(p.getProperty("skyColor", "-1")); }
        catch (NumberFormatException e) { e.printStackTrace(); }
        for (Module m : Modules.ALL) {
            String[] v = p.getProperty("module." + m.name, "").split(",");
            if (v.length != 3) continue;
            try { m.on = Boolean.parseBoolean(v[0]); m.key = Integer.parseInt(v[1]); m.value = Double.parseDouble(v[2]); }
            catch (Exception e) { e.printStackTrace(); }
        }
    }

    static void save() {
        Properties p = new Properties();
        p.setProperty("accent", String.format("%06X", accent));
        p.setProperty("bg", String.format("%06X", bg));
        p.setProperty("text", String.format("%06X", text));
        p.setProperty("accent2", String.format("%06X", accent2));
        p.setProperty("opacity", "" + opacity);
        p.setProperty("radius", "" + radius);
        p.setProperty("menuParticles", "" + menuParticles);
        p.setProperty("glow", "" + glow);
        p.setProperty("openKey", "" + openKey);
        p.setProperty("hudX", "" + hudX);
        p.setProperty("hudY", "" + hudY);
        p.setProperty("columns", "" + columns);
        p.setProperty("glassGui", "" + panelStyle);
        p.setProperty("customMenus", "" + customMenus);
        for (Module m : Modules.ALL) p.setProperty("module." + m.name, m.on + "," + m.key + "," + m.value);
        for (var h : Hud.WIDGETS) p.setProperty("widget." + h.id, h.x + "," + h.y + "," + h.scale + "," + h.visible);
        for (Module m : Modules.ALL) if (m.esp != null) p.setProperty("esp." + m.name, m.mode + "," + m.color + "," + m.tracer);
        var trigger = Modules.get("TriggerBot");
        p.setProperty("trigger.players", "" + trigger.onlyPlayers);
        p.setProperty("trigger.hold", "" + trigger.holdClick);
        p.setProperty("crit.players", "" + Modules.get("AutoCrit").onlyPlayers);
        for (Module m : Modules.ALL) if (m.category.equals("Bots")) p.setProperty("bot.mobs." + m.name, "" + m.onlyPlayers);
        p.setProperty("skyColor", "" + Modules.get("SkyColor").color);
        try (var w = Files.newBufferedWriter(file())) { p.store(w, "z7Client"); } catch (Exception e) { e.printStackTrace(); }
    }
}
