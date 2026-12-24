package berny.client;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** ESP dibujado en 2D proyectando el mundo: se ve a traves de paredes sin shaders. */
public class Esp {
    public static final String[] MODES = {"Outline", "Box", "2D", "Filled"};
    public static final int[] COLORS = {0xE11D2E, 0xFFFFFF, 0x33FF88, 0x33AAFF, 0xFFD633, 0xB366FF};
    private static final Matrix4f matrix = new Matrix4f();
    private static Vec3d cam = Vec3d.ZERO;
    private static float delta;
    private static boolean ready;

    static void register() {
        WorldRenderEvents.LAST.register(ctx -> {
            matrix.set(ctx.projectionMatrix()).mul(ctx.positionMatrix());
            cam = ctx.camera().getPos();
            delta = ctx.tickCounter().getTickDelta(false);
            ready = true;
        });
    }

    private static float[] project(DrawContext c, double x, double y, double z) {
        Vector4f v = matrix.transform(new Vector4f((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z), 1));
        if (v.w <= 0.05f) return null;
        return new float[]{(v.x / v.w * 0.5f + 0.5f) * c.getScaledWindowWidth(), (0.5f - v.y / v.w * 0.5f) * c.getScaledWindowHeight()};
    }

    private static void line(DrawContext c, float[] a, float[] b, int color) {
        if (a == null || b == null) return;
        float dx = b[0] - a[0], dy = b[1] - a[1];
        int len = (int) Math.min(4000, Math.ceil(Math.hypot(dx, dy)));
        var m = c.getMatrices();
        m.push();
        m.translate(a[0], a[1], 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.atan2(dy, dx)));
        c.fill(0, 0, len, 1, Theme.a(color, 255));
        m.pop();
    }

    private static void box(DrawContext c, Module m, Entity e, Vec3d p, int color) {
        double r = e.getWidth() / 2, h = e.getHeight();
        float[][] q = new float[8][];
        float x1 = Float.MAX_VALUE, y1 = Float.MAX_VALUE, x2 = -Float.MAX_VALUE, y2 = -Float.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            q[i] = project(c, p.x + ((i & 1) == 0 ? -r : r), p.y + ((i & 2) == 0 ? 0 : h), p.z + ((i & 4) == 0 ? -r : r));
            if (q[i] == null) return;
            x1 = Math.min(x1, q[i][0]); x2 = Math.max(x2, q[i][0]);
            y1 = Math.min(y1, q[i][1]); y2 = Math.max(y2, q[i][1]);
        }
        if (m.mode == 1) {
            for (int i = 0; i < 8; i++)
                for (int bit : new int[]{1, 2, 4}) if ((i & bit) == 0) line(c, q[i], q[i | bit], color);
        } else if (m.mode >= 2) {
            if (m.mode == 3) c.fill((int) x1, (int) y1, (int) x2, (int) y2, Theme.a(color, 60));
            c.drawBorder((int) x1, (int) y1, (int) (x2 - x1), (int) (y2 - y1), Theme.a(color, 255));
        }
    }

    private static void circle(DrawContext c, Vec3d p, double y, double r, int color) {
        float[] prev = null;
        for (int i = 0; i <= 32; i++) {
            float[] next = project(c, p.x + Math.cos(i * Math.PI / 16) * r, p.y + y, p.z + Math.sin(i * Math.PI / 16) * r);
            line(c, prev, next, color);
            prev = next;
        }
    }

    static void render(DrawContext c) {
        var mc = MinecraftClient.getInstance();
        if (!ready || mc.world == null || mc.player == null) return;
        float[] center = {c.getScaledWindowWidth() / 2f, c.getScaledWindowHeight() / 2f};
        var target = Modules.currentTarget();
        double time = System.currentTimeMillis() / 500.0;
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player) continue;
            boolean friend = Friends.is(e);
            Vec3d p = e.getLerpedPos(delta);
            double dist = mc.player.distanceTo(e);
            Module m = Modules.espFor(e);
            if (m != null && dist <= m.value) {
                int color = m.color >= 0 ? m.color : Theme.accent;
                box(c, m, e, p, color);
                if (m.tracer) line(c, center, project(c, p.x, p.y + e.getHeight() / 2, p.z), color);
            }
            if (e instanceof PlayerEntity && !friend && Modules.isOn("GhostESP") && dist < 64)
                for (int i = 0; i < 9; i++) {
                    double a = time * 2 + (i % 3) * 2.094 - (i / 3) * 0.3;
                    var s = project(c, p.x + Math.cos(a) * 0.6, p.y + 0.9 + Math.sin(a * 1.5) * 0.6, p.z + Math.sin(a) * 0.6);
                    int size = 3 - i / 3;
                    if (s != null) c.fill((int) s[0] - size, (int) s[1] - size, (int) s[0] + size, (int) s[1] + size, Theme.a(Theme.accent, 220 - i / 3 * 70));
                }
            if (e instanceof PlayerEntity && e instanceof LivingEntity l && Modules.isOn("Nametags") && dist < 96) {
                var s = project(c, p.x, p.y + e.getHeight() + 0.5, p.z);
                if (s == null) continue;
                String text = e.getName().getString() + " " + (int) (l.getHealth() + l.getAbsorptionAmount()) + "❤";
                int w = mc.textRenderer.getWidth(text), x = (int) s[0] - w / 2, y = (int) s[1] - 9;
                c.fill(x - 2, y - 2, x + w + 2, y + 10, Theme.a(Theme.bg, 180));
                c.drawTextWithShadow(mc.textRenderer, text, x, y, Theme.a(friend ? 0x33FF88 : Theme.text, 255));
            }
        }
        if (target != null && target.isAlive() && Modules.isOn("TargetESP")) {
            Vec3d p = target.getLerpedPos(delta);
            circle(c, p, (Math.sin(time * 2) + 1) / 2 * target.getHeight(), 0.8, Theme.accent);
        }
        if (Modules.isOn("CircleESP")) circle(c, mc.player.getLerpedPos(delta), 0.05, Modules.get("CircleESP").value, Theme.accent);
    }
}
