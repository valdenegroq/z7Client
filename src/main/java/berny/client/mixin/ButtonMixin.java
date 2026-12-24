package berny.client.mixin;

import berny.client.Theme;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.PressableWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PressableWidget.class)
public class ButtonMixin {
    @Inject(method = "renderWidget", at = @At("HEAD"), cancellable = true)
    private void z7(DrawContext c, int mx, int my, float d, CallbackInfo ci) {
        if (!Theme.customMenus) return;
        PressableWidget w = (PressableWidget) (Object) this;
        int x = w.getX(), y = w.getY();
        c.fill(x, y, x + w.getWidth(), y + w.getHeight(), Theme.a(w.isSelected() ? Theme.accent : Theme.bg, 230));
        c.drawBorder(x, y, w.getWidth(), w.getHeight(), Theme.a(Theme.accent, 255));
        c.drawCenteredTextWithShadow(MinecraftClient.getInstance().textRenderer, w.getMessage(),
            x + w.getWidth() / 2, y + (w.getHeight() - 8) / 2, Theme.a(w.active ? Theme.text : 0x777777, 255));
        ci.cancel();
    }
}
