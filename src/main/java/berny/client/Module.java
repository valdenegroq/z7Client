package berny.client;

public class Module {
    public final String name, category;
    public boolean on;
    public int key = -1;
    public String label;
    public double value, min, max, step;
    boolean held;
    int mode, color = -1;
    boolean tracer, onlyPlayers, holdClick;
    float anim;
    int wait;
    Runnable tick = () -> {}, off = () -> {};
    java.util.function.Supplier<String> hud;
    java.util.function.Predicate<net.minecraft.entity.Entity> esp;
    Module(String name, String category) { this.name = name; this.category = category; }

    void toggle() {
        on = !on;
        if (on && (category.equals("Bots") || category.equals("Entrenar") || name.equals("AutoCrit")))
            for (Module o : Modules.ALL) if (o != this && o.on && (o.category.equals("Bots") || o.category.equals("Entrenar") || o.name.equals("AutoCrit"))) o.toggle();
        if (!on && net.minecraft.client.MinecraftClient.getInstance().player != null) off.run();
        Modules.notify(name + (on ? " activado" : " desactivado"));
        Theme.save();
    }
}
