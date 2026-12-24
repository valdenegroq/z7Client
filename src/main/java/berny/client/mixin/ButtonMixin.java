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
        c.fill(x + 1, y, x + w.getWidth() - 1, y + w.getHeight(), w.isSelected() ? 0x30FFFFFF : 0x14FFFFFF);
        c.fill(x, y + 1, x + 1, y + w.getHeight() - 1, w.isSelected() ? 0x30FFFFFF : 0x14FFFFFF);
        c.fill(x + w.getWidth() - 1, y + 1, x + w.getWidth(), y + w.getHeight() - 1, w.isSelected() ? 0x30FFFFFF : 0x14FFFFFF);
        if (w.isSelected()) c.fill(x + 4, y + w.getHeight() - 1, x + w.getWidth() - 4, y + w.getHeight(), Theme.a(Theme.accent, 255));
        var font = MinecraftClient.getInstance().textRenderer;
        var label = berny.client.Ui.t(w.getMessage().getString());
        c.drawText(font, label, x + (w.getWidth() - font.getWidth(label)) / 2, y + (w.getHeight() - 8) / 2,
            Theme.a(w.active ? Theme.text : 0x777777, 255), false);
        ci.cancel();
    }
}
