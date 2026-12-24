package berny.client.mixin;

import berny.client.Freecam;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {
    @Shadow private boolean thirdPerson;
    @Shadow protected abstract void setPos(Vec3d pos);
    @Shadow protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "update", at = @At("TAIL"))
    private void z7(BlockView area, Entity focused, boolean third, boolean inverse, float delta, CallbackInfo ci) {
        if (!Freecam.active || focused == null) return;
        Freecam.update(focused.getCameraPosVec(delta), focused.getYaw(), focused.getPitch());
        setRotation(Freecam.yaw, Freecam.pitch);
        setPos(Freecam.pos);
        thirdPerson = true; // dibuja tu propio jugador
    }
}
