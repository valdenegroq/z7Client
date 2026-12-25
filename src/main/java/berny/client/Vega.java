package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import static berny.client.Modules.*;

/** Estrellas, anillos, luciernagas y panel del objetivo. */
public class Vega {
    private static float bar = 1, show;

    static void init() {
        tick("HitStars", "Visual", () -> {
            var t = currentTarget();
            if (t == null || t.hurtTime != 9) return;
            for (int i = 0; i < 14; i++) {
                Vec3d off = new Vec3d(Math.random() - 0.5, Math.random() - 0.5, Math.random() - 0.5);
                Fx.spawn(t.getPos().add(off.x * 1.6, t.getHeight() / 2 + off.y * 1.8, off.z * 1.6), off.multiply(0.8), 700, 0.3f, Fx.SPARK);
            }
        });
        tick("HitRings", "Visual", () -> {
            var t = currentTarget();
            if (t != null && t.hurtTime == 9)
                Fx.wave(t.getPos().add(Math.random() * 2 - 1, Math.random() * 1.5, Math.random() * 2 - 1), 900, 0.7);
        });
        tick("Fireflies", "Visual", () -> {
            if (mc.player.age % 2 != 0) return;
            Vec3d at = mc.player.getPos().add(Math.random() * 24 - 12, Math.random() * 7, Math.random() * 24 - 12);
            Vec3d vel = new Vec3d(Math.random() * 3 - 1.5, Math.random() + 0.8, Math.random() * 3 - 1.5);
            for (int i = 0; i < 4; i++)
                Fx.glow(at.subtract(vel.multiply(i * 0.05)), vel, 1600 - i * 200, 0.2f - i * 0.04f);
        });
        add("ScreenTint", "Visual");
        add("TargetHUD", "Visual");
    }

    static void render(DrawContext c) {
        int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
        if (isOn("ScreenTint")) c.fill(0, 0, w, h, Theme.a(Theme.accent, 28));
        LivingEntity t = currentTarget();
        if (!isOn("TargetHUD") || t == null || !t.isAlive()) { show = 0; return; }
        show += (1 - show) * 0.15f;
        int x = w / 2 - 60, y = 24 - Math.round((1 - show) * 50);
        Ui.round(c, x - 1, y - 1, 122, 40, 8, Theme.a(Theme.accent, 170));
        Ui.round(c, x, y, 120, 38, 7, Theme.a(Theme.bg, 225));
        if (t instanceof AbstractClientPlayerEntity p) PlayerSkinDrawer.draw(c, p.getSkinTextures(), x + 5, y + 5, 28);
        else Ui.round(c, x + 5, y + 5, 28, 28, 6, Theme.a(Theme.accent, 120));
        Ui.text(c, t.getName().getString(), x + 39, y + 6, Theme.a(Theme.text, 255));
        float hp = Math.min(1, (t.getHealth() + t.getAbsorptionAmount()) / t.getMaxHealth());
        bar += (hp - bar) * 0.1f;
        Ui.round(c, x + 39, y + 27, 74, 6, 3, 0x33FFFFFF);
        Ui.round(c, x + 39, y + 27, Math.max(6, (int) (74 * bar)), 6, 3, Theme.a(Theme.accent, 255));
        Ui.text(c, String.format("%.1f hp", t.getHealth() + t.getAbsorptionAmount()), x + 39, y + 16, Theme.a(0xB0B0B8, 255));
    }
}
