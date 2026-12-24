package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.util.*;

public class FriendsScreen extends Screens.Base {
    private final Screen parent;
    private TextFieldWidget input;
    private int page;

    FriendsScreen(Screen parent) { super("Amigos"); this.parent = parent; }

    @Override protected void init() {
        int x = width / 2 - 150;
        input = addDrawableChild(new TextFieldWidget(textRenderer, x, 30, 190, 18, Text.literal("")));
        input.setMaxLength(16);
        button("Anadir / quitar", x + 196, 29, 104, () -> { Friends.toggle(input.getText()); clearAndInit(); });
        Set<String> names = new LinkedHashSet<>(Friends.NAMES);
        if (client.player != null)
            for (var e : client.player.networkHandler.getListedPlayerListEntries()) {
                String n = e.getProfile().getName();
                if (!e.getProfile().getId().equals(client.player.getUuid()) && !Friends.NAMES.contains(n)) names.add(n);
            }
        var list = new ArrayList<>(names);
        int per = Math.max(1, (height - 110) / 22) * 2;
        if (page * per >= list.size()) page = 0;
        for (int i = page * per; i < Math.min(list.size(), (page + 1) * per); i++) {
            String n = list.get(i);
            int k = i - page * per;
            button((Friends.NAMES.contains(n) ? "§a★ " : "") + n, x + (k % 2) * 152, 56 + (k / 2) * 22, 148,
                () -> { Friends.toggle(n); clearAndInit(); });
        }
        button("Mas >", x, height - 28, 70, () -> { page++; clearAndInit(); });
        button("Volver", width / 2 - 40, height - 28, 80, () -> client.setScreen(parent));
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, "Amigos: toca un nombre para marcarlo", width / 2, 12, Theme.a(Theme.accent, 255));
    }
}
