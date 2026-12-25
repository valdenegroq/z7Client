package berny.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.Vec3d;

public class Freecam {
    public static boolean active;
    public static Vec3d pos;
    public static float yaw, pitch;
    private static long last;

    static void start() { active = true; pos = null; }
    static void stop() { active = false; }

    /** Tecla fisica: asi la camara no sigue las teclas que pulsa un bot. */
    private static boolean down(KeyBinding k) {
        var key = InputUtil.fromTranslationKey(k.getBoundKeyTranslationKey());
        return key.getCategory() == InputUtil.Type.KEYSYM
            && InputUtil.isKeyPressed(MinecraftClient.getInstance().getWindow().getHandle(), key.getCode());
    }

    public static void update(Vec3d start, float startYaw, float startPitch) {
        long now = System.nanoTime();
        if (pos == null) { pos = start; yaw = startYaw; pitch = startPitch; last = now; }
        double dt = Math.min(0.1, (now - last) / 1e9);
        last = now;
        var mc = MinecraftClient.getInstance();
        if (mc.currentScreen != null) return;
        var o = mc.options;
        double f = (down(o.forwardKey) ? 1 : 0) - (down(o.backKey) ? 1 : 0);
        double s = (down(o.leftKey) ? 1 : 0) - (down(o.rightKey) ? 1 : 0);
        double up = (down(o.jumpKey) ? 1 : 0) - (down(o.sneakKey) ? 1 : 0);
        double speed = Modules.get("Freecam").value * (down(o.sprintKey) ? 2.5 : 1) * dt;
        double r = Math.toRadians(yaw);
        pos = pos.add((-Math.sin(r) * f + Math.cos(r) * s) * speed, up * speed, (Math.cos(r) * f + Math.sin(r) * s) * speed);
    }
}
