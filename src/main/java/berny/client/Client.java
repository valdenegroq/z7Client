package berny.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.InputUtil;

public class Client implements ClientModInitializer {
    static net.minecraft.client.option.KeyBinding menuKey;

    @Override public void onInitializeClient() {
        Modules.init();
        Theme.load();
        Friends.load();
        menuKey = net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(
            new net.minecraft.client.option.KeyBinding("Abrir z7Client", 344, "z7Client"));
        net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(Modules::restore));
        net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) ->
            world.isClient && Friends.is(entity) ? net.minecraft.util.ActionResult.FAIL : net.minecraft.util.ActionResult.PASS);
        berny.client.staff.AntiStaffManager.register();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (Theme.customMenus && mc.currentScreen instanceof TitleScreen) mc.setScreen(new Screens.Title());
            long win = mc.getWindow().getHandle();
            while (menuKey.wasPressed())
                if (mc.currentScreen == null) mc.setScreen(Theme.panelStyle ? new ClickGui() : new Screens.Grid());
            if (mc.player == null || mc.world == null || mc.interactionManager == null) return;
            for (Module m : Modules.ALL) {
                boolean k = m.key >= 0 && InputUtil.isKeyPressed(win, m.key);
                if (k && !m.held && mc.currentScreen == null) m.toggle();
                m.held = k;
                if (m.on) m.tick.run();
            }
        });

        Esp.register();
        HudRenderCallback.EVENT.register((ctx, counter) -> {
            var mc = MinecraftClient.getInstance();
            if (mc.player == null || mc.options.hudHidden || mc.currentScreen instanceof Screens.HudEditor) return;
            Esp.render(ctx);
            Hud.render(ctx);
        });
    }
}
