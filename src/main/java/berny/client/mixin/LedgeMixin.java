package berny.client.mixin;

import berny.client.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class LedgeMixin {
    @Inject(method = "clipAtLedge", at = @At("HEAD"), cancellable = true)
    private void z7(CallbackInfoReturnable<Boolean> cir) {
        if ((Object) this == MinecraftClient.getInstance().player && Modules.isOn("SafeWalk")) cir.setReturnValue(true);
    }
}
