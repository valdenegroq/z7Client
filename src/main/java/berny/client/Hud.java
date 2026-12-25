package berny.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import java.util.*;
import java.util.function.Supplier;

/** Widgets del HUD. Posicion en fraccion de pantalla y tamano independiente de la escala de GUI. */
public class Hud {
    static class Widget {
        final String id;
        final Supplier<List<String>> lines;
        double x, y;
        float scale = 1;
        boolean visible = true;
        int w, h; // tamano en pantalla del ultimo dibujado
        java.util.function.BiFunction<DrawContext, Boolean, int[]> custom;
        Widget(String id, double x, double y, java.util.function.BiFunction<DrawContext, Boolean, int[]> custom) {
            this.id = id; this.x = x; this.y = y; this.custom = custom; this.lines = null;
        }
        Widget(String id, double x, double y, Supplier<List<String>> lines) { this.id = id; this.x = x; this.y = y; this.lines = lines; }
        float factor() { return (float) (scale * 2 / MinecraftClient.getInstance().getWindow().getScaleFactor()); }
        int px(DrawContext c) { return Math.max(0, Math.min((int) (x * c.getScaledWindowWidth()), c.getScaledWindowWidth() - w)); }
        int py(DrawContext c) { return Math.max(0, Math.min((int) (y * c.getScaledWindowHeight()), c.getScaledWindowHeight() - h)); }
    }

    static final List<Widget> WIDGETS = List.of(
        new Widget("Keystrokes", 0.02, 0.62, Glass::keystrokes),
        new Widget("Armadura", 0.86, 0.6, Glass::armor),
        new Widget("Pociones", 0.02, 0.3, Glass::potions),
        new Widget("Teclas", 0.02, 0.16, Glass::binds),
        new Widget("Watermark", 0.01, 0.01, () -> {
            var mc = MinecraftClient.getInstance();
            var e = mc.player == null ? null : mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
            return List.of("z7Client | " + (e == null ? 0 : e.getLatency()) + " ms | " + mc.getCurrentFps() + " fps");
        }),
        new Widget("Info", 0.01, 0.07, () -> Modules.ALL.stream().filter(m -> m.on && m.hud != null && !m.name.equals("AntiStaff"))
            .map(m -> m.hud.get()).toList()),
        new Widget("ModuleList", 0.85, 0.01, () -> Modules.ALL.stream().filter(m -> m.on).map(m -> m.name)
            .sorted(Comparator.comparingInt(String::length).reversed()).toList()),
        new Widget("AntiStaff", 0.01, 0.55, () -> Modules.isOn("AntiStaff") ? berny.client.staff.AntiStaffManager.lines() : List.of()),
        new Widget("Notificaciones", 0.75, 0.75, () -> {
            long now = System.currentTimeMillis();
            Modules.NOTES.removeIf(n -> now - n.time() > 2500);
            return Modules.isOn("Notifications") ? Modules.NOTES.stream().map(n -> n.text()).toList() : List.of();
        }));

    static void draw(DrawContext c, Widget w, boolean editing) {
        if (w.custom != null) {
            float k = w.factor();
            var ms = c.getMatrices();
            ms.push();
            ms.translate(w.px(c), w.py(c), 0);
            ms.scale(k, k, 1);
            int[] size = w.custom.apply(c, editing);
            ms.pop();
            if (size != null) { w.w = (int) (size[0] * k); w.h = (int) (size[1] * k); }
            return;
        }
        List<String> lines = w.lines.get();
        if (lines.isEmpty()) { if (!editing) return; lines = List.of(w.id); }
        int width = lines.stream().mapToInt(Ui::width).max().orElse(0) + 10, height = lines.size() * 10 + 4;
        float f = w.factor();
        w.w = (int) (width * f);
        w.h = (int) (height * f);
        var m = c.getMatrices();
        m.push();
        m.translate(w.px(c), w.py(c), 0);
        m.scale(f, f, 1);
        Glass.panel(c, 0, 0, width, height, 7);
        for (int i = 0; i < lines.size(); i++) {
            int color = lines.get(i).contains("[ALERT]") ? 0xFF4444 : lines.get(i).contains("[VANISH]") ? 0xFFAA33 : Theme.text;
            Ui.text(c, lines.get(i), 5, 3 + i * 10, Theme.a(color, 255));
        }
        m.pop();
    }

    static void render(DrawContext c) {
        for (Widget w : WIDGETS) if (w.visible) draw(c, w, false);
    }
}
