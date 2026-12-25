package berny.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

public class Ui {
    private static final Style FONT = Style.EMPTY.withFont(Identifier.of("z7client", "ui"));

    public static Text t(String s) { return Text.literal(s).setStyle(FONT); }
    static int width(String s) { return MinecraftClient.getInstance().textRenderer.getWidth(t(s)); }
    public static void text(DrawContext c, String s, int x, int y, int color) {
        c.drawText(MinecraftClient.getInstance().textRenderer, t(s), x, y, color, false);
    }
    static void centered(DrawContext c, String s, int x, int y, int color) { text(c, s, x - width(s) / 2, y, color); }

    /** Esquinas suavizadas: se dibuja en pixeles reales y el borde usa transparencia parcial. */
    static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        int s = (int) MinecraftClient.getInstance().getWindow().getScaleFactor();
        var m = c.getMatrices();
        m.push();
        m.translate(x, y, 0);
        m.scale(1f / s, 1f / s, 1);
        int pw = w * s, ph = h * s, pr = Math.max(0, Math.min(r * s, Math.min(pw, ph) / 2));
        c.fill(0, pr, pw, ph - pr, color);
        int alpha = color >>> 24, rgb = color & 0xFFFFFF;
        for (int i = 0; i < pr; i++) {
            double inset = pr - Math.sqrt(pr * (double) pr - (pr - i - 0.5) * (pr - i - 0.5));
            int full = (int) Math.ceil(inset), edge = ((int) (alpha * (full - inset)) << 24) | rgb;
            for (int row : new int[]{i, ph - i - 1}) {
                c.fill(full, row, pw - full, row + 1, color);
                if (full > 0 && (edge >>> 24) > 3) {
                    c.fill(full - 1, row, full, row + 1, edge);
                    c.fill(pw - full, row, pw - full + 1, row + 1, edge);
                }
            }
        }
        m.pop();
    }
}
