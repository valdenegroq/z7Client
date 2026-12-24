package berny.client.staff;

import java.util.*;
import berny.client.staff.DetectionEvidence.Type;

/** Logica pura: no depende de Minecraft para poder probarla. */
public final class VanishDetector {
    public record Snapshot(boolean listed, boolean inTab, boolean entity, double distance) {
        public Snapshot(boolean listed, boolean inTab, boolean entity) { this(listed, inTab, entity, -1); }
    }
    /** WATCHING = oculto en TAB y con entidad cerca. Indica proximidad, no hacia donde mira. */
    public static final double WATCH_RANGE = 32;
    static final long GRACE = 3000, MEMORY = 120000;

    public static void leave(StaffProfile p) {
        p.leaveConfirmed = true; p.seenListed = false; p.goneAt = 0;
    }

    public static Optional<DetectionEvidence> update(StaffProfile p, Snapshot s, ServerAdapter a, long now) {
        List<Type> types = new ArrayList<>();
        Status next;
        if (s.listed()) {
            p.seenListed = true; p.leaveConfirmed = false; p.goneAt = 0;
            next = Status.VISIBLE;
        } else {
            if (s.inTab() && a.unlistedCounts) types.add(Type.TAB_UNLISTED);
            if (s.entity()) types.add(Type.ENTITY_PRESENT);
            if (!s.inTab() && p.seenListed && p.goneAt == 0) p.goneAt = now;
            if (!s.inTab() && !s.entity() && p.goneAt > 0 && !p.leaveConfirmed) {
                if (now - p.goneAt < GRACE) return Optional.empty();
                if (a.sendsLeave && now - p.goneAt < MEMORY) types.add(Type.LEFT_WITHOUT_MESSAGE);
            }
            if (s.entity() && s.distance() >= 0 && s.distance() <= WATCH_RANGE) next = Status.WATCHING;
            else if (s.entity() && !s.inTab()) next = Status.ENTITY_NO_TAB;
            else if (!types.isEmpty()) next = Status.POSSIBLE_VANISH;
            else if (p.leaveConfirmed) next = Status.DISCONNECTED;
            else if (p.seenListed || s.inTab()) next = Status.INSUFFICIENT;
            else next = Status.ABSENT;
        }
        var sources = types.stream().map(t -> t.source).distinct().toList();
        if (next == p.status && sources.size() == p.confidence) return Optional.empty();
        var ev = new DetectionEvidence(p.name, List.copyOf(types), sources, now, sources.size(), p.status, next);
        if (next != p.status) p.since = now;
        p.status = next;
        p.confidence = sources.size();
        return Optional.of(ev);
    }
}
