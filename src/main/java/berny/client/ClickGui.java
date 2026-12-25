package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

/** Columnas de vidrio por categoria: arrastrables, plegables y con descripcion. */
public class ClickGui extends Screen {
    private static final String[] CATS = {"Combate", "Bots", "Entrenar", "Movimiento", "Jugador", "ESP", "Visual", "HUD"};
    private static final int W = 82, H = 13, GAP = 5;
    private static final int[][] POS = new int[8][2];
    private static final boolean[] CLOSED = new boolean[8];
    private static final int[] SCROLL = new int[8];
    static { for (int i = 0; i < 8; i++) POS[i] = new int[]{6 + i * (W + GAP), 28}; }
    private final long opened = System.currentTimeMillis();
    private String search = "";
    private int drag = -1, dx, dy;

    public ClickGui() { super(Text.literal("z7Client")); }

    private float scale() { return Math.min(1f, width / (float) (CATS.length * (W + GAP) + 8)); }
    private int rows() { return Math.max(4, (int) ((height / scale() - 90) / H)); }
    private java.util.List<Module> mods(int c) {
        return Modules.ALL.stream().filter(m -> m.category.equals(CATS[c])
            && m.name.toLowerCase().contains(search.toLowerCase())).toList();
    }

    @Override public void renderBackground(DrawContext c, int mx, int my, float d) { c.fill(0, 0, width, height, 0x50000000); }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        float s = scale(), open = (float) (1 - Math.pow(1 - Math.min(1, (System.currentTimeMillis() - opened) / 260.0), 3));
        double x0 = mx / s, y0 = my / s;
        var m = c.getMatrices();
        m.push();
        m.scale(s, s, 1);
        c.drawTexture(net.minecraft.client.render.RenderLayer::getGuiTextured, Screens.LOGO, 6, 6, 0, 0, 16, 16, 16, 16, Theme.a(Theme.accent, 255));
        Ui.text(c, "z7Client   " + (search.isEmpty() ? "Escribe para buscar" : search + "_"), 26, 10, Theme.a(Theme.text, 255));
        Module hovered = null;
        for (int i = 0; i < CATS.length; i++) {
            var list = mods(i);
            int x = POS[i][0], y = POS[i][1] - (int) ((1 - open) * (30 + i * 8));
            int shown = CLOSED[i] ? 0 : Math.min(rows(), list.size());
            SCROLL[i] = Math.max(0, Math.min(SCROLL[i], list.size() - shown));
            Glass.panel(c, x, y, W, 20 + shown * H, 8);
            Ui.centered(c, CATS[i], x + W / 2, y + 6, Theme.a(Theme.text, 255));
            for (int k = 0; k < shown; k++) {
                Module mod = list.get(k + SCROLL[i]);
                int ry = y + 18 + k * H;
                boolean over = Screens.in(x0, y0, x, ry, W, H);
                if (over) hovered = mod;
                mod.anim += ((mod.on ? 1 : 0) - mod.anim) * Math.min(1, d * 0.45f);
                if (mod.anim > 0.03f) Ui.round(c, x + 3, ry, W - 6, H - 1, 4, Theme.a(Theme.accent, (int) (150 * mod.anim)));
                else if (over) Ui.round(c, x + 3, ry, W - 6, H - 1, 4, 0x22FFFFFF);
                Ui.text(c, mod.name.replace("Entrenar: Bot", ""), x + 7 + (over ? 2 : 0), ry + 2, Theme.a(mod.on ? Theme.text : 0xB8B8C0, 255));
            }
        }
        if (hovered != null) {
            String text = Desc.of(hovered.name) + "  (clic derecho: ajustes)";
            int w = Ui.width(text) + 14, tx = (int) Math.min(x0 + 10, width / s - w - 4), ty = (int) y0 + 12;
            Glass.panel(c, tx, ty, w, 17, 6);
            Ui.text(c, text, tx + 7, ty + 5, Theme.a(Theme.text, 255));
        }
        int by = (int) (height / s) - 22;
        String[] tools = {"Estilo", "Ajustes", "HUD"};
        for (int i = 0; i < 3; i++) {
            Glass.panel(c, 6 + i * 56, by, 52, 17, 7);
            Ui.centered(c, tools[i], 32 + i * 56, by + 5, Theme.a(Theme.text, 255));
        }
        m.pop();
    }

    @Override public boolean mouseClicked(double mouseX, double mouseY, int button) {
        float s = scale();
        double mx = mouseX / s, my = mouseY / s;
        int by = (int) (height / s) - 22;
        if (Screens.in(mx, my, 6, by, 52, 17)) { client.setScreen(new Screens.Style(this)); return true; }
        if (Screens.in(mx, my, 62, by, 52, 17)) { client.setScreen(new Screens.Settings(this)); return true; }
        if (Screens.in(mx, my, 118, by, 52, 17)) { client.setScreen(new Screens.HudEditor(this)); return true; }
        for (int i = CATS.length - 1; i >= 0; i--) {
            int x = POS[i][0], y = POS[i][1];
            if (mx < x || mx >= x + W || my < y) continue;
            if (my < y + 18) {
                if (button == 1) CLOSED[i] = !CLOSED[i];
                else { drag = i; dx = (int) mx - x; dy = (int) my - y; }
                return true;
            }
            var list = mods(i);
            int k = (int) (my - y - 18) / H;
            if (!CLOSED[i] && k < Math.min(rows(), list.size())) {
                Module m = list.get(k + SCROLL[i]);
                if (button == 1) client.setScreen(new Screens.ModuleConfig(this, m));
                else m.toggle();
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseDragged(double mx, double my, int b, double ax, double ay) {
        if (drag < 0) return false;
        POS[drag][0] = (int) (mx / scale()) - dx;
        POS[drag][1] = (int) (my / scale()) - dy;
        return true;
    }
    @Override public boolean mouseReleased(double mx, double my, int b) { drag = -1; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        for (int i = 0; i < CATS.length; i++)
            if (mx / scale() >= POS[i][0] && mx / scale() < POS[i][0] + W) SCROLL[i] = Math.max(0, SCROLL[i] - (int) Math.signum(v));
        return true;
    }
    @Override public boolean charTyped(char ch, int mods) { search += ch; return true; }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }
    @Override public void removed() { Theme.save(); }
    @Override public boolean shouldPause() { return false; }
}
