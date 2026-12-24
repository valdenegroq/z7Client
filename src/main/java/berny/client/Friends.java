package berny.client;

import java.nio.file.*;
import java.util.*;

/** Lista de amigos en z7friends.txt. No se les ataca ni se marcan en el ESP. */
public class Friends {
    static final Set<String> NAMES = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
    static Path file() { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("z7friends.txt"); }

    static void load() {
        if (!Files.exists(file())) return;
        try { for (String l : Files.readAllLines(file())) if (l.trim().matches("\\w{1,16}")) NAMES.add(l.trim()); }
        catch (java.io.IOException e) { e.printStackTrace(); }
    }

    static void toggle(String name) {
        String n = name.trim();
        if (!n.matches("\\w{1,16}")) return;
        if (!NAMES.remove(n)) NAMES.add(n);
        try { Files.write(file(), NAMES); } catch (java.io.IOException e) { e.printStackTrace(); }
    }

    static boolean is(net.minecraft.entity.Entity e) {
        return e instanceof net.minecraft.entity.player.PlayerEntity p && NAMES.contains(p.getGameProfile().getName());
    }
}
