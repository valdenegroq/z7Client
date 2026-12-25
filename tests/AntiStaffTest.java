import berny.client.staff.*;
import berny.client.staff.VanishDetector.Snapshot;
import java.nio.file.*;

public class AntiStaffTest {
    static int ok;
    static void check(boolean c, String name) { if (!c) throw new AssertionError(name); ok++; System.out.println("OK " + name); }
    static final Snapshot SEEN = new Snapshot(true, true, false), GONE = new Snapshot(false, false, false),
        BODY = new Snapshot(false, false, true), HIDDEN = new Snapshot(false, true, false), BOTH = new Snapshot(false, true, true);
    static StaffProfile run(ServerAdapter a, Snapshot... s) {
        var p = new StaffProfile("Admin"); long t = 1000;
        for (var x : s) { VanishDetector.update(p, x, a, t); t += 5000; }
        return p;
    }
    public static void main(String[] args) throws Exception {
        var a = new ServerAdapter();
        check(run(a, SEEN).status == Status.VISIBLE, "staff visible");
        check(run(a, GONE).status == Status.ABSENT, "staff ausente");
        var p = run(a, BODY);
        check(p.status == Status.ENTITY_NO_TAB && p.confidence == 1, "entidad sin TAB");
        check(run(a, HIDDEN).status == Status.POSSIBLE_VANISH, "no listado");
        check(run(a, BOTH).confidence == 2, "dos fuentes independientes");
        check(VanishDetector.update(run(a, HIDDEN), HIDDEN, a, 99000).isEmpty(), "no repite evidencia");
        check(run(a, SEEN, GONE, GONE).status == Status.INSUFFICIENT, "sin mensajes de salida no acusa");
        check(run(a, new Snapshot(false, false, true, 10)).status == Status.WATCHING, "oculto y cerca");
        check(run(a, new Snapshot(false, false, true, 80)).status == Status.ENTITY_NO_TAB, "oculto pero lejos");
        check(run(a, new Snapshot(true, true, true, 5)).status == Status.VISIBLE, "visible cerca no alerta");
        check(a.leftPlayer("\u00a7eAdmin has left the game.").isPresent(), "salida con color");
        a.sendsLeave = true;
        check(run(a, SEEN, GONE, GONE).status == Status.POSSIBLE_VANISH, "salida sin mensaje");
        p = run(a, SEEN);
        VanishDetector.leave(p);
        VanishDetector.update(p, GONE, a, 20000);
        check(p.status == Status.DISCONNECTED, "desconexion normal");
        VanishDetector.update(p, SEEN, a, 30000);
        check(p.status == Status.VISIBLE, "reconexion");
        a.unlistedCounts = false;
        check(run(a, HIDDEN).status == Status.INSUFFICIENT, "falso positivo: no listados desactivados");
        check(a.leftPlayer("Admin left the game").isPresent() && a.leftPlayer("<Troll> Admin left the game").isEmpty(), "chat no falsifica salida");
        Path dir = Files.createTempDirectory("z7");
        var db = new StaffDatabase(dir, "a.example:25565");
        check(db.data.names.isEmpty(), "lista vacia");
        check(db.add("Admin") && !db.add("admin") && !db.add("mal nombre"), "validacion de nombres");
        db.record(VanishDetector.update(new StaffProfile("Admin"), BODY, a, 1).orElseThrow());
        var again = new StaffDatabase(dir, "a.example:25565");
        check(again.data.names.size() == 1 && again.data.history.size() == 1, "persistencia");
        check(new StaffDatabase(dir, "b.example").data.names.isEmpty(), "cambio de servidor");
        Files.writeString(dir.resolve("z7staff/b.example.json"), "{roto");
        check(new StaffDatabase(dir, "b.example").recovered && Files.exists(dir.resolve("z7staff/b.example.corrupt")), "archivo corrupto");
        System.out.println(ok + " pruebas superadas");
    }
}
