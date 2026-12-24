package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class ClickGui extends Screen {
    private static final String[] CATS = {"Combate", "Movimiento", "Jugador", "ESP", "HUD", "Visual", "Bots"};
    private static final int[][] POS = {{8, 30}, {102, 30}, {196, 30}, {290, 30}, {384, 30}, {478, 30}, {572, 30}};
    private static final boolean[] CLOSED = new boolean[7];
    private static final int W = 90, H = 12;
    private String search = "";
    private int drag = -1, dx, dy;

    public ClickGui() { super(Text.literal("z7Client")); }

    private java.util.List<Module> mods(int c) {
        return Modules.ALL.stream().filter(m -> m.category.equals(CATS[c])
            && m.name.toLowerCase().contains(search.toLowerCase())).toList();
    }

    @Override public void renderBackground(DrawContext ctx, int mx, int my, float delta) {
        ctx.fill(0, 0, width, height, 0x88000000);
    }

    @Override public void render(DrawContext ctx, int mx, int my, float delta) {
        super.render(ctx, mx, my, delta);
        ctx.drawTextWithShadow(textRenderer, "z7Client  |  Buscar: " + search + "_", 8, 10, Theme.a(Theme.accent, 255));
        for (int c = 0; c < CATS.length; c++) {
            int x = POS[c][0], y = POS[c][1];
            ctx.fill(x, y, x + W, y + 15, Theme.a(Theme.accent, 240));
            ctx.drawTextWithShadow(textRenderer, CATS[c], x + 5, y + 4, 0xFFFFFFFF);
            if (CLOSED[c]) continue;
            y += 15;
            for (Module m : mods(c)) {
                boolean over = mx >= x && mx < x + W && my >= y && my < y + H;
                ctx.fill(x, y, x + W, y + H, over ? 0xF02E2E3E : 0xE0181820);
                if (m.on) ctx.fill(x, y, x + 2, y + H, Theme.a(Theme.accent, 255));
                ctx.drawTextWithShadow(textRenderer, m.name, x + 5, y + 2, m.on ? Theme.a(Theme.accent, 255) : 0xFFAAAAAA);
                y += H;
            }
        }
    }

    @Override public boolean mouseClicked(double mx, double my, int button) {
        for (int c = CATS.length - 1; c >= 0; c--) {
            int x = POS[c][0], y = POS[c][1];
            if (mx < x || mx >= x + W || my < y) continue;
            if (my < y + 15) {
                if (button == 1) CLOSED[c] = !CLOSED[c];
                else { drag = c; dx = (int) mx - x; dy = (int) my - y; }
                return true;
            }
            var list = mods(c);
            int i = (int) (my - y - 15) / H;
            if (!CLOSED[c] && i < list.size()) {
                Module m = list.get(i);
                if (button == 1) client.setScreen(new Screens.ModuleConfig(this, m));
                else m.toggle();
                return true;
            }
        }
        return false;
    }

    @Override public boolean mouseDragged(double mx, double my, int button, double ddx, double ddy) {
        if (drag < 0) return false;
        POS[drag][0] = (int) mx - dx;
        POS[drag][1] = (int) my - dy;
        return true;
    }
    @Override public boolean mouseReleased(double mx, double my, int button) { drag = -1; return true; }
    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        for (int[] p : POS) p[1] += (int) (v * 14);
        return true;
    }
    @Override public boolean charTyped(char c, int mods) { search += c; return true; }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key == 259 && !search.isEmpty()) { search = search.substring(0, search.length() - 1); return true; }
        return super.keyPressed(key, scan, mods);
    }
    @Override public boolean shouldPause() { return false; }
}
