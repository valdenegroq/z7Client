package berny.client.mixin;

import berny.client.Bots;
import berny.client.Freecam;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.util.PlayerInput;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public class InputMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void z7(CallbackInfo ci) {
        if (!Freecam.active || Bots.active()) return;
        Input input = (Input) (Object) this;
        input.movementForward = 0;
        input.movementSideways = 0;
        input.playerInput = PlayerInput.DEFAULT;
    }
}
