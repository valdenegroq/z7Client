import berny.client.Guide;
import java.nio.file.*;

public class GuideTest {
    static void check(boolean c, String n) { if (!c) throw new AssertionError(n); System.out.println("OK " + n); }
    public static void main(String[] args) throws Exception {
        Path d = Files.createTempDirectory("z7");
        check(Guide.load(d, "BotMace").get("elytra", 0) == 1, "crea la guia");
        Files.writeString(d.resolve("BotMace.txt"), "# nota\nelytra = 0\naltura_elytra = hola\n");
        var g = Guide.load(d, "BotMace");
        check(g.get("elytra", 1) == 0, "lee cambios");
        check(g.get("altura_elytra", 18) == 18, "ignora lineas mal escritas");
    }
}
