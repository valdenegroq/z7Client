package berny.client.mixin;

import berny.client.Freecam;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class LookMixin {
    @Inject(method = "changeLookDirection", at = @At("HEAD"), cancellable = true)
    private void z7(double dx, double dy, CallbackInfo ci) {
        if (!Freecam.active || (Object) this != MinecraftClient.getInstance().player) return;
        Freecam.yaw += (float) dx * 0.15f;
        Freecam.pitch = Math.max(-90, Math.min(90, Freecam.pitch + (float) dy * 0.15f));
        ci.cancel();
    }
}
