package berny.client;

import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.Hand;
import java.util.function.Predicate;
import static berny.client.Modules.*;

/** Inventario completo y combos de maza y hacha. */
public class Combo {
    static boolean has(Predicate<ItemStack> p) {
        for (int i = 0; i < 36; i++) if (p.test(mc.player.getInventory().getStack(i))) return true;
        return false;
    }

    /** Selecciona el objeto; si esta en la mochila, lo baja a la barra. */
    static boolean pick(Predicate<ItemStack> p) {
        int slot = hotbar(p);
        if (slot < 0 && mc.currentScreen == null)
            for (int i = 9; i < 36; i++)
                if (p.test(mc.player.getInventory().getStack(i))) {
                    slot = freeSlot();
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, slot, SlotActionType.SWAP, mc.player);
                    break;
                }
        select(slot);
        return slot >= 0;
    }

    private static int freeSlot() {
        for (int i = 0; i < 9; i++) if (mc.player.getInventory().getStack(i).isEmpty()) return i;
        for (int i = 8; i >= 0; i--) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (!s.isIn(ItemTags.SWORDS) && !s.isIn(ItemTags.AXES) && !s.isOf(Items.MACE) && !s.isOf(Items.BOW)) return i;
        }
        return 8;
    }

    static void hit(LivingEntity t) {
        mc.interactionManager.attackEntity(mc.player, t);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    /** Hacha para desactivar el escudo y maza en el mismo instante. */
    static void slam(LivingEntity t) {
        if (t.isBlocking() && pick(s -> s.isIn(ItemTags.AXES))) hit(t);
        if (pick(s -> s.isOf(Items.MACE))) hit(t);
    }

    private static boolean fallingOn(LivingEntity t) {
        return !mc.player.isOnGround() && mc.player.getVelocity().y < -0.2 && mc.player.fallDistance > 1.5f
            && mc.player.squaredDistanceTo(t) < 10 && !Friends.is(t);
    }

    private static int cooldown;

    static void init() {
        tick("AutoStunSlam", "Combate", () -> {
            var t = target();
            if (cooldown > 0) cooldown--;
            else if (t != null && t.isBlocking() && fallingOn(t)) { slam(t); cooldown = 10; }
        });
        tick("AutoMace", "Combate", () -> {
            var t = target();
            if (mc.options.attackKey.isPressed() && t != null && fallingOn(t) && pick(s -> s.isOf(Items.MACE))) hit(t);
        });
        tick("ShieldBreaker", "Combate", () -> {
            var t = target();
            if (mc.options.attackKey.isPressed() && t != null && t.isBlocking() && mc.player.squaredDistanceTo(t) < 9
                    && pick(s -> s.isIn(ItemTags.AXES))) hit(t);
        });
        tick("Surround", "Combate", () -> {
            if (!mc.player.isOnGround() || mc.currentScreen != null) return;
            var feet = mc.player.getBlockPos();
            for (var dir : net.minecraft.util.math.Direction.Type.HORIZONTAL) {
                var p = feet.offset(dir);
                if (!mc.world.getBlockState(p).isReplaceable() || !mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down())
                        || !mc.world.getOtherEntities(null, new net.minecraft.util.math.Box(p)).isEmpty()) continue;
                int old = mc.player.getInventory().selectedSlot;
                if (!pick(s -> s.isOf(Items.OBSIDIAN))) return;
                var face = net.minecraft.util.math.Vec3d.ofCenter(p.down()).add(0, 0.5, 0);
                mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new net.minecraft.util.hit.BlockHitResult(
                    face, net.minecraft.util.math.Direction.UP, p.down(), false));
                mc.player.swingHand(Hand.MAIN_HAND);
                select(old);
                return; // un bloque por tick
            }
        });
        tick("AutoRefill", "Jugador", () -> {
            var held = mc.player.getMainHandStack();
            if (mc.currentScreen != null || held.isEmpty() || held.getCount() > 8 || held.getMaxCount() == 1) return;
            for (int i = 9; i < 36; i++)
                if (net.minecraft.item.ItemStack.areItemsAndComponentsEqual(held, mc.player.getInventory().getStack(i))) {
                    mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    return;
                }
        });
    }
}
