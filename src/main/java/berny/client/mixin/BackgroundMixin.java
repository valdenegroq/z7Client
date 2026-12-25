package berny.client.mixin;

import berny.client.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
public class BackgroundMixin {
    @Inject(method = "renderBackground", at = @At("HEAD"), cancellable = true)
    private void z7(DrawContext c, int mx, int my, float d, CallbackInfo ci) {
        if (!Theme.customMenus) return;
        Screen s = (Screen) (Object) this;
        c.fill(0, 0, s.width, s.height, Theme.a(Theme.bg, MinecraftClient.getInstance().world == null ? 255 : 160));
        c.fill(0, 0, s.width, 2, Theme.a(Theme.accent, 255));
        ci.cancel();
    }
}
