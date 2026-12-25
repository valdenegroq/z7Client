package berny.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Guia de cada modalidad: el bot lee lineas "clave = valor". Lo que empieza por # es nota. */
public final class Guide {
    private final Map<String, Double> values = new LinkedHashMap<>();

    static String template(String mode) {
        String common = "# Guia de " + mode + ". Cambia los numeros y reactiva el bot.\n"
            + "# vida: puntos (20 = 10 corazones)\ncurar_con_vida = 12\ncomer_con_vida = 11\n"
            + "# distancia que intenta mantener, en bloques\ndistancia = 2.8\n";
        return common + switch (mode) {
            case "BotNethPot" -> "# criticos entre cada golpe con sprint (0 = solo sprint)\ncriticos_por_sprint = 2\n# ticks soltando W tras el golpe con sprint\nwtap = 3\n";
            case "BotMace" -> "# 1 = usa elytra y cohetes si los tiene\nelytra = 1\naltura_elytra = 18\nviento_hasta = 7\n";
            case "BotUHC" -> "arco_desde = 8\n# 1 = bloquea con escudo\nescudo = 1\ntelarana = 1\n";
            default -> "";
        };
    }

    public void parse(String text) {
        for (String line : text.split("\\R")) {
            String l = line.trim();
            int eq = l.indexOf('=');
            if (l.startsWith("#") || eq < 1) continue;
            try {
                double v = Double.parseDouble(l.substring(eq + 1).trim());
                if (Double.isFinite(v) && v >= 0 && v <= 200) values.put(l.substring(0, eq).trim(), v);
            } catch (NumberFormatException ignored) { /* linea mal escrita: se usa el valor por defecto */ }
        }
    }

    public double get(String key, double fallback) { return values.getOrDefault(key, fallback); }

    /** Acerca un valor de la guia a lo observado. rate 0 = no cambia, 1 = copia. */
    public static void blend(Path dir, String mode, String key, double observed, double rate) {
        if (!Double.isFinite(observed)) return;
        Guide g = load(dir, mode);
        double old = g.get(key, observed);
        String line = key + " = " + String.format(Locale.ROOT, "%.2f", old + (observed - old) * rate);
        try {
            Path f = dir.resolve(mode + ".txt");
            List<String> lines = new ArrayList<>(Files.readAllLines(f));
            boolean found = false;
            for (int i = 0; i < lines.size(); i++)
                if (lines.get(i).trim().matches(java.util.regex.Pattern.quote(key) + "\\s*=.*")) { lines.set(i, line); found = true; }
            if (!found) lines.add(line);
            Files.write(f, lines);
        } catch (IOException e) { e.printStackTrace(); }
    }

    public static Guide load(Path dir, String mode) {
        Guide g = new Guide();
        try {
            Path f = dir.resolve(mode + ".txt");
            Files.createDirectories(dir);
            if (!Files.exists(f)) Files.writeString(f, template(mode));
            g.parse(Files.readString(f));
        } catch (IOException e) { g.parse(template(mode)); }
        return g;
    }
}
