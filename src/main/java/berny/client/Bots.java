package berny.client;

import net.minecraft.block.Blocks;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.*;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import static berny.client.Modules.*;

/** Bots por modalidad. El kit debe estar en la barra rapida. */
public class Bots {
    private static int wait, bowTicks;

    public static boolean active() { return ALL.stream().anyMatch(m -> m.on && m.category.equals("Bots")); }

    static void init() {
        bot("BotNethPot", Bots::nethpot);
        bot("BotCrystal", Bots::crystal);
        bot("BotMace", Bots::mace);
        bot("BotUHC", Bots::uhc);
    }

    private static void bot(String name, java.util.function.Consumer<LivingEntity> logic) {
        Module m = add(name, "Bots");
        m.tick = () -> {
            if (mc.currentScreen != null) { release(); return; }
            if (wait > 0) wait--;
            LivingEntity t = find(m);
            if (t == null) { release(); return; }
            cinematic();
            auraTarget = t; auraTime = mc.player.age;
            logic.accept(t);
        };
        m.off = Bots::end;
        m.label = "Buscar (bloques)"; m.value = 24; m.min = 8; m.max = 48; m.step = 4;
    }

    static void release() {
        for (var k : new net.minecraft.client.option.KeyBinding[]{mc.options.forwardKey, mc.options.backKey,
                mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey, mc.options.useKey}) k.setPressed(false);
        bowTicks = 0;
        aimAt = null;
    }

