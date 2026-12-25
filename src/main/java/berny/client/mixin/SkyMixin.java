package berny.client.mixin;

import berny.client.Modules;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ClientWorld.class)
public class SkyMixin {
    @Inject(method = "getSkyColor", at = @At("HEAD"), cancellable = true)
    private void z7(Vec3d pos, float delta, CallbackInfoReturnable<Integer> cir) {
        if (Modules.isOn("SkyColor")) cir.setReturnValue(Modules.skyColor());
    }
}
