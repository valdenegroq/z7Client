package berny.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.file.*;

/** Perfiles en la carpeta z7profiles. Exportar o importar = copiar esos archivos. */
public class ProfilesScreen extends Screens.Base {
    private final Screen parent;
    private TextFieldWidget input;
    private String status = "";

    ProfilesScreen(Screen parent) { super("Perfiles"); this.parent = parent; }

    private static Path dir() { return Theme.file().resolveSibling("z7profiles"); }

    @Override protected void init() {
        int x = width / 2 - 120;
        input = addDrawableChild(new TextFieldWidget(textRenderer, x, 34, 170, 18, Text.literal("")));
        input.setMaxLength(24);
        button("Guardar", x + 176, 33, 64, this::save);
        try {
            Files.createDirectories(dir());
            try (var files = Files.list(dir())) {
                int y = 60;
                for (Path f : files.filter(p -> p.toString().endsWith(".properties")).sorted().limit(Math.max(1, (height - 130) / 22)).toList()) {
                    String name = f.getFileName().toString().replace(".properties", "");
                    button("Cargar " + name, x, y, 190, () -> load(f));
                    button("Borrar", x + 194, y, 46, () -> {
                        try { Files.delete(f); } catch (IOException e) { status = "No se pudo borrar"; }
                        clearAndInit();
                    });
                    y += 22;
                }
            }
        } catch (IOException e) { status = "No se pudo leer la carpeta"; }
        button("Restablecer", x, height - 52, 118, this::reset);
        button("Abrir carpeta", x + 122, height - 52, 118, () -> net.minecraft.util.Util.getOperatingSystem().open(dir().toFile()));
        button("Volver", x + 60, height - 28, 120, () -> client.setScreen(parent));
    }

    private void save() {
        String n = input.getText().trim();
        if (!n.matches("[\\w-]{1,24}")) { status = "Nombre: letras, numeros, _ o -"; return; }
        Theme.save();
        try {
            Files.createDirectories(dir());
            Files.copy(Theme.file(), dir().resolve(n + ".properties"), StandardCopyOption.REPLACE_EXISTING);
            status = "Guardado " + n;
        } catch (IOException e) { status = "No se pudo guardar"; }
        clearAndInit();
    }

    private void load(Path f) {
        Modules.restore();
        try {
            Files.copy(f, Theme.file(), StandardCopyOption.REPLACE_EXISTING);
            Theme.load();
            status = "Perfil cargado";
        } catch (IOException e) { status = "No se pudo cargar"; }
        clearAndInit();
    }

    private void reset() {
        Modules.restore();
        for (Module m : Modules.ALL) { m.on = false; m.key = -1; m.color = -1; m.mode = 0; m.tracer = false; }
        Theme.accent = 0xE11D2E; Theme.bg = 0x0C0A0C; Theme.text = 0xF5F5F5;
        Theme.save();
        status = "Modulos y colores restablecidos";
    }

    @Override public void render(DrawContext c, int mx, int my, float d) {
        super.render(c, mx, my, d);
        c.drawCenteredTextWithShadow(textRenderer, "Perfiles  " + status, width / 2, 14, Theme.a(Theme.accent, 255));
    }
}
