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
    private static final java.util.Map<net.minecraft.util.math.BlockPos, Long> trail = new java.util.HashMap<>();

    static void register() {
        WorldRenderEvents.LAST.register(ctx -> {
            matrix.set(ctx.projectionMatrix()).mul(ctx.positionMatrix());
            cam = ctx.camera().getPos();
            scaleY = ctx.projectionMatrix().m11();
            delta = ctx.tickCounter().getTickDelta(false);
            ready = true;
            Bots.frame();
        });
    }

    private static float scaleY = 1;
    static float size(DrawContext c, float world, float depth) { return world * scaleY * c.getScaledWindowHeight() / 2 / depth; }

    static float[] project(DrawContext c, double x, double y, double z) {
        Vector4f v = matrix.transform(new Vector4f((float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z), 1));
        if (v.w <= 0.05f) return null;
        return new float[]{(v.x / v.w * 0.5f + 0.5f) * c.getScaledWindowWidth(), (0.5f - v.y / v.w * 0.5f) * c.getScaledWindowHeight(), v.w};
    }

    private static void line(DrawContext c, float[] a, float[] b, int color) { line(c, a, b, color, 255); }

    private static void line(DrawContext c, float[] a, float[] b, int color, int alpha) {
        if (a == null || b == null) return;
        float dx = b[0] - a[0], dy = b[1] - a[1];
        int len = (int) Math.min(4000, Math.ceil(Math.hypot(dx, dy)));
        var m = c.getMatrices();
        m.push();
        m.translate(a[0], a[1], 0);
        m.multiply(RotationAxis.POSITIVE_Z.rotation((float) Math.atan2(dy, dx)));
        c.fill(0, 0, len, 1, Theme.a(color, alpha));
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

    static void circle(DrawContext c, Vec3d p, double y, double r, int color, int alpha) {
        float[] prev = null;
        for (int i = 0; i <= 32; i++) {
            float[] next = project(c, p.x + Math.cos(i * Math.PI / 16) * r, p.y + y, p.z + Math.sin(i * Math.PI / 16) * r);
            line(c, prev, next, color, alpha);
            prev = next;
        }
    }

    private static void block(DrawContext c, Extra.Mark mark) {
        var b = mark.pos();
        float[][] q = new float[8][];
        for (int i = 0; i < 8; i++)
            q[i] = project(c, b.getX() + (i & 1), b.getY() + ((i >> 1) & 1), b.getZ() + ((i >> 2) & 1));
        for (int i = 0; i < 8; i++)
            for (int bit : new int[]{1, 2, 4}) if ((i & bit) == 0) line(c, q[i], q[i | bit], mark.color());
    }

    private static void wings(DrawContext c, Vec3d p, float bodyYaw, double time) {
        double r = Math.toRadians(bodyYaw), flap = Math.sin(time * 2) * 0.25;
        double fx = -Math.sin(r), fz = Math.cos(r);
        for (int side : new int[]{-1, 1}) {
            var root = project(c, p.x - fx * 0.25, p.y + 1.3, p.z - fz * 0.25);
            float[] prev = null;
            for (int i = 0; i <= 6; i++) {
                double out = side * (0.25 + i * 0.18), back = 0.3 + i * 0.07 + flap * i * 0.1;
                var tip = project(c, p.x + Math.cos(r) * out - fx * back, p.y + 1.9 - i * i * 0.035, p.z + Math.sin(r) * out - fz * back);
                line(c, root, tip, Theme.mix(i / 6f), 200);
                line(c, prev, tip, Theme.mix(i / 6f), 255);
                prev = tip;
            }
        }
    }

    private static void cape(DrawContext c, Vec3d p, float bodyYaw, double time) {
        double r = Math.toRadians(bodyYaw), fx = -Math.sin(r), fz = Math.cos(r), rx = Math.cos(r), rz = Math.sin(r);
        float[] left = null, right = null;
        for (int i = 0; i <= 8; i++) {
            double back = 0.18 + i * 0.035 + Math.sin(time * 3 + i * 0.6) * 0.012 * i, y = p.y + 1.4 - i * 0.11;
            var a = project(c, p.x - fx * back - rx * 0.28, y, p.z - fz * back - rz * 0.28);
            var b = project(c, p.x - fx * back + rx * 0.28, y, p.z - fz * back + rz * 0.28);
            line(c, a, b, Theme.mix(i / 8f), 230);
            line(c, left, a, Theme.mix(i / 8f), 255);
            line(c, right, b, Theme.mix(i / 8f), 255);
            left = a;
            right = b;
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
                    if (s != null) Fx.sprite(c, Fx.SPARK, s[0], s[1], (int) size(c, 0.35f - i / 3 * 0.08f, s[2]), Theme.accent, 230 - i / 3 * 70);
                }
            if (e instanceof PlayerEntity && e instanceof LivingEntity l && Modules.isOn("Nametags") && dist < 96) {
                var s = project(c, p.x, p.y + e.getHeight() + 0.5, p.z);
                if (s == null) continue;
                String text = e.getName().getString() + " " + (int) (l.getHealth() + l.getAbsorptionAmount()) + "❤";
                int w = Ui.width(text), x = (int) s[0] - w / 2, y = (int) s[1] - 9;
                Ui.round(c, x - 4, y - 3, w + 8, 14, 5, Theme.a(Theme.bg, 190));
                Ui.text(c, text, x, y, Theme.a(friend ? 0x33FF88 : Theme.text, 255));
            }
        }
        if (target != null && target.isAlive() && Modules.isOn("TargetESP")) {
            Vec3d p = target.getLerpedPos(delta);
            for (int i = 0; i < 6; i++)
                circle(c, p, (Math.sin(time * 2 - i * 0.12) + 1) / 2 * target.getHeight(), 0.8, Theme.accent, 240 - i * 38);
        }
        if (Modules.isOn("CircleESP")) circle(c, mc.player.getLerpedPos(delta), 0.05, Modules.get("CircleESP").value, Theme.accent, 200);
        if (Modules.isOn("ChinaHat") && !mc.options.getPerspective().isFirstPerson())
            for (int i = 0; i < 6; i++)
                circle(c, mc.player.getLerpedPos(delta), mc.player.getHeight() + 0.05 + i * 0.05, 0.6 - i * 0.1, Theme.accent, 230);
        for (var list : java.util.List.of(Extra.storage, Extra.spawners, Extra.holes))
            for (var mark : list) block(c, mark);
        if (Modules.isOn("Crosshair")) {
            int x = c.getScaledWindowWidth() / 2, y = c.getScaledWindowHeight() / 2;
            Ui.round(c, x - 2, y - 2, 4, 4, 2, Theme.a(Theme.accent, 255));
        }
        if (Modules.isOn("Wings") && !mc.options.getPerspective().isFirstPerson()) wings(c, mc.player.getLerpedPos(delta), mc.player.bodyYaw, time);
        if (Modules.isOn("Cape") && !mc.options.getPerspective().isFirstPerson())
            cape(c, mc.player.getLerpedPos(delta), mc.player.bodyYaw, time);
        if (Modules.isOn("TargetSquare") && target != null && target.isAlive()) {
            var s = project(c, target.getX(), target.getY() + target.getHeight() / 2, target.getZ());
            if (s != null) {
                float r = size(c, 0.7f, s[2]);
                float[][] q = new float[4][];
                for (int i = 0; i < 4; i++)
                    q[i] = new float[]{s[0] + (float) Math.cos(time + i * Math.PI / 2) * r, s[1] + (float) Math.sin(time + i * Math.PI / 2) * r};
                for (int i = 0; i < 4; i++) line(c, q[i], q[(i + 1) % 4], Theme.mix(i / 3f), 255);
            }
        }
        var me = mc.player.getLerpedPos(delta);
        if (Modules.isOn("Halo") && !mc.options.getPerspective().isFirstPerson())
            for (int i = 0; i < 3; i++)
                circle(c, me, mc.player.getHeight() + 0.32 + i * 0.015, 0.36 - i * 0.015, Theme.mix(i / 3f), 255 - i * 50);
        if (Modules.isOn("TargetGlow") && target != null && target.isAlive()) {
            var s = project(c, target.getX(), target.getY() + target.getHeight() / 2, target.getZ());
            if (s != null) {
                int size = Math.min(160, (int) size(c, 2.6f + (float) Math.sin(time * 3) * 0.3f, s[2]));
                Fx.sprite(c, Fx.GLOW, s[0], s[1], size, Theme.accent, 150);
                Fx.sprite(c, Fx.GLOW, s[0], s[1], size / 2, 0xFFFFFF, 90);
            }
        }
        if (Modules.isOn("BlockTrail")) {
            var below = mc.player.getBlockPos().down();
            if (mc.player.isOnGround()) trail.put(below, System.currentTimeMillis());
            trail.values().removeIf(t -> System.currentTimeMillis() - t > 1500);
            for (var e : trail.entrySet()) {
                var b = e.getKey();
                int alpha = (int) (220 * (1 - (System.currentTimeMillis() - e.getValue()) / 1500.0));
                float[][] q = {project(c, b.getX(), b.getY() + 1.02, b.getZ()), project(c, b.getX() + 1, b.getY() + 1.02, b.getZ()),
                    project(c, b.getX() + 1, b.getY() + 1.02, b.getZ() + 1), project(c, b.getX(), b.getY() + 1.02, b.getZ() + 1)};
                for (int i = 0; i < 4; i++) line(c, q[i], q[(i + 1) % 4], Theme.accent, Math.max(0, alpha));
            }
        }
        Fx.render(c);
        Vega.render(c);
    }
}
