package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class Screens {
    static final Identifier LOGO = Identifier.of("z7client", "logo_white.png");
    static void logo(DrawContext c, int x, int y, int s) { c.drawTexture(RenderLayer::getGuiTextured, LOGO, x, y, 0, 0, s, s, s, s, Theme.a(Theme.accent, 255)); }
    static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    static String keyName(int k) { return k < 0 ? "ninguna" : InputUtil.Type.KEYSYM.createFromCode(k).getLocalizedText().getString(); }

    static abstract class Base extends Screen {
        Base(String t) { super(Text.literal(t)); }
        @Override public void renderBackground(DrawContext c, int mx, int my, float d) {
            c.fill(0, 0, width, height, Theme.a(Theme.bg, client.world == null ? 255 : 150));
        }
        ButtonWidget button(String t, int x, int y, int w, Runnable r) {
            return addDrawableChild(ButtonWidget.builder(Text.literal(t), b -> r.run()).dimensions(x, y, w, 20).build());
        }
        @Override public void removed() { Theme.save(); }
        @Override public boolean shouldPause() { return false; }
    }

    public static class Title extends Base {
        Title() { super("z7Client"); }
        @Override protected void init() {
            int x = width / 2 - 80, y = height / 2 - 10;
            button("Un jugador", x, y, 160, () -> client.setScreen(new SelectWorldScreen(this)));
            button("Multijugador", x, y + 24, 160, () -> client.setScreen(new MultiplayerScreen(this)));
            button("Opciones", x, y + 48, 160, () -> client.setScreen(new OptionsScreen(this, client.options)));
            button("Colores", x, y + 72, 78, () -> client.setScreen(new Colors(this)));
            button("Salir", x + 82, y + 72, 78, () -> client.scheduleStop());
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            logo(c, width / 2 - 32, height / 2 - 90, 64);
            Ui.centered(c, "z7Client", width / 2, height / 2 - 24, Theme.a(Theme.accent, 255));
        }
        @Override public boolean shouldCloseOnEsc() { return false; }
    }

    /** Menu principal: panel con borde de neon, tarjetas en dos columnas y particulas de fondo. */
    public static class Grid extends Base {
        static final String[] CATS = {"Todos", "Combate", "Bots", "Entrenar", "Movimiento", "Jugador", "ESP", "Visual", "HUD"};
        static final int W = 360, H = 220, ROW = 24;
        static int cat = 1;
        int scroll;
        String search = "";
        final long opened = System.currentTimeMillis();
        Grid() { super("Modulos"); }
        Module open;
        float drawer;
        boolean binding, sliding;
        static final int DW = 140;
        int dx() { return px() + W - Math.round(DW * drawer); }

        /** Panel lateral de ajustes del modulo. */
        void drawDrawer(DrawContext c) {
            int x = dx(), y = py() + 34;
            Ui.round(c, x, y, DW - 6, H - 40, 8, Theme.a(0x201E26, 252));
            Ui.text(c, open.name, x + 10, y + 8, Theme.a(Theme.accent, 255));
            Ui.round(c, x + 10, y + 26, DW - 26, 18, 6, open.on ? Theme.a(Theme.accent, 255) : 0x33FFFFFF);
            Ui.centered(c, open.on ? "Activado" : "Desactivado", x + (DW - 6) / 2, y + 31, Theme.a(Theme.text, 255));
            Ui.round(c, x + 10, y + 50, DW - 26, 18, 6, 0x22FFFFFF);
            Ui.centered(c, binding ? "Pulsa una tecla" : "Tecla: " + keyName(open.key), x + (DW - 6) / 2, y + 55, Theme.a(Theme.text, 255));
            if (open.label != null) {
                Ui.text(c, String.format("%.2f", open.value), x + 10, y + 76, Theme.a(Theme.text, 255));
                float f = (float) ((open.value - open.min) / (open.max - open.min));
                Ui.round(c, x + 10, y + 90, DW - 26, 4, 2, 0x33FFFFFF);
                Ui.round(c, x + 10, y + 90, Math.max(4, (int) ((DW - 26) * f)), 4, 2, Theme.a(Theme.accent, 255));
                Ui.round(c, x + 6 + (int) ((DW - 26) * f), y + 88, 8, 8, 4, Theme.a(Theme.text, 255));
            }
            Ui.round(c, x + 10, y + 108, DW - 26, 18, 6, 0x22FFFFFF);
            Ui.centered(c, "Mas opciones", x + (DW - 6) / 2, y + 113, Theme.a(Theme.text, 255));
            Ui.centered(c, "Cerrar", x + (DW - 6) / 2, y + H - 56, Theme.a(0x8A8890, 255));
        }
        void slide(double mx) {
            if (open == null || open.label == null) return;
            double f = Math.max(0, Math.min(1, (mx - dx() - 10) / (DW - 26)));
            open.value = open.min + Math.round(f * (open.max - open.min) / open.step) * open.step;
        }
        boolean clickDrawer(double mx, double my) {
            int x = dx(), y = py() + 34;
            if (open == null || !in(mx, my, x, y, DW - 6, H - 40)) return false;
            if (my >= y + 26 && my < y + 44) open.toggle();
            else if (my >= y + 50 && my < y + 68) binding = true;
            else if (my >= y + 84 && my < y + 100) { sliding = true; slide(mx); }
            else if (my >= y + 108 && my < y + 126) client.setScreen(new ModuleConfig(this, open));
            else if (my >= y + H - 62) open = null;
            return true;
        }
        @Override public boolean mouseDragged(double mx, double my, int b, double ax, double ay) {
            if (!sliding) return super.mouseDragged(mx, my, b, ax, ay);
            slide(mx);
            return true;
        }
        @Override public boolean mouseReleased(double mx, double my, int b) {
            sliding = false;
            return super.mouseReleased(mx, my, b);
        }
        int px() { return (width - W) / 2; }
        int py() { return (height - H) / 2; }
        java.util.List<Module> mods() {
            return Modules.ALL.stream().filter(m -> (cat == 0 || !search.isEmpty() || m.category.equals(CATS[cat]))
                && m.name.toLowerCase().contains(search.toLowerCase())).toList();
        }
        @Override protected void init() {
            int y = py() + H - 24;
            button("Estilo", px() + 8, y, 74, () -> client.setScreen(new Style(this)));
            button("Ajustes", px() + W - 108, 6 + py(), 52, () -> client.setScreen(new Settings(this)));
            button("HUD", px() + W - 52, 6 + py(), 42, () -> client.setScreen(new HudEditor(this)));
        }
        @Override public void renderBackground(DrawContext c, int mx, int my, float d) {
            int x = px(), y = py();
            c.fill(0, 0, width, height, 0x88000000);
            double t = System.currentTimeMillis() / 1000.0;
            if (Theme.menuParticles)
                for (int i = 0; i < 40; i++) {
                    float fx = (float) ((i * 97.3 + Math.sin(t * 0.4 + i) * 20 + width) % width);
                    float fy = (float) (height - (t * (6 + i % 7 * 3) + i * 53) % height);
                    Fx.sprite(c, i % 4 == 0 ? Fx.SPARK : Fx.GLOW, fx, fy, 6 + i % 5 * 2, Theme.mix(i % 10 / 10f), 150);
                }
            if (Theme.glow) {
                int pulse = (int) (8 + Math.sin(t * 2) * 3);
                for (int i = 6; i >= 1; i--)
                    Ui.round(c, x - i, y - i, W + i * 2, H + i * 2, Theme.radius + i, Theme.a(Theme.mix((float) (Math.sin(t) + 1) / 2), pulse));
            }
            Ui.round(c, x, y, W, H, Theme.radius, Theme.a(Theme.bg, Theme.opacity));
            for (int i = 0; i < W - 24; i += 4) c.fill(x + 12 + i, y + 29, x + 16 + i, y + 30, Theme.a(Theme.mix(i / (float) W), 255));
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            int x = px(), y = py(), text = Theme.a(Theme.text, 255), dim = Theme.a(0x8A8890, 255);
            Ui.text(c, "Z7 // CLIENT", x + 14, y + 12, Theme.a(Theme.accent, 255));
            Ui.round(c, x + 96, y + 8, W - 210, 16, 6, 0x18FFFFFF);
            Ui.text(c, search.isEmpty() ? "Buscar..." : search + "_", x + 102, y + 12, search.isEmpty() ? dim : text);
            for (int i = 0; i < CATS.length; i++) {
                int cy = y + 38 + i * 17;
                if (i == cat) Ui.round(c, x + 8, cy - 3, 74, 16, 6, Theme.a(Theme.accent, 70));
                Ui.text(c, CATS[i], x + 15, cy + 1, i == cat ? text : dim);
            }
            var list = mods();
            int slide = (int) (20 * Math.pow(1 - Math.min(1, (System.currentTimeMillis() - opened) / 250.0), 3));
            c.enableScissor(x + 88, y + 34, x + W - 6, y + H - 6);
            for (int i = 0; i < list.size(); i++) {
                Module m = list.get(i);
                int cx = x + 90 + (i % 2) * 132, cy = y + 36 + (i / 2) * ROW - scroll + slide;
                boolean over = in(mx, my, cx, cy, 128, 20);
                if (m.on) Ui.round(c, cx - 1, cy - 1, 130, 22, 7, Theme.a(Theme.accent, 220));
                Ui.round(c, cx, cy, 128, 20, 6, Theme.a(over ? 0x2A2830 : 0x17161B, 255));
                Ui.text(c, m.name, cx + 7, cy + 6, m.on ? text : dim);
                m.anim += ((m.on ? 1 : 0) - m.anim) * Math.min(1, d * 0.5f);
                Ui.round(c, cx + 104, cy + 6, 18, 8, 4, m.on ? Theme.a(Theme.mix(m.anim), 255) : 0x33FFFFFF);
                Ui.round(c, cx + 105 + Math.round(m.anim * 10), cy + 7, 6, 6, 3, text);
            }
            c.disableScissor();
            drawer += ((open != null ? 1 : 0) - drawer) * Math.min(1, d * 0.4f);
            if (open != null) drawDrawer(c);
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            if (clickDrawer(mx, my)) return true;
            if (super.mouseClicked(mx, my, b)) return true;
            int x = px(), y = py();
            for (int i = 0; i < CATS.length; i++)
                if (in(mx, my, x + 8, y + 35 + i * 17, 74, 16)) { cat = i; scroll = 0; search = ""; return true; }
            if (!in(mx, my, x + 88, y + 34, W - 94, H - 40)) return false;
            var list = mods();
            for (int i = 0; i < list.size(); i++)
                if (in(mx, my, x + 90 + (i % 2) * 132, y + 36 + (i / 2) * ROW - scroll, 128, 20)) {
                    if (b == 1) { open = list.get(i); binding = false; }
                    else list.get(i).toggle();
                    return true;
                }
            return false;
        }
        @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
            int max = Math.max(0, (mods().size() + 1) / 2 * ROW - (H - 44));
            scroll = Math.max(0, Math.min(max, scroll - (int) (v * ROW)));
            return true;
        }
        @Override public boolean charTyped(char ch, int mods) { search += ch; scroll = 0; return true; }
        @Override public boolean keyPressed(int k, int s, int m) {
            if (binding && open != null) { open.key = k == 256 ? -1 : k; binding = false; return true; }
            if (k == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
            return super.keyPressed(k, s, m);
        }
    }

    static class ModuleConfig extends Base {
        final Screen parent; final Module m; boolean binding;
        ModuleConfig(Screen p, Module m) { super(m.name); parent = p; this.m = m; }
        @Override protected void init() {
            int x = width / 2 - 80, y = height / 2 - 40;
            button(m.on ? "Activado" : "Desactivado", x, y, 160, () -> { m.toggle(); clearAndInit(); });
            button(binding ? "Pulsa una tecla..." : "Tecla: " + keyName(m.key), x, y + 24, 160, () -> { binding = true; clearAndInit(); });
            if (m.label != null) {
                button("-", x, y + 48, 30, () -> { m.value = Math.max(m.min, m.value - m.step); clearAndInit(); });
                button(m.label + ": " + String.format("%.2f", m.value), x + 32, y + 48, 96, () -> {});
                button("+", x + 130, y + 48, 30, () -> { m.value = Math.min(m.max, m.value + m.step); clearAndInit(); });
            }
            button("Volver", x, y + 78, 160, () -> client.setScreen(parent));
            if (m.name.equals("AutoCrit"))
                button("Atacar jugadores: " + (m.onlyPlayers ? "si" : "no"), x, y + 102, 160, () -> { m.onlyPlayers = !m.onlyPlayers; clearAndInit(); });
            if (m.category.equals("Bots"))
                button("Atacar tambien mobs: " + (m.onlyPlayers ? "si" : "no"), x, y + 102, 160, () -> { m.onlyPlayers = !m.onlyPlayers; clearAndInit(); });
            if (m.name.equals("TriggerBot")) {
                button("Solo jugadores: " + (m.onlyPlayers ? "si" : "no"), x, y + 102, 160, () -> { m.onlyPlayers = !m.onlyPlayers; clearAndInit(); });
                button("Solo con clic: " + (m.holdClick ? "si" : "no"), x, y + 126, 160, () -> { m.holdClick = !m.holdClick; clearAndInit(); });
            }
            if (m.name.equals("SkyColor"))
                button("Color del cielo", x, y + 102, 160, () -> client.setScreen(new Colors(this, m)));
            if (m.esp != null) {
                button("Modo: " + Esp.MODES[m.mode], x, y + 102, 160, () -> { m.mode = (m.mode + 1) % 4; clearAndInit(); });
                button("Color RGB", x, y + 126, 104, () -> client.setScreen(new Colors(this, m)));
                button("Tracer: " + (m.tracer ? "si" : "no"), x + 108, y + 126, 52, () -> { m.tracer = !m.tracer; clearAndInit(); });
            }
            if (m.name.equals("AntiStaff")) button("Administrar staff", x, y + 102, 160, () -> client.setScreen(new AntiStaffScreen(this)));
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            Ui.centered(c, m.name, width / 2, height / 2 - 66, Theme.a(Theme.accent, 255));
            Ui.centered(c, Desc.of(m.name), width / 2, height / 2 - 53, Theme.a(0xB8B8C0, 255));
            if (m.esp != null) c.fill(width / 2 + 84, height / 2 + 86, width / 2 + 104, height / 2 + 106,
                Theme.a(m.color >= 0 ? m.color : Theme.accent, 255));
        }
        @Override public boolean keyPressed(int k, int s, int mods) {
            if (!binding) return super.keyPressed(k, s, mods);
            m.key = k == 256 ? -1 : k; binding = false; clearAndInit(); return true;
        }
    }

    static class Style extends Base {
        final Screen parent;
        static final String[] NAMES = {"Rojo", "Neon", "Toxico", "Oro", "Hielo"};
        static final int[][] PRESETS = {{0xE11D2E, 0xFF7A3D, 0x0C0A0C}, {0xB026FF, 0x00E5FF, 0x0A0814},
            {0x39FF14, 0x00FFA3, 0x071008}, {0xFFC83D, 0xFF8A00, 0x100D06}, {0x3DA9FF, 0xB8F1FF, 0x070C14}};
        Style(Screen p) { super("Personalizar"); parent = p; }
        @Override protected void init() {
            int x = width / 2 - 100, y = height / 2 - 70;
            for (int i = 0; i < NAMES.length; i++) {
                int n = i;
                button(NAMES[i], x + i * 41, y, 39, () -> { Theme.accent = PRESETS[n][0]; Theme.accent2 = PRESETS[n][1]; Theme.bg = PRESETS[n][2]; });
            }
            button("Opacidad: " + Theme.opacity, x, y + 26, 200, () -> { Theme.opacity = Theme.opacity >= 255 ? 155 : Theme.opacity + 20; clearAndInit(); });
            button("Esquinas: " + Theme.radius, x, y + 50, 200, () -> { Theme.radius = Theme.radius >= 14 ? 2 : Theme.radius + 4; clearAndInit(); });
            button("Resplandor: " + (Theme.glow ? "si" : "no"), x, y + 74, 98, () -> { Theme.glow = !Theme.glow; clearAndInit(); });
            button("Particulas: " + (Theme.menuParticles ? "si" : "no"), x + 102, y + 74, 98, () -> { Theme.menuParticles = !Theme.menuParticles; clearAndInit(); });
            button("Colores RGB", x, y + 98, 98, () -> client.setScreen(new Colors(this)));
            button("Volver", x + 102, y + 98, 98, () -> client.setScreen(parent));
        }
    }

    static class Settings extends Base {
        final Screen parent; boolean binding;
        Settings(Screen p) { super("Ajustes"); parent = p; }
        @Override protected void init() {
            int x = width / 2 - 90, y = height / 2 - 60;
            button(binding ? "Pulsa una tecla..." : "Abrir menu: " + Client.menuKey.getBoundKeyLocalizedText().getString(), x, y, 180, () -> { binding = true; clearAndInit(); });
            button("Estilo: " + (Theme.panelStyle ? "Paneles" : "Tarjetas"), x, y + 24, 180, () -> { Theme.panelStyle = !Theme.panelStyle; clearAndInit(); });
            button("Menus z7: " + (Theme.customMenus ? "si" : "no"), x, y + 72, 180, () -> { Theme.customMenus = !Theme.customMenus; clearAndInit(); });
            button("Amigos", x, y + 96, 88, () -> client.setScreen(new FriendsScreen(this)));
            button("Perfiles", x + 92, y + 96, 88, () -> client.setScreen(new ProfilesScreen(this)));
            button("Volver", x, y + 120, 180, () -> client.setScreen(parent));
        }
        @Override public boolean keyPressed(int k, int s, int mods) {
            if (!binding) return super.keyPressed(k, s, mods);
            if (k != 256) {
                Client.menuKey.setBoundKey(InputUtil.Type.KEYSYM.createFromCode(k));
                net.minecraft.client.option.KeyBinding.updateKeysByCode();
                client.options.write();
            }
            binding = false; clearAndInit(); return true;
        }
    }

    static class Colors extends Base {
        final Screen parent;
        static final String[] NAMES = {"Principal", "Fondo", "Texto"};
        int sel;
        final Module target;
        Colors(Screen p) { this(p, null); }
        Colors(Screen p, Module m) { super("Colores"); parent = p; target = m; }
        int get() {
            if (target != null) return target.color >= 0 ? target.color : Theme.accent;
            return sel == 0 ? Theme.accent : sel == 1 ? Theme.bg : Theme.text;
        }
        void set(int v) { if (target != null) target.color = v; else if (sel == 0) Theme.accent = v; else if (sel == 1) Theme.bg = v; else Theme.text = v; }
        @Override protected void init() {
            int x = width / 2 - 100, y = height / 2 - 70;
            for (int i = 0; i < 3 && target == null; i++) { int n = i; button(NAMES[i], x + i * 68, y, 64, () -> sel = n); }
            button(target == null ? "Rojo y negro" : "Usar color del tema", x, y + 110, 98, () -> {
                if (target != null) target.color = -1;
                else { Theme.accent = 0xE11D2E; Theme.bg = 0x0C0A0C; Theme.text = 0xF5F5F5; }
            });
            button("Volver", x + 102, y + 110, 98, () -> client.setScreen(parent));
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            int x = width / 2 - 100, y = height / 2 - 40;
            for (int i = 0; i < 3; i++) {
                int shift = 16 - i * 8, v = (get() >> shift) & 255;
                c.fill(x, y + i * 20, x + 200, y + i * 20 + 14, 0xFF333333);
                c.fill(x, y + i * 20, x + v * 200 / 255, y + i * 20 + 14, 0xFF000000 | (255 << shift));
                c.drawTextWithShadow(textRenderer, "RGB".charAt(i) + " " + v, x + 4, y + i * 20 + 3, 0xFFFFFFFF);
            }
            c.fill(x, y + 62, x + 200, y + 72, 0xFF000000 | get());
        }
        void slide(double mx, double my) {
            int x = width / 2 - 100, y = height / 2 - 40;
            for (int i = 0; i < 3; i++) if (in(mx, my, x - 4, y + i * 20, 208, 14)) {
                int shift = 16 - i * 8, v = Math.max(0, Math.min(255, (int) ((mx - x) * 255 / 200)));
                set(get() & ~(255 << shift) | (v << shift));
            }
        }
        @Override public boolean mouseClicked(double mx, double my, int b) { slide(mx, my); return super.mouseClicked(mx, my, b); }
        @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) { slide(mx, my); return true; }
    }

    static class HudEditor extends Base {
        final Screen parent;
        Hud.Widget drag;
        double ox, oy;
        HudEditor(Screen p) { super("HUD"); parent = p; }
        @Override protected void init() { button("Volver", width / 2 - 40, height - 28, 80, () -> client.setScreen(parent)); }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            for (var w : Hud.WIDGETS) Hud.draw(c, w, true);
            c.drawCenteredTextWithShadow(textRenderer, "Arrastra | rueda: tamano | clic derecho: ocultar", width / 2, height - 42, Theme.a(Theme.text, 255));
        }
        Hud.Widget at(double mx, double my) {
            for (var w : Hud.WIDGETS) {
                int x = Math.max(0, Math.min((int) (w.x * width), width - w.w)), y = Math.max(0, Math.min((int) (w.y * height), height - w.h));
                if (in(mx, my, x, y, w.w, w.h)) return w;
            }
            return null;
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            if (super.mouseClicked(mx, my, b)) return true;
            var w = at(mx, my);
            if (w == null) return false;
            if (b == 1) w.visible = !w.visible;
            else { drag = w; ox = mx - w.x * width; oy = my - w.y * height; }
            return true;
        }
        @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
            if (drag == null) return false;
            drag.x = Math.max(0, Math.min(mx - ox, width - drag.w)) / width;
            drag.y = Math.max(0, Math.min(my - oy, height - drag.h)) / height;
            return true;
        }
        @Override public boolean mouseReleased(double mx, double my, int b) { drag = null; return super.mouseReleased(mx, my, b); }
        @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
            var w = at(mx, my);
            if (w != null) w.scale = Math.max(0.5f, Math.min(2.5f, w.scale + (float) v * 0.1f));
            return true;
        }
    }
}
