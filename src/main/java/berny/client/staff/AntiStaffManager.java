package berny.client.staff;

import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.sound.SoundEvents;
import java.util.*;
import java.util.function.Consumer;

public final class AntiStaffManager {
    private static StaffDatabase db;
    private static final Map<String, StaffProfile> profiles = new LinkedHashMap<>();
    private static long readyAt;

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, sender, mc) -> reset());
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> reset());
        ClientReceiveMessageEvents.GAME.register((msg, overlay) -> {
            if (db == null || overlay) return;
            db.data.adapter.leftPlayer(msg.getString()).ifPresent(name -> {
                if (!db.data.adapter.sendsLeave) { db.data.adapter.sendsLeave = true; db.save(); }
                StaffProfile p = profiles.get(name.toLowerCase(Locale.ROOT));
                if (p != null) VanishDetector.leave(p);
            });
        });
    }

    public static void reset() { db = null; profiles.clear(); }

    public static StaffDatabase database() {
        if (db == null) {
            var s = MinecraftClient.getInstance().getCurrentServerEntry();
            db = new StaffDatabase(FabricLoader.getInstance().getGameDir(), s == null ? "local" : s.address);
            readyAt = System.currentTimeMillis() + 5000; // TAB se llena poco a poco
            sync();
        }
        return db;
    }

    /** Ajusta los perfiles a la lista tras editarla. */
    public static void sync() {
        Set<String> keys = new HashSet<>();
        for (String n : db.data.names) {
            String k = n.toLowerCase(Locale.ROOT);
            keys.add(k);
            profiles.computeIfAbsent(k, x -> new StaffProfile(n));
        }
        profiles.keySet().retainAll(keys);
    }

    public static Collection<StaffProfile> profiles() { database(); return profiles.values(); }

    public static void tick(MinecraftClient mc, Consumer<String> notify) {
        var d = database();
        long now = System.currentTimeMillis();
        if (now < readyAt) return;
        var net = mc.player.networkHandler;
        for (StaffProfile p : profiles.values()) {
            var body = mc.world.getPlayers().stream()
                .filter(e -> e != mc.player && e.getGameProfile().getName().equalsIgnoreCase(p.name)).findFirst();
            p.distance = body.map(e -> (double) mc.player.distanceTo(e)).orElse(-1.0);
            var snap = new VanishDetector.Snapshot(has(net.getListedPlayerListEntries(), p.name), has(net.getPlayerList(), p.name), body.isPresent(), p.distance);
            VanishDetector.update(p, snap, d.data.adapter, now).ifPresent(ev -> {
                d.record(ev);
                boolean hidden = ev.current() == Status.POSSIBLE_VANISH || ev.current() == Status.ENTITY_NO_TAB || ev.current() == Status.WATCHING;
                if (!hidden || ev.confidence() < d.data.minConfidence) return;
                notify.accept(p.name + ": " + ev.current());
                if (d.data.sound) mc.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_PLING.value(), 1, 1);
            });
        }
    }

    private static boolean has(Collection<PlayerListEntry> list, String name) {
        return list.stream().anyMatch(e -> e.getProfile().getName().equalsIgnoreCase(name));
    }

    public static String level(int c) { return c >= 3 ? "alta" : c == 2 ? "media" : c == 1 ? "baja" : "-"; }

    public static List<String> lines() {
        List<String> out = new ArrayList<>();
        out.add("ANTISTAFF");
        for (StaffProfile p : profiles()) {
            String state = switch (p.status) {
                case WATCHING -> "[ALERT] WATCHING YOU " + (int) p.distance + "m " + (System.currentTimeMillis() - p.since) / 1000 + "s";
                case POSSIBLE_VANISH, ENTITY_NO_TAB -> "[VANISH] " + p.status;
                default -> p.status.toString();
            };
            out.add(p.name + ": " + state + (p.confidence > 0 ? " (" + level(p.confidence) + ")" : ""));
        }
        if (out.size() == 1) out.add("Lista vacia");
        return out;
    }
}
