package berny.client;

import berny.client.mixin.UseCooldownAccessor;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.GenericContainerScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.Vec3d;
import java.util.ArrayDeque;
import static berny.client.Modules.*;

public class More {
    private static final ArrayDeque<Long> clicks = new ArrayDeque<>();
    private static boolean wasClick;
    private static net.minecraft.entity.LivingEntity last;

    private static void reach(double entity, double block) {
        var e = mc.player.getAttributeInstance(EntityAttributes.ENTITY_INTERACTION_RANGE);
        var b = mc.player.getAttributeInstance(EntityAttributes.BLOCK_INTERACTION_RANGE);
        if (e != null) e.setBaseValue(entity);
        if (b != null) b.setBaseValue(block);
    }

    static void init() {
        tick("Reach", "Combate", () -> reach(get("Reach").value, get("Reach").value + 1.5), () -> reach(3, 4.5));
        setting("Reach", "Alcance", 3.5, 3, 6, 0.25);

        add("SafeWalk", "Movimiento");
        tick("FastPlace", "Jugador", () -> ((UseCooldownAccessor) mc).z7$setUseCooldown(0));
        tick("AutoArmor", "Jugador", () -> {
            if (mc.currentScreen != null || mc.player.age % 10 != 0) return;
            EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
            for (int i = 9; i < 45; i++) {
                ItemStack s = mc.player.playerScreenHandler.getSlot(i).getStack();
                var eq = s.get(net.minecraft.component.DataComponentTypes.EQUIPPABLE);
                if (eq == null) continue;
                for (EquipmentSlot slot : slots)
                    if (eq.slot() == slot && mc.player.getEquippedStack(slot).isEmpty()) {
                        mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                        return;
                    }
            }
        });
        tick("ChestStealer", "Jugador", () -> {
            if (!(mc.player.currentScreenHandler instanceof GenericContainerScreenHandler h) || mc.player.age % 3 != 0) return;
            for (int i = 0; i < h.getRows() * 9; i++)
                if (!h.getSlot(i).getStack().isEmpty()) {
                    mc.interactionManager.clickSlot(h.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
                    return;
                }
        });

        add("NoHurtCam", "Visual");
        tick("NoWeather", "Visual", () -> { mc.world.setRainGradient(0); mc.world.setThunderGradient(0); });
        tick("KillEffect", "Visual", () -> {
            var t = currentTarget();
            if (t != null) last = t;
            if (last != null && last.isDead()) {
                Vec3d p = last.getPos().add(0, 1, 0);
                for (int i = 0; i < 3; i++) Fx.burst(p.add(0, i * 0.5, 0));
                Fx.wave(last.getPos(), 900, 4);
                last = null;
            }
        });
        tick("ProjectileTrail", "Visual", () -> {
            for (var e : mc.world.getEntities())
                if (e instanceof ProjectileEntity && e.getVelocity().lengthSquared() > 0.05) Fx.glow(e.getPos(), Vec3d.ZERO, 700, 0.25f);
        });
        tick("Ambient", "Visual", () -> {
            if (mc.player.age % 2 == 0) Fx.glow(mc.player.getPos().add(Math.random() * 16 - 8, Math.random() * 5, Math.random() * 16 - 8),
                new Vec3d(0, 0.5, 0), 2500, 0.14f);
        });
        add("Wings", "Visual");

        tick("CPSCounter", "HUD", () -> {
            boolean down = mc.options.attackKey.isPressed();
            if (down && !wasClick) clicks.add(System.currentTimeMillis());
            wasClick = down;
        });
        get("CPSCounter").hud = () -> {
            clicks.removeIf(t -> System.currentTimeMillis() - t > 1000);
            return "CPS " + clicks.size();
        };
        hud("IA", () -> Bots.active() ? "IA: " + Bots.action + "  " + Bots.learner().wins + "V " + Bots.learner().losses + "D" : "IA: sin bot activo");
        hud("Keystrokes", () -> {
            var o = mc.options;
            return (o.forwardKey.isPressed() ? "[W] " : "W ") + (o.leftKey.isPressed() ? "[A] " : "A ")
                + (o.backKey.isPressed() ? "[S] " : "S ") + (o.rightKey.isPressed() ? "[D]" : "D");
        });
        hud("ArmorHUD", () -> {
            StringBuilder out = new StringBuilder("Armadura");
            for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
                ItemStack s = mc.player.getEquippedStack(slot);
                out.append(' ').append(s.isDamageable() ? 100 * (s.getMaxDamage() - s.getDamage()) / s.getMaxDamage() + "%" : "-");
            }
            return out.toString();
        });
    }
}
