package berny.client;

import berny.client.staff.AntiStaffManager;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.time.*;
import java.util.*;

public class AntiStaffScreen extends Screens.Base {
    private static final String[] TABS = {"Lista", "Estados", "Historial", "Servidor"};
    private final Screen parent;
    private int tab, scroll;
    private String search = "", selected = "";
    private TextFieldWidget input;

    AntiStaffScreen(Screen parent) { super("AntiStaff"); this.parent = parent; }

    private TextFieldWidget field(int x, int y, int w, String value) {
        var f = new TextFieldWidget(textRenderer, x, y, w, 18, Text.literal(""));
        f.setMaxLength(120);
        f.setText(value);
        return addDrawableChild(f);
    }

    @Override protected void init() {
        var db = AntiStaffManager.database();
        int x = width / 2 - 150;
        for (int i = 0; i < TABS.length; i++) { int n = i; button(TABS[i], x + i * 76, 8, 72, () -> { tab = n; scroll = 0; clearAndInit(); }); }
        button("Volver", width / 2 - 40, height - 26, 80, () -> { db.save(); client.setScreen(parent); });
        if (tab == 0) {
            input = field(x, 34, 150, selected);
            button("Anadir", x + 154, 33, 46, () -> { if (db.add(input.getText())) changed(""); });
            button("Renombrar", x + 202, 33, 60, () -> {
                int i = db.data.names.indexOf(selected);
                String n = input.getText().trim();
                if (i >= 0 && n.matches("\\w{1,16}")) { db.data.names.set(i, n); changed(""); }
            });
            button("Borrar", x + 264, 33, 40, () -> { if (db.data.names.remove(selected)) changed(""); });
            var s = field(x, 56, 150, search);
            s.setChangedListener(t -> { search = t; scroll = 0; });
        } else if (tab == 2) {
            button("Borrar historial", x, 33, 100, () -> { db.data.history.clear(); db.save(); });
        } else if (tab == 3) {
            var a = db.data.adapter;
            button("Envia salidas: " + yes(a.sendsLeave), x, 48, 148, () -> { a.sendsLeave = !a.sendsLeave; clearAndInit(); });
            button("Contar no listados: " + yes(a.unlistedCounts), x + 152, 48, 148, () -> { a.unlistedCounts = !a.unlistedCounts; clearAndInit(); });
            button("Sonido: " + yes(db.data.sound), x, 72, 148, () -> { db.data.sound = !db.data.sound; clearAndInit(); });
            button("Aviso minimo: " + AntiStaffManager.level(db.data.minConfidence), x + 152, 72, 148,
                () -> { db.data.minConfidence = db.data.minConfidence % 3 + 1; clearAndInit(); });
            var r = field(x, 110, 300, a.leaveRegex);
            r.setChangedListener(t -> a.leaveRegex = t);
        }
    }

    private static String yes(boolean b) { return b ? "si" : "no"; }
    private void changed(String sel) { selected = sel; AntiStaffManager.sync(); AntiStaffManager.database().save(); clearAndInit(); }

    private List<String> rows() {
        var db = AntiStaffManager.database();
        String q = search.toLowerCase();
        List<String> out = new ArrayList<>();
        if (tab == 0) db.data.names.stream().filter(n -> n.toLowerCase().contains(q)).forEach(out::add);
        if (tab == 1) out.addAll(AntiStaffManager.lines().stream().skip(1).toList());
        if (tab == 2) for (int i = db.data.history.size() - 1; i >= 0; i--) {
            var e = db.data.history.get(i);
            out.add(LocalTime.ofInstant(Instant.ofEpochMilli(e.time()), ZoneId.systemDefault()).withNano(0) + " " + e.player()
                + " " + e.previous() + " > " + e.current());
            out.add("   " + e.types() + " fuentes " + e.sources());
        }
        return out;
    }

    private int top() { return tab == 0 ? 80 : 56; }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        var db = AntiStaffManager.database();
        int x = width / 2 - 150, color = Theme.a(Theme.text, 255);
        if (tab == 3) {
            c.drawTextWithShadow(textRenderer, "Perfil: " + db.server, x, 34, Theme.a(Theme.accent, 255));
            c.drawTextWithShadow(textRenderer, "Regex de salida, con grupo (?<name>)", x, 98, color);
            int y = 136;
            for (var line : textRenderer.wrapLines(Text.literal(db.data.adapter.limitations()), 300)) {
                c.drawTextWithShadow(textRenderer, line, x, y, color);
                y += 10;
            }
            return;
        }
        var rows = rows();
        int y = top();
        for (int i = scroll; i < rows.size() && y < height - 36; i++, y += 11)
            c.drawTextWithShadow(textRenderer, rows.get(i), x, y, rows.get(i).equals(selected) ? Theme.a(Theme.accent, 255) : color);
    }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        if (super.mouseClicked(mx, my, b)) return true;
        if (tab != 0 || my < top() || my >= height - 36) return false;
        int i = scroll + (int) (my - top()) / 11;
        var rows = rows();
        if (i >= rows.size()) return false;
        selected = rows.get(i);
        clearAndInit();
        return true;
    }

    @Override public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll = Math.max(0, Math.min(Math.max(0, rows().size() - 1), scroll - (int) v));
        return true;
    }
}
