package berny.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import java.util.*;

/** Estilo "vidrio liquido" y widgets graficos del HUD. */
public final class Glass {
    static void panel(DrawContext c, int x, int y, int w, int h, int r) {
        Ui.round(c, x, y, w, h, r, Theme.a(0xFFFFFF, 38));                       // borde
        Ui.round(c, x + 1, y + 1, w - 2, h - 2, r - 1, Theme.a(Theme.bg, 120));  // cuerpo translucido
        Ui.round(c, x + 2, y + 2, w - 4, Math.max(2, Math.min(9, h / 3)), r - 2, Theme.a(0xFFFFFF, 16)); // reflejo
        c.fill(x + r, y, x + w - r, y + 1, Theme.a(Theme.accent, 150));
    }

    private static final float[] press = new float[7];
    private static final ArrayDeque<Long> left = new ArrayDeque<>(), right = new ArrayDeque<>();
    private static boolean wasL, wasR;

    private static void key(DrawContext c, int i, boolean down, String label, int x, int y, int w) {
        press[i] += ((down ? 1 : 0) - press[i]) * 0.35f;
        panel(c, x, y, w, 20, 6);
        if (press[i] > 0.05f) Ui.round(c, x + 1, y + 1, w - 2, 18, 5, Theme.a(Theme.accent, (int) (190 * press[i])));
        Ui.centered(c, label, x + w / 2, y + 6, Theme.a(Theme.text, 255));
    }

    static int[] keystrokes(DrawContext c, boolean editing) {
        if (!editing && !Modules.isOn("Keystrokes")) return null;
        var o = MinecraftClient.getInstance().options;
        boolean l = o.attackKey.isPressed(), r = o.useKey.isPressed();
        long now = System.currentTimeMillis();
        if (l && !wasL) left.add(now);
        if (r && !wasR) right.add(now);
        wasL = l; wasR = r;
        left.removeIf(t -> now - t > 1000);
        right.removeIf(t -> now - t > 1000);
        key(c, 0, o.forwardKey.isPressed(), "W", 22, 0, 20);
        key(c, 1, o.leftKey.isPressed(), "A", 0, 22, 20);
        key(c, 2, o.backKey.isPressed(), "S", 22, 22, 20);
        key(c, 3, o.rightKey.isPressed(), "D", 44, 22, 20);
        key(c, 4, l, left.size() + " CPS", 0, 44, 31);
        key(c, 5, r, right.size() + " CPS", 33, 44, 31);
        key(c, 6, o.jumpKey.isPressed(), "---", 0, 66, 64);
        return new int[]{64, 86};
    }

    /** Armadura y mano: icono del objeto y porcentaje de durabilidad. */
    static int[] armor(DrawContext c, boolean editing) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || (!editing && !Modules.isOn("ArmorHUD"))) return null;
        List<ItemStack> items = new ArrayList<>();
        for (var s : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND})
            if (!mc.player.getEquippedStack(s).isEmpty()) items.add(mc.player.getEquippedStack(s));
        if (items.isEmpty()) return null;
        int h = items.size() * 18 + 4;
        panel(c, 0, 0, 56, h, 7);
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = items.get(i);
            int y = 3 + i * 18, pct = s.isDamageable() ? 100 * (s.getMaxDamage() - s.getDamage()) / s.getMaxDamage() : -1;
            c.drawItem(s, 3, y);
            String text = pct >= 0 ? pct + "%" : "x" + s.getCount();
            Ui.text(c, text, 23, y + 4, Theme.a(pct >= 0 && pct < 25 ? 0xFF5555 : Theme.text, 255));
        }
        return new int[]{56, h};
    }

    private static int[] list(DrawContext c, String title, List<String> rows) {
        int w = Ui.width(title) + 20;
        for (String r : rows) w = Math.max(w, Ui.width(r) + 14);
        int h = 18 + rows.size() * 11;
        panel(c, 0, 0, w, h, 7);
        Ui.text(c, title, 7, 5, Theme.a(Theme.accent, 255));
        for (int i = 0; i < rows.size(); i++) Ui.text(c, rows.get(i), 7, 17 + i * 11, Theme.a(Theme.text, 255));
        return new int[]{w, h};
    }

    static int[] potions(DrawContext c, boolean editing) {
        var mc = MinecraftClient.getInstance();
        if (mc.player == null || (!editing && !Modules.isOn("PotionHUD"))) return null;
        List<String> rows = new ArrayList<>();
        for (var e : mc.player.getStatusEffects()) {
            int sec = e.getDuration() / 20;
            rows.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1)
                + "  " + (sec / 60) + ":" + String.format("%02d", sec % 60));
        }
        return rows.isEmpty() && !editing ? null : list(c, "Pociones", rows);
    }

    static int[] binds(DrawContext c, boolean editing) {
        if (!editing && !Modules.isOn("KeybindHUD")) return null;
        var rows = Modules.ALL.stream().filter(m -> m.key >= 0).map(m -> m.name + "  [" + Screens.keyName(m.key) + "]").toList();
        return rows.isEmpty() && !editing ? null : list(c, "Teclas", rows);
    }
}
