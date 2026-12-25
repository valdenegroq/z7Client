import berny.client.*;
import java.nio.file.*;

public class LearnerTest {
    static void check(boolean c, String n) { if (!c) throw new AssertionError(n); System.out.println("OK " + n); }
    public static void main(String[] args) throws Exception {
        Path f = Files.createTempDirectory("z7").resolve("z7brain.txt");
        var l = new Learner(f);
        int s = Learner.state(0.9f, 2, 1);
        l.step(s, 0, 20, 20); l.step(s, 0, 20, 12); l.end(true);
        check(l.bias(s)[0] > 0 && l.wins == 1, "ganar refuerza");
        l.step(s, 4, 20, 20); l.step(s, 4, 6, 20); l.end(false);
        check(l.bias(s)[4] < 0 && l.losses == 1, "perder penaliza");
        check(new Learner(f).bias(s)[0] == l.bias(s)[0], "se guarda");
        for (int i = 0; i < 500; i++) { l.step(s, 0, 20, 20); l.end(true); }
        check(l.bias(s)[0] <= 1.5f, "tiene limite");
        Files.writeString(f, "roto");
        check(new Learner(f).wins == 0, "archivo danado");
    }
}