    private static LivingEntity find(Module m) {
        LivingEntity best = null;
        double d = m.value * m.value;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity l) || e == mc.player || !l.isAlive() || Friends.is(e)) continue;
            boolean ok = e instanceof PlayerEntity p ? !p.isCreative() && !p.isSpectator() : m.onlyPlayers && e instanceof Monster;
            if (ok && mc.player.squaredDistanceTo(e) < d && mc.player.canSee(e)) { best = l; d = mc.player.squaredDistanceTo(e); }
        }
        return best;
    }

    // ---- utilidades ----
    private static void look(Vec3d at) {
        aimAt = null;
        Vec3d to = at.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
    }
    private static LivingEntity aimAt;
    private static long lastFrame;

    private static void aim(LivingEntity t) { aimAt = t; }

    /** Se llama en cada fotograma para girar sin tirones. */
    static void frame() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastFrame) / 1e9);
        lastFrame = now;
        if (aimAt == null || mc.player == null || mc.currentScreen != null) return;
        if (!aimAt.isAlive() || !(active() || isOn("AutoCrit"))) { aimAt = null; return; }
        Vec3d to = aimAt.getLerpedPos(mc.getRenderTickCounter().getTickDelta(false))
            .add(0, aimAt.getHeight() * 0.65, 0).subtract(mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickDelta(false)));
        float k = (float) (1 - Math.exp(-18 * dt));
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
        mc.player.setYaw(mc.player.getYaw() + net.minecraft.util.math.MathHelper.wrapDegrees(yaw - mc.player.getYaw()) * k);
        mc.player.setPitch(mc.player.getPitch() + (pitch - mc.player.getPitch()) * k);
    }

    private static int side = 1, sideTicks;

    /** Rodea al rival saltando y manteniendo unos 3 bloques. */
    private static void move(double dist) {
        if (--sideTicks <= 0 || mc.player.horizontalCollision) {
            side = -side;
            sideTicks = 40 + (int) (Math.random() * 30);
        }
        mc.options.forwardKey.setPressed(dist > 3.2);
        mc.options.backKey.setPressed(dist < 2);
        mc.options.leftKey.setPressed(dist < 6 && side > 0);
        mc.options.rightKey.setPressed(dist < 6 && side < 0);
        if (mc.player.isOnGround() && mc.player.horizontalCollision) mc.player.jump();
    }

    private static net.minecraft.client.option.Perspective before;

    private static void cinematic() {
        if (before != null) return;
        before = mc.options.getPerspective();
        mc.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
        for (String n : new String[]{"JumpCircles", "TargetESP", "HitParticles", "TargetAura"}) {
            var fx = get(n);
            if (!fx.on) fx.toggle();
        }
    }

    private static void end() {
        release();
        if (before != null) mc.options.setPerspective(before);
        before = null;
    }

    private static boolean pick(java.util.function.Predicate<ItemStack> p) {
        int s = hotbar(p);
        select(s);
        return s >= 0;
    }
    private static boolean pick(Item item) { return pick(s -> s.isOf(item)); }

    private static void hit(LivingEntity t) {
        mc.interactionManager.attackEntity(mc.player, t);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    /** Salta cuando el arma va por la mitad, para caer justo con la carga completa. */
    static void crit(LivingEntity t) {
        Vec3d eye = mc.player.getEyePos();
        var box = t.getBoundingBox();
        double dx = Math.max(0, Math.max(box.minX - eye.x, eye.x - box.maxX));
        double dy = Math.max(0, Math.max(box.minY - eye.y, eye.y - box.maxY));
        double dz = Math.max(0, Math.max(box.minZ - eye.z, eye.z - box.maxZ));
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double reach = isOn("Reach") ? get("Reach").value : 3;
        mc.options.sprintKey.setPressed(false);
        if (mc.player.isSprinting()) {
            mc.player.setSprinting(false);
            mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket(
                mc.player, net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode.STOP_SPRINTING));
        }
        float charge = mc.player.getAttackCooldownProgress(0.5f);
        boolean cannotCrit = mc.player.isTouchingWater() || mc.player.isClimbing() || mc.player.hasVehicle();
        if (mc.player.isOnGround() && !cannotCrit) {
            if (dist <= reach + 0.8 && charge >= 0.55f) mc.player.jump();
            return;
        }
        boolean falling = mc.player.getVelocity().y < 0 && mc.player.fallDistance > 0;
        if (dist <= reach && charge >= 0.95f && (falling || cannotCrit)) hit(t);
    }

    private static boolean has(ItemStack s, RegistryEntry<StatusEffect> effect) {
        var c = s.get(DataComponentTypes.POTION_CONTENTS);
        if (c != null) for (var i : c.getEffects()) if (i.getEffectType().equals(effect)) return true;
        return false;
    }

    private static boolean splash(RegistryEntry<StatusEffect> effect) {
        if (wait > 0 || !pick(s -> s.isOf(Items.SPLASH_POTION) && has(s, effect))) return false;
        mc.player.setPitch(90);
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        wait = 10;
        return true;
    }

    /** Come una manzana dorada manteniendo clic derecho. */
    private static boolean eat(float below) {
        boolean eating = mc.player.isUsingItem() && mc.player.getActiveItem().contains(DataComponentTypes.FOOD);
        if (!eating && mc.player.getHealth() + mc.player.getAbsorptionAmount() > below) return false;
        if (!eating && !pick(s -> s.isOf(Items.GOLDEN_APPLE) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE))) return false;
        mc.options.useKey.setPressed(true);
        return true;
    }

    private static void interact(BlockPos pos) {
        Vec3d top = Vec3d.ofCenter(pos).add(0, 0.5, 0);
        look(top);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(top, Direction.UP, pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    // ---- modalidades ----
    private static void nethpot(LivingEntity t) {
        double dist = mc.player.distanceTo(t);
        move(dist);
        if (mc.player.getHealth() <= 12 && splash(StatusEffects.INSTANT_HEALTH)) return;
        if (!mc.player.hasStatusEffect(StatusEffects.STRENGTH) && splash(StatusEffects.STRENGTH)) return;
        if (!mc.player.hasStatusEffect(StatusEffects.SPEED) && splash(StatusEffects.SPEED)) return;
        if (eat(8)) return;
        mc.options.useKey.setPressed(false);
        aim(t);
        if (pick(s -> s.isIn(ItemTags.SWORDS))) crit(t);
    }

    private static void crystal(LivingEntity t) {
        offhand(Items.TOTEM_OF_UNDYING);
        move(mc.player.distanceTo(t));
        if (eat(12)) return;
        mc.options.useKey.setPressed(false);
        if (wait > 0) return;
        for (Entity e : mc.world.getEntities())
            if (e instanceof EndCrystalEntity && mc.player.distanceTo(e) < 4.5 && e.distanceTo(t) < 6
                    && (e.distanceTo(t) < e.distanceTo(mc.player) || mc.player.getHealth() > 14)) {
                look(e.getPos());
                mc.interactionManager.attackEntity(mc.player, e);
                mc.player.swingHand(Hand.MAIN_HAND);
                wait = 3;
                return;
            }
        BlockPos feet = t.getBlockPos(), spot = null, build = null;
        for (BlockPos p : BlockPos.iterate(feet.add(-2, -2, -2), feet.add(2, -1, 2))) {
            var state = mc.world.getBlockState(p);
            Vec3d above = Vec3d.ofBottomCenter(p.up());
            if (mc.player.getEyePos().distanceTo(above) > 4.5 || !mc.world.isAir(p.up())
                    || above.distanceTo(mc.player.getPos()) < 2 || above.distanceTo(t.getPos()) < 0.8) continue;
            if (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK)) { spot = p.toImmutable(); break; }
            if (build == null && p.getY() == feet.getY() - 1 && state.isReplaceable() && mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down()))
                build = p.toImmutable();
        }
        if (spot != null && pick(Items.END_CRYSTAL)) { interact(spot); wait = 4; }
        else if (spot == null && build != null && pick(Items.OBSIDIAN)) { interact(build.down()); wait = 6; }
        else { aim(t); if (pick(s -> s.isIn(ItemTags.SWORDS))) crit(t); }
    }

    private static void mace(LivingEntity t) {
        offhand(Items.TOTEM_OF_UNDYING);
        double flat = Math.hypot(t.getX() - mc.player.getX(), t.getZ() - mc.player.getZ());
        move(flat);
        if (eat(10)) return;
        mc.options.useKey.setPressed(false);
        aim(t);
        if (mc.player.isOnGround()) {
            if (wait == 0 && flat < 5 && pick(Items.WIND_CHARGE)) {
                mc.player.setPitch(89);
                mc.player.jump();
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                wait = 30;
            } else if (pick(s -> s.isIn(ItemTags.SWORDS)) && mc.player.getAttackCooldownProgress(0) >= 1
                    && mc.player.squaredDistanceTo(t) < 9) hit(t);
        } else if (mc.player.getVelocity().y < 0 && mc.player.fallDistance > 1.5f && pick(Items.MACE)
                && mc.player.squaredDistanceTo(t) < 10) hit(t);
    }

    private static void uhc(LivingEntity t) {
        double dist = mc.player.distanceTo(t);
        if (eat(12)) { move(dist); return; }
        aim(t);
        if (dist > 8 && hotbar(s -> s.isOf(Items.BOW)) >= 0 && count(Items.ARROW) > 0) {
            release(); // quieto para disparar
            if (bowTicks == 0) pick(Items.BOW);
            look(t.getPos().add(0, t.getHeight() * 0.7 + dist * dist * 0.0035, 0));
            mc.options.useKey.setPressed(++bowTicks < 22);
            if (bowTicks >= 24) bowTicks = 0;
            return;
        }
        bowTicks = 0;
        mc.options.useKey.setPressed(false);
        move(dist);
        if (wait == 0 && dist < 4 && t.isOnGround() && mc.world.isAir(t.getBlockPos()) && pick(Items.COBWEB)) {
            interact(t.getBlockPos().down());
            wait = 80;
            return;
        }
        if (t.isBlocking() && pick(s -> s.isIn(ItemTags.AXES))) {
            if (dist < 3 && mc.player.getAttackCooldownProgress(0) >= 0.9f) hit(t);
        } else if (pick(s -> s.isIn(ItemTags.SWORDS))) crit(t);
    }
}
