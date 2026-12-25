package berny.client;

import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.thrown.EnderPearlEntity;
import net.minecraft.item.Items;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import static berny.client.Modules.*;

/** AutoTrap, hora, clima y efectos estilo "PvP visuals". */
public class Soup {
    static void init() {
        tick("AutoTrap", "Combate", Soup::trap);

        tick("TimeChanger", "Visual", () -> mc.world.setTime(mc.world.getTime(), (long) get("TimeChanger").value, false));
        setting("TimeChanger", "Hora", 18000, 0, 23000, 1000);
        tick("Clima", "Visual", () -> {
            int mode = (int) get("Clima").value;
            mc.world.setRainGradient(mode > 0 ? 1 : 0);
            mc.world.setThunderGradient(mode > 1 ? 1 : 0);
        });
        setting("Clima", "0 sol 1 lluvia 2 rayos", 1, 0, 2, 1);

        tick("HitSound", "Visual", () -> {
            var t = currentTarget();
            if (t != null && t.hurtTime == 9) mc.player.playSound(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 0.6f, 1.6f);
        });
        tick("PearlParticles", "Visual", () -> {
            for (var e : mc.world.getEntities())
                if (e instanceof EnderPearlEntity) {
                    Fx.glow(e.getPos(), Vec3d.ZERO, 900, 0.4f);
                    Fx.spawn(e.getPos(), new Vec3d(Math.random() - 0.5, Math.random() - 0.5, Math.random() - 0.5), 800, 0.25f, Fx.SPARK);
                }
        });
        add("Cape", "Visual");
        add("TargetSquare", "Visual");
    }

    /** Encierra al rival cercano con obsidiana: pies, cabeza y techo. */
    private static void trap() {
        if (mc.currentScreen != null || mc.player.age % 2 != 0) return;
        PlayerEntity target = null;
        for (PlayerEntity p : mc.world.getPlayers())
            if (p != mc.player && p.isAlive() && !p.isCreative() && !Friends.is(p) && mc.player.distanceTo(p) < 4.5
                    && (target == null || mc.player.distanceTo(p) < mc.player.distanceTo(target))) target = p;
        if (target == null) return;
        BlockPos feet = target.getBlockPos();
        for (int y = 0; y <= 1; y++)
            for (var dir : Direction.Type.HORIZONTAL)
                if (place(feet.up(y).offset(dir))) return;
        if (!place(feet.up(2))) {
            // El techo necesita un apoyo: se levanta una columna por un lado.
            for (var dir : Direction.Type.HORIZONTAL) if (place(feet.up(2).offset(dir))) return;
        }
    }

    private static boolean place(BlockPos p) {
        if (!mc.world.getBlockState(p).isReplaceable() || mc.player.getEyePos().distanceTo(Vec3d.ofCenter(p)) > 4.5
                || !mc.world.getOtherEntities(null, new Box(p)).isEmpty()) return false;
        for (Direction d : Direction.values()) {
            BlockPos base = p.offset(d);
            if (!mc.world.getBlockState(base).isSolidBlock(mc.world, base)) continue;
            int old = mc.player.getInventory().selectedSlot;
            if (!Combo.pick(s -> s.isOf(Items.OBSIDIAN))) return false;
            Direction face = d.getOpposite();
            Vec3d hit = Vec3d.ofCenter(base).add(Vec3d.of(face.getVector()).multiply(0.5));
            mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(hit, face, base, false));
            mc.player.swingHand(Hand.MAIN_HAND);
            select(old);
            return true;
        }
        return false;
    }
}
