package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import java.util.*;

/** Particulas y ondas propias, dibujadas sobre la pantalla. */
public class Fx {
    private static final Identifier GLOW = Identifier.of("z7client", "glow.png");
    static final Identifier SPARK = Identifier.of("z7client", "spark.png");

    private record P(Vec3d pos, Vec3d vel, long born, int life, float size, Identifier tex) {}
    private record Wave(Vec3d pos, long born, int life, double radius) {}
    private static final List<P> parts = new ArrayList<>();
    private static final List<Wave> waves = new ArrayList<>();

    static void spawn(Vec3d pos, Vec3d vel, int life, float size, Identifier tex) {
        if (parts.size() < 300) parts.add(new P(pos, vel, System.currentTimeMillis(), life, size, tex));
    }
    static void glow(Vec3d pos, Vec3d vel, int life, float size) { spawn(pos, vel, life, size, GLOW); }
    static void wave(Vec3d pos, int life, double radius) { waves.add(new Wave(pos, System.currentTimeMillis(), life, radius)); }

    static void burst(Vec3d pos) {
        for (int i = 0; i < 18; i++) {
            var v = new Vec3d(Math.random() - 0.5, Math.random() - 0.3, Math.random() - 0.5).normalize().multiply(1 + Math.random() * 2);
            spawn(pos, v, 600, 0.18f + (float) Math.random() * 0.15f, i % 3 == 0 ? GLOW : SPARK);
        }
    }

    static void clear() { parts.clear(); waves.clear(); }

    static void sprite(DrawContext c, Identifier tex, float x, float y, int size, int color, int alpha) {
        if (size < 1 || alpha < 4) return;
        c.drawTexture(RenderLayer::getGuiTextured, tex, (int) x - size / 2, (int) y - size / 2, 0, 0, size, size, size, size, Theme.a(color, alpha));
    }

    static void render(DrawContext c) {
        long now = System.currentTimeMillis();
        parts.removeIf(p -> now - p.born() > p.life());
        waves.removeIf(w -> now - w.born() > w.life());
        for (P p : parts) {
            double t = (now - p.born()) / 1000.0;
            float k = 1 - (now - p.born()) / (float) p.life();
            Vec3d at = p.pos().add(p.vel().multiply(t)).add(0, -1.5 * t * t, 0);
            var s = Esp.project(c, at.x, at.y, at.z);
            if (s == null) continue;
            int size = Math.min(64, (int) Esp.size(c, p.size(), s[2]));
            sprite(c, p.tex(), s[0], s[1], size, Theme.accent, (int) (255 * k));
            sprite(c, p.tex(), s[0], s[1], size / 3, 0xFFFFFF, (int) (220 * k));
        }
        for (Wave w : waves) {
            float k = (now - w.born()) / (float) w.life();
            double r = w.radius() * (1 - Math.pow(1 - k, 3));
            Esp.circle(c, w.pos(), 0, r, Theme.accent, (int) (255 * (1 - k)));
            Esp.circle(c, w.pos(), 0, r * 0.85, Theme.accent, (int) (110 * (1 - k)));
        }
    }
}
