package berny.client;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Aprende de cada pelea: ajusta la preferencia de cada accion segun la situacion. Java puro. */
public final class Learner {
    static final int ACTIONS = 7, STATES = 18;
    static final float LIMIT = 1.5f; // lo aprendido corrige a la red, no la sustituye
    private final float[][] q = new float[STATES][ACTIONS];
    private final ArrayDeque<int[]> recent = new ArrayDeque<>();
    private final Path file;
    private int state = -1, action;
    private float myHp, foeHp;
    public int wins, losses;

    public Learner(Path file) {
        this.file = file;
        try {
            if (!Files.exists(file)) return;
            List<String> l = Files.readAllLines(file);
            String[] n = l.get(0).split(" ");
            wins = Integer.parseInt(n[0]);
            losses = Integer.parseInt(n[1]);
            for (int s = 0; s < STATES; s++) {
                String[] v = l.get(s + 1).split(" ");
                for (int a = 0; a < ACTIONS; a++) q[s][a] = clamp(Float.parseFloat(v[a]));
            }
        } catch (IOException | RuntimeException e) {
            for (float[] row : q) Arrays.fill(row, 0); // archivo danado: empieza de cero
            wins = losses = 0;
        }
    }

    public static int state(float hp, float dist, float armor) {
        int h = hp < 0.4f ? 0 : hp < 0.7f ? 1 : 2, d = dist < 3 ? 0 : dist < 7 ? 1 : 2;
        return h * 6 + d * 2 + (armor < 0.3f ? 1 : 0);
    }

    public float[] bias(int s) { return q[s]; }
    private static float clamp(float v) { return Float.isFinite(v) ? Math.max(-LIMIT, Math.min(LIMIT, v)) : 0; }
    private void add(int s, int a, float r) { q[s][a] = clamp(q[s][a] + r); }

    /** Llamar en cada decision: puntua la anterior con el cambio de vida de ambos. */
    public void step(int newState, int newAction, float hp, float enemyHp) {
        if (state >= 0) {
            float reward = (Math.max(0, foeHp - enemyHp) - Math.max(0, myHp - hp)) / 20;
            add(state, action, 0.2f * reward);
        }
        state = newState; action = newAction; myHp = hp; foeHp = enemyHp;
        recent.add(new int[]{newState, newAction});
        if (recent.size() > 20) recent.remove();
    }

    /** Fin de pelea: las ultimas decisiones pesan mas. */
    public void end(boolean won) {
        if (recent.isEmpty()) return;
        float w = won ? 0.15f : -0.15f;
        for (Iterator<int[]> it = recent.descendingIterator(); it.hasNext(); w *= 0.85f) {
            int[] r = it.next();
            add(r[0], r[1], w);
        }
        if (won) wins++; else losses++;
        forget();
        save();
    }

    /** Aprende copiando: sube la accion que hizo el jugador en esa situacion. */
    public void imitate(int s, int a) {
        for (int i = 0; i < ACTIONS; i++) add(s, i, i == a ? 0.05f : -0.008f);
    }

    public void forget() { recent.clear(); state = -1; }

    void save() {
        StringBuilder out = new StringBuilder(wins + " " + losses + "\n");
        for (float[] row : q) {
            for (float v : row) out.append(v).append(' ');
            out.append('\n');
        }
        try { Files.writeString(file, out); } catch (IOException e) { e.printStackTrace(); }
    }
}
