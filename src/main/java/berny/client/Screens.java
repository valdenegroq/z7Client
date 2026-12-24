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
    static final Identifier LOGO = Identifier.of("z7client", "logo.png");
    static void logo(DrawContext c, int x, int y, int s) { c.drawTexture(RenderLayer::getGuiTextured, LOGO, x, y, 0, 0, s, s, s, s); }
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
            c.drawCenteredTextWithShadow(textRenderer, "z7Client", width / 2, height / 2 - 24, Theme.a(Theme.accent, 255));
        }
        @Override public boolean shouldCloseOnEsc() { return false; }
    }

    /** Selector de modulos estilo Lunar: barra lateral + tarjetas. */
    public static class Grid extends Base {
        static final String[] CATS = {"Todos", "Combate", "Movimiento", "Jugador", "ESP", "Visual", "HUD"};
        static int cat;
        int scroll;
        final long opened = System.currentTimeMillis();
        String search = "";
        Grid() { super("Modulos"); }
        int px() { return width / 2 - (80 + Theme.columns * 92) / 2; }
        java.util.List<Module> mods() {
            return Modules.ALL.stream().filter(m -> (cat == 0 || m.category.equals(CATS[cat]))
                && m.name.toLowerCase().contains(search.toLowerCase())).toList();
        }
        @Override protected void init() {
            int x = px(), w = 80 + Theme.columns * 92;
            button("Colores", x + w - 182, 8, 58, () -> client.setScreen(new Colors(this)));
            button("Ajustes", x + w - 122, 8, 58, () -> client.setScreen(new Settings(this)));
            button("HUD", x + w - 62, 8, 58, () -> client.setScreen(new HudEditor(this)));
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            int x = px(), w = 80 + Theme.columns * 92;
            logo(c, x, 6, 24);
            c.drawTextWithShadow(textRenderer, search.isEmpty() ? "Escribe para buscar" : search + "_", x + 30, 14, Theme.a(Theme.text, 255));
            c.fill(x, 34, x + w, height - 8, Theme.a(Theme.bg, 235));
            c.fill(x, 34, x + w, 36, Theme.a(Theme.accent, 255));
            for (int i = 0; i < CATS.length; i++) {
                int y = 42 + i * 18;
                if (i == cat) c.fill(x + 4, y, x + 76, y + 16, Theme.a(Theme.accent, 255));
                c.drawTextWithShadow(textRenderer, CATS[i], x + 9, y + 4, Theme.a(Theme.text, 255));
            }
            var list = mods();
            c.enableScissor(x + 80, 40, x + w, height - 10);
            int slide = (int) (24 * Math.pow(1 - Math.min(1, (System.currentTimeMillis() - opened) / 220.0), 3));
            for (int i = 0; i < list.size(); i++) {
                Module m = list.get(i);
                int cx = x + 80 + (i % Theme.columns) * 92, cy = 42 + (i / Theme.columns) * 40 - scroll + slide;
                Ui.round(c, cx, cy, 88, 36, 5, Theme.a(m.on ? Theme.accent : 0x3A3236, 255));
                Ui.round(c, cx + 1, cy + 1, 86, 34, 4, Theme.a(in(mx, my, cx, cy, 88, 36) ? 0x2A2226 : 0x181416, 255));
                m.anim += ((m.on ? 1 : 0) - m.anim) * Math.min(1, d * 0.5f);
                c.drawTextWithShadow(textRenderer, textRenderer.trimToWidth(m.name, 82), cx + 4, cy + 5, Theme.a(Theme.text, 255));
                Ui.round(c, cx + 4, cy + 20, 26, 12, 6, Theme.a(m.on ? Theme.accent : 0x444044, 255));
                Ui.round(c, cx + 5 + Math.round(m.anim * 14), cy + 21, 10, 10, 5, Theme.a(Theme.text, 255));
                c.drawTextWithShadow(textRenderer, "⚙", cx + 72, cy + 22, Theme.a(Theme.text, 255));
            }
            c.disableScissor();
        }
        @Override public boolean mouseClicked(double mx, double my, int b) {
            if (super.mouseClicked(mx, my, b)) return true;
            int x = px();
            for (int i = 0; i < CATS.length; i++)
                if (in(mx, my, x + 4, 42 + i * 18, 72, 16)) { cat = i; scroll = 0; return true; }
            if (my < 40 || my > height - 10) return false;
            var list = mods();
            for (int i = 0; i < list.size(); i++) {
                int cx = x + 80 + (i % Theme.columns) * 92, cy = 42 + (i / Theme.columns) * 40 - scroll;
                if (!in(mx, my, cx, cy, 88, 36)) continue;
                if (b == 1 || mx > cx + 62) client.setScreen(new ModuleConfig(this, list.get(i)));
                else list.get(i).toggle();
                return true;
            }
            return false;
        }
        @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
            int max = Math.max(0, (mods().size() + Theme.columns - 1) / Theme.columns * 40 - (height - 54));
            scroll = Math.max(0, Math.min(max, scroll - (int) (v * 20)));
            return true;
        }
        @Override public boolean charTyped(char ch, int mods) { search += ch; scroll = 0; return true; }
        @Override public boolean keyPressed(int k, int s, int m) {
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
            if (m.name.equals("TriggerBot")) {
                button("Solo jugadores: " + (m.onlyPlayers ? "si" : "no"), x, y + 102, 160, () -> { m.onlyPlayers = !m.onlyPlayers; clearAndInit(); });
                button("Solo con clic: " + (m.holdClick ? "si" : "no"), x, y + 126, 160, () -> { m.holdClick = !m.holdClick; clearAndInit(); });
            }
            if (m.esp != null) {
                button("Modo: " + Esp.MODES[m.mode], x, y + 102, 160, () -> { m.mode = (m.mode + 1) % 4; clearAndInit(); });
                button("Color RGB", x, y + 126, 104, () -> client.setScreen(new Colors(this, m)));
                button("Tracer: " + (m.tracer ? "si" : "no"), x + 108, y + 126, 52, () -> { m.tracer = !m.tracer; clearAndInit(); });
            }
            if (m.name.equals("AntiStaff")) button("Administrar staff", x, y + 102, 160, () -> client.setScreen(new AntiStaffScreen(this)));
        }
        @Override public void render(DrawContext c, int mx, int my, float d) {
            super.render(c, mx, my, d);
            c.drawCenteredTextWithShadow(textRenderer, m.name, width / 2, height / 2 - 60, Theme.a(Theme.accent, 255));
            if (m.esp != null) c.fill(width / 2 + 84, height / 2 + 86, width / 2 + 104, height / 2 + 106,
                Theme.a(m.color >= 0 ? m.color : Theme.accent, 255));
        }
        @Override public boolean keyPressed(int k, int s, int mods) {
            if (!binding) return super.keyPressed(k, s, mods);
            m.key = k == 256 ? -1 : k; binding = false; clearAndInit(); return true;
        }
    }

    static class Settings extends Base {
        final Screen parent; boolean binding;
        Settings(Screen p) { super("Ajustes"); parent = p; }
        @Override protected void init() {
            int x = width / 2 - 90, y = height / 2 - 60;
            button(binding ? "Pulsa una tecla..." : "Abrir menu: " + Client.menuKey.getBoundKeyLocalizedText().getString(), x, y, 180, () -> { binding = true; clearAndInit(); });
            button("Estilo: " + (Theme.panelStyle ? "Paneles" : "Tarjetas"), x, y + 24, 180, () -> { Theme.panelStyle = !Theme.panelStyle; clearAndInit(); });
            button("Columnas: " + Theme.columns, x, y + 48, 180, () -> { Theme.columns = Theme.columns == 4 ? 2 : Theme.columns + 1; clearAndInit(); });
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
