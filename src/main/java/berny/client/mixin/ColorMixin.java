package berny.client.mixin;

import berny.client.Modules;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public class ColorMixin {
    @Inject(method = "getTeamColorValue", at = @At("HEAD"), cancellable = true)
    private void z7(CallbackInfoReturnable<Integer> cir) {
        Entity e = (Entity) (Object) this;
        if (!e.getWorld().isClient) return;
        int color = Modules.outlineColor(e);
        if (color >= 0) cir.setReturnValue(color);
    }
}
