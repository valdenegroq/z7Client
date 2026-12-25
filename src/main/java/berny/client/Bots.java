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
    private static int wait, bowTicks, combo, wtap, flight, flightTicks;
    private static Guide guide = new Guide();
    private static String mode = "";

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
            if (!mode.equals(name)) {
                guide = Guide.load(net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("z7guides"), name);
                mode = name;
                flight = 0;
            }
            if (!mc.player.isAlive()) {
                if (rivalSamples > 0) { learner().end(false); lost(name); }
                flight = 0; release(); return;
            }
            if (mc.currentScreen != null) { release(); return; }
            if (wait > 0) wait--;
            LivingEntity t = find(m);
            if (t == null) { release(); return; }
            cinematic();
            watch(t);
            auraTarget = t; auraTime = mc.player.age;
            think(t, logic);
        };
        m.off = Bots::end;
        m.onlyPlayers = true; // por defecto tambien ataca monstruos, para probarlo
        m.label = "Buscar (bloques)"; m.value = 24; m.min = 8; m.max = 48; m.step = 4;
    }

    static void release() {
        for (var k : new net.minecraft.client.option.KeyBinding[]{mc.options.forwardKey, mc.options.backKey,
                mc.options.leftKey, mc.options.rightKey, mc.options.jumpKey, mc.options.useKey}) k.setPressed(false);
        bowTicks = 0;
        aimAt = null;
    }

    private static LivingEntity locked, second;
    private static int threats;

    private static boolean enemy(Module m, Entity e) {
        if (!(e instanceof LivingEntity l) || e == mc.player || !l.isAlive() || l.isRemoved() || Friends.is(e)) return false;
        return e instanceof PlayerEntity p ? !p.isCreative() && !p.isSpectator() : m.onlyPlayers && e instanceof Monster;
    }

    /** Se queda con un solo rival hasta que muere o se va; entonces pasa al siguiente. */
    private static LivingEntity find(Module m) {
        LivingEntity near = null;
        double d = m.value * m.value;
        if (locked != null && (!enemy(m, locked) || locked.getWorld() != mc.world || mc.player.squaredDistanceTo(locked) > d * 2.25)) {
            if (locked.isDead()) learner().end(true);
            else learner().forget();
            locked = null;
        mode = "";
        hold = 0;
        anchorStep = 0;
        }
        threats = 0;
        second = null;
        double secondDist = 49;
        for (Entity e : mc.world.getEntities()) {
            if (!enemy(m, e)) continue;
            double q = mc.player.squaredDistanceTo(e);
            if (q < 49) threats++;
            if (e != locked && q < secondDist) { second = (LivingEntity) e; secondDist = q; }
            if (q < d && mc.player.canSee(e)) { near = (LivingEntity) e; d = q; }
        }
        if (locked == null) locked = near;
        // Si el elegido esta lejos y otro lo tiene encima, atiende al que amenaza.
        else if (second != null && secondDist < 12 && mc.player.squaredDistanceTo(locked) > 64) {
            LivingEntity old = locked;
            locked = second;
            second = old;
        }
        if (second == locked) second = null;
        return locked;
    }

    public static Brain.Action action = Brain.Action.ATTACK;
    private static final java.util.Map<String, Learner> brains = new java.util.HashMap<>();
    static java.nio.file.Path guides() { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("z7guides"); }
    static Learner learner(String bot) {
        return brains.computeIfAbsent(bot, k -> new Learner(
            net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("z7brain-" + k + ".txt")));
    }
    static Learner learner() { return learner(mode.isEmpty() ? "BotNethPot" : mode); }

    private static double rivalDist, rivalEat;
    private static int rivalSamples, rivalEats;

    /** Anota como juega el rival para copiarlo si gana. */
    private static void watch(LivingEntity t) {
        if (mc.player.age % 10 != 0) return;
        double d = mc.player.distanceTo(t);
        if (d < 6) { rivalDist += d; rivalSamples++; }
        if (t.isUsingItem() && t.getActiveItem().contains(DataComponentTypes.FOOD)) {
            rivalEat += t.getHealth() + t.getAbsorptionAmount();
            rivalEats++;
        }
    }

    private static void lost(String bot) {
        if (rivalSamples >= 5) Guide.blend(guides(), bot, "distancia", rivalDist / rivalSamples, 0.25);
        if (rivalEats >= 2) Guide.blend(guides(), bot, "comer_con_vida", rivalEat / rivalEats, 0.25);
        rivalDist = rivalEat = 0;
        rivalSamples = rivalEats = 0;
        mode = ""; // recarga la guia
    }
    private static int hold, anchorStep, anchorWait, anchorCooldown;
    private static BlockPos anchorPos;
    private static int eatCooldown, pearlCooldown;

    /** Dureza restante de la pieza de armadura mas gastada (1 = nueva o sin armadura). */
    static float armor() {
        float min = 1;
        for (var slot : new net.minecraft.entity.EquipmentSlot[]{net.minecraft.entity.EquipmentSlot.HEAD,
                net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET}) {
            ItemStack a = mc.player.getEquippedStack(slot);
            if (a.isDamageable()) min = Math.min(min, 1 - (float) a.getDamage() / a.getMaxDamage());
        }
        return min;
    }

    private static boolean potion(RegistryEntry<StatusEffect> e) { return Combo.has(s -> s.isOf(Items.SPLASH_POTION) && has(s, e)); }
    private static boolean item(Item i) { return Combo.has(s -> s.isOf(i)); }
    private static float flag(boolean b) { return b ? 1 : 0; }

    /** La IA elige que hacer segun el estado; solo puede elegir lo que hay en la barra rapida. */
    private static void think(LivingEntity t, java.util.function.Consumer<LivingEntity> attack) {
        if (anchorCooldown > 0) anchorCooldown--;
        if (eatCooldown > 0) eatCooldown--;
        if (pearlCooldown > 0) pearlCooldown--;
        if (pearlCooldown == 0 && mc.player.distanceTo(t) > 14 && mc.player.getHealth() > 10 && pick(Items.ENDER_PEARL)) {
            look(t.getPos().add(0, mc.player.distanceTo(t) * 0.15, 0));
            mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
            pearlCooldown = 100;
            return;
        }
        if (anchorStep > 0) { anchor(); return; }
        if (flight > 0) { attack.accept(t); return; } // no cortar el mace rocket
        double dist = mc.player.distanceTo(t);
        boolean heal = potion(StatusEffects.INSTANT_HEALTH);
        boolean apple = item(Items.GOLDEN_APPLE) || item(Items.ENCHANTED_GOLDEN_APPLE);
        boolean xp = item(Items.EXPERIENCE_BOTTLE);
        boolean anchor = anchorCooldown == 0 && item(Items.RESPAWN_ANCHOR) && item(Items.GLOWSTONE)
            && mc.world.getRegistryKey() != net.minecraft.world.World.NETHER;
        boolean buff = (!mc.player.hasStatusEffect(StatusEffects.STRENGTH) && potion(StatusEffects.STRENGTH))
            || (!mc.player.hasStatusEffect(StatusEffects.SPEED) && potion(StatusEffects.SPEED));
        if (--hold <= 0) {
            float[] in = {Math.min(1, (mc.player.getHealth() + mc.player.getAbsorptionAmount()) / 20), armor(),
                (float) Math.min(1, dist / 16), flag(heal), flag(xp), flag(apple), flag(anchor), flag(buff),
                Math.min(1, t.getHealth() / 20)};
            int state = Learner.state(in[0], (float) dist, in[1]);
            action = Brain.decide(in, new boolean[]{true, heal, apple, xp, true, buff, anchor}, learner().bias(state));
            if (threats >= 2 && action == Brain.Action.ATTACK
                    && mc.player.getHealth() + mc.player.getAbsorptionAmount() < 12) action = Brain.Action.RUN;
            float total = mc.player.getHealth() + mc.player.getAbsorptionAmount();
            if (action == Brain.Action.EAT && (total > guide.get("comer_con_vida", 11) || eatCooldown > 0)) action = Brain.Action.ATTACK;
            if (action == Brain.Action.HEAL && total > guide.get("curar_con_vida", 12)) action = Brain.Action.ATTACK;
            if (action == Brain.Action.EAT) eatCooldown = 160;
            learner().step(state, action.ordinal(), mc.player.getHealth() + mc.player.getAbsorptionAmount(),
                t.getHealth() + t.getAbsorptionAmount());
            hold = action == Brain.Action.EAT ? 34 : 6; // comer no se interrumpe
        }
        if (action != Brain.Action.EAT && action != Brain.Action.ATTACK) mc.options.useKey.setPressed(false);
        switch (action) {
            case HEAL -> { move(dist); splash(StatusEffects.INSTANT_HEALTH); }
            case BUFF -> {
                move(dist);
                if (!mc.player.hasStatusEffect(StatusEffects.STRENGTH) && potion(StatusEffects.STRENGTH)) splash(StatusEffects.STRENGTH);
                else splash(StatusEffects.SPEED);
            }
            case EAT -> {
                move(dist);
                if (pick(x -> x.isOf(Items.GOLDEN_APPLE) || x.isOf(Items.ENCHANTED_GOLDEN_APPLE))) mc.options.useKey.setPressed(true);
            }
            case XP -> {
                flee(t);
                if (mc.player.age % 3 == 0 && pick(Items.EXPERIENCE_BOTTLE)) {
                    mc.player.setPitch(90);
                    mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                }
            }
            case RUN -> flee(t);
            case ANCHOR -> startAnchor(t);
            default -> attack.accept(t);
        }
    }

    /** Corre en direccion contraria al rival. */
    private static void flee(LivingEntity t) {
        aimAt = null;
        double dx = mc.player.getX() - t.getX(), dz = mc.player.getZ() - t.getZ();
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        mc.player.setPitch(0);
        mc.options.forwardKey.setPressed(true);
        mc.options.backKey.setPressed(false);
        mc.options.leftKey.setPressed(false);
        mc.options.rightKey.setPressed(false);
        mc.player.setSprinting(true);
        if (mc.player.isOnGround()) mc.player.jump();
    }

    private static boolean placeable(BlockPos p) {
        return mc.world.getBlockState(p).isReplaceable() && mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down())
            && mc.player.getEyePos().distanceTo(Vec3d.ofCenter(p)) < 4.5 && Vec3d.ofCenter(p).distanceTo(mc.player.getPos()) > 3;
    }

    private static void startAnchor(LivingEntity t) {
        BlockPos feet = t.getBlockPos();
        for (BlockPos p : new BlockPos[]{feet.north(), feet.south(), feet.east(), feet.west(), feet.north(2), feet.south(2), feet.east(2), feet.west(2)})
            if (placeable(p) && pick(Items.RESPAWN_ANCHOR)) {
                interact(p.down());
                anchorPos = p;
                anchorStep = 1;
                anchorWait = 3;
                return;
            }
        anchorCooldown = 40;
        move(mc.player.distanceTo(t));
    }

    /** Segundo paso: cargar con piedra luminosa. Tercero: usar otro objeto para que explote. */
    private static void anchor() {
        if (--anchorWait > 0) return;
        if (!mc.world.getBlockState(anchorPos).isOf(Blocks.RESPAWN_ANCHOR)) { anchorStep = 0; anchorCooldown = 40; return; }
        if (anchorStep == 1 && pick(Items.GLOWSTONE)) { use(anchorPos); anchorStep = 2; anchorWait = 3; return; }
        if (anchorStep == 2 && mc.player.getHealth() > 10 && pick(x -> !x.isOf(Items.GLOWSTONE))) use(anchorPos);
        anchorStep = 0;
        anchorCooldown = 100;
    }

    private static void use(BlockPos pos) {
        Vec3d c = Vec3d.ofCenter(pos);
        look(c);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, new BlockHitResult(c, Direction.UP, pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    // ---- utilidades ----
    private static void look(Vec3d at) {
        aimAt = null;
        Vec3d to = at.subtract(mc.player.getEyePos());
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
        mc.player.setPitch((float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z))));
    }
    private static LivingEntity aimAt;

    /** Donde estara el rival dentro de unos ticks, segun su ultimo movimiento. */
    static Vec3d predict(LivingEntity t, double ticks) {
        Vec3d move = new Vec3d(t.getX() - t.prevX, 0, t.getZ() - t.prevZ);
        if (move.lengthSquared() > 1) move = Vec3d.ZERO; // teletransporte
        return t.getPos().add(move.multiply(ticks));
    }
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
            .add(predict(aimAt, 2).subtract(aimAt.getPos())).add(0, aimAt.getHeight() * 0.65, 0).subtract(mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickDelta(false)));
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
        double keep = guide.get("distancia", 2.8);
        if (wtap > 0) wtap--;
        mc.options.forwardKey.setPressed(wtap == 0 && dist > keep + 0.4);
        mc.options.backKey.setPressed(dist < keep - 0.9);
        mc.options.leftKey.setPressed(dist < 6 && side > 0);
        mc.options.rightKey.setPressed(dist < 6 && side < 0);
        if (mc.player.isOnGround() && mc.player.horizontalCollision) mc.player.jump();
        if (second != null && threats >= 2 && locked != null) {
            // Se desplaza al lado contrario del segundo rival para que no le rodeen.
            Vec3d to = locked.getPos().subtract(mc.player.getPos()), other = second.getPos().subtract(mc.player.getPos());
            boolean otherRight = to.x * other.z - to.z * other.x > 0;
            mc.options.leftKey.setPressed(otherRight);
            mc.options.rightKey.setPressed(!otherRight);
            if (other.lengthSquared() < 12) {
                mc.options.forwardKey.setPressed(false);
                mc.options.backKey.setPressed(true);
            }
        }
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
        locked = null;
        release();
        if (before != null) mc.options.setPerspective(before);
        before = null;
    }

    private static boolean pick(java.util.function.Predicate<ItemStack> p) { return Combo.pick(p); }
    private static boolean pick(Item item) { return pick(s -> s.isOf(item)); }

    private static void hit(LivingEntity t) {
        combo++;
        mc.interactionManager.attackEntity(mc.player, t);
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private static int missed;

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
        // Respaldo: si no logra un critico en 1,5 s, golpea igualmente para no quedarse parado.
        if (dist <= reach && charge >= 1 && ++missed > 30) { hit(t); missed = 0; return; }
        boolean cannotCrit = mc.player.isTouchingWater() || mc.player.isClimbing() || mc.player.hasVehicle();
        if (mc.player.isOnGround() && !cannotCrit) {
            if (dist <= reach + 0.8 && charge >= 0.55f) mc.player.jump();
            return;
        }
        boolean falling = !mc.player.isOnGround() && mc.player.getVelocity().y < -0.05;
        if (dist <= reach && charge >= 0.95f && (falling || cannotCrit)) { hit(t); missed = 0; }
    }

    static boolean has(ItemStack s, RegistryEntry<StatusEffect> effect) {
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
        aim(t);
        if (t.isBlocking() && pick(x -> x.isIn(ItemTags.AXES))) {
            if (dist < 3.2 && mc.player.getAttackCooldownProgress(0) >= 0.9f) hit(t);
            return;
        }
        if (!pick(x -> x.isIn(ItemTags.SWORDS))) return;
        int crits = (int) guide.get("criticos_por_sprint", 2);
        if (combo % (crits + 1) == 0) sprintHit(t, dist);
        else crit(t);
    }

    /** Golpe con sprint para empujar y soltar W un momento (w-tap). */
    private static void sprintHit(LivingEntity t, double dist) {
        if (dist > 3.2 || !mc.player.isOnGround()) return;
        mc.options.forwardKey.setPressed(true);
        if (!mc.player.isSprinting()) { mc.player.setSprinting(true); return; }
        if (mc.player.getAttackCooldownProgress(0) >= 0.95f) {
            hit(t);
            wtap = (int) guide.get("wtap", 3);
        }
    }

    private static void crystal(LivingEntity t) {
        offhand(Items.TOTEM_OF_UNDYING);
        move(mc.player.distanceTo(t));
        for (Entity e : mc.world.getEntities())
            if (e instanceof EndCrystalEntity && mc.player.distanceTo(e) < 4.5 && e.distanceTo(t) < 6
                    && (e.distanceTo(t) < e.distanceTo(mc.player) || mc.player.getHealth() > 14)) {
                look(e.getPos());
                mc.interactionManager.attackEntity(mc.player, e);
                mc.player.swingHand(Hand.MAIN_HAND);
                wait = 1;
                return;
            }
        if (wait > 0) return;
        Vec3d next = predict(t, 4);
        BlockPos feet = BlockPos.ofFloored(next), spot = null, build = null;
        for (BlockPos p : BlockPos.iterate(feet.add(-2, -1, -2), feet.add(2, 0, 2))) {
            var state = mc.world.getBlockState(p);
            Vec3d above = Vec3d.ofBottomCenter(p.up());
            if (mc.player.getEyePos().distanceTo(above) > 4.5 || !mc.world.isAir(p.up())
                    || above.distanceTo(mc.player.getPos()) < 2 || above.distanceTo(next) < 0.8) continue;
            if (state.isOf(Blocks.OBSIDIAN) || state.isOf(Blocks.BEDROCK)) { spot = p.toImmutable(); break; }
            if (build == null && p.getY() == feet.getY() && state.isReplaceable() && mc.world.getBlockState(p.down()).isSolidBlock(mc.world, p.down()))
                build = p.toImmutable();
        }
        if (spot != null && pick(Items.END_CRYSTAL)) { interact(spot); wait = 2; }
        else if (spot == null && build != null && pick(Items.OBSIDIAN)) { interact(build.down()); wait = 3; }
        else { aim(t); if (pick(s -> s.isIn(ItemTags.SWORDS))) crit(t); }
    }

    private static double peak;

    /** Se impulsa con viento, persigue en el aire y remata al caer; con escudo hace stun slam. */
    private static void mace(LivingEntity t) {
        offhand(Items.TOTEM_OF_UNDYING);
        double flat = Math.hypot(t.getX() - mc.player.getX(), t.getZ() - mc.player.getZ());
        if (elytra(t, flat)) return;
        aim(t);
        if (mc.player.isOnGround()) {
            peak = mc.player.getY();
            move(flat);
            if (wait == 0 && flat < guide.get("viento_hasta", 7) && pick(Items.WIND_CHARGE)) {
                aimAt = null;
                mc.player.setPitch(89);
                mc.player.jump();
                mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
                wait = 24;
            } else if (t.isBlocking() && flat < 3 && pick(s -> s.isIn(ItemTags.AXES))) {
                if (mc.player.getAttackCooldownProgress(0) >= 0.9f) hit(t);
            } else if (pick(s -> s.isIn(ItemTags.SWORDS))) crit(t);
            return;
        }
        peak = Math.max(peak, mc.player.getY());
        mc.options.forwardKey.setPressed(flat > 1);
        mc.options.backKey.setPressed(false);
        mc.player.setSprinting(true);
        if (mc.player.getVelocity().y < -0.1 && peak - mc.player.getY() > 1.5
                && mc.player.getEyePos().distanceTo(t.getPos().add(0, t.getHeight() / 2, 0)) < 3.6) {
            Combo.slam(t);
            peak = mc.player.getY();
        }
    }

    private static boolean wearingElytra() {
        return mc.player.getEquippedStack(net.minecraft.entity.EquipmentSlot.CHEST).isOf(Items.ELYTRA);
    }

    private static boolean isChestplate(ItemStack s) {
        var eq = s.get(DataComponentTypes.EQUIPPABLE);
        return eq != null && eq.slot() == net.minecraft.entity.EquipmentSlot.CHEST && !s.isOf(Items.ELYTRA);
    }

    private static void rightClick() { mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND); }

    /** Sube con elytra y cohetes, se pone la pechera encima del rival y cae con la maza. */
    private static boolean elytra(LivingEntity t, double flat) {
        if (flight == 0) {
            if (guide.get("elytra", 1) < 1 || wait > 0 || !mc.player.isOnGround() || flat < 6 || flat > 40
                    || !item(Items.FIREWORK_ROCKET) || !(wearingElytra() || item(Items.ELYTRA))) return false;
            if (!wearingElytra() && pick(Items.ELYTRA)) rightClick();
            mc.player.jump();
            flight = 1;
            flightTicks = 0;
            return true;
        }
        aimAt = null;
        if (++flightTicks > 100 || (flightTicks > 15 && mc.player.isOnGround())) {
            if (wearingElytra() && pick(Bots::isChestplate)) rightClick();
            flight = 0;
            wait = 60;
            return false;
        }
        double dx = t.getX() - mc.player.getX(), dz = t.getZ() - mc.player.getZ();
        mc.player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        if (flight == 1) {
            if (!mc.player.isGliding() && mc.player.getVelocity().y < 0) {
                mc.player.networkHandler.sendPacket(new net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket(
                    mc.player, net.minecraft.network.packet.c2s.play.ClientCommandC2SPacket.Mode.START_FALL_FLYING));
            } else if (mc.player.isGliding() && pick(Items.FIREWORK_ROCKET)) {
                mc.player.setPitch(-75);
                rightClick();
                flight = 2;
            }
        } else if (flight == 2) {
            mc.player.setPitch(-75);
            if (mc.player.getY() > t.getY() + guide.get("altura_elytra", 18)) flight = 3;
        } else {
            mc.player.setPitch((float) Math.max(0, Math.toDegrees(Math.atan2(mc.player.getY() - t.getY() - 10, flat))));
            if (flat < 4 && pick(Bots::isChestplate)) {
                rightClick();
                peak = mc.player.getY();
                flight = 0;
                wait = 60; // desde aqui cae y el remate lo hace mace()
            }
        }
        return true;
    }

    private static void uhc(LivingEntity t) {
        double dist = mc.player.distanceTo(t);
        boolean shield = guide.get("escudo", 1) >= 1 && item(Items.SHIELD);
        if (shield) offhand(Items.SHIELD);
        boolean shooting = t.isUsingItem() && t.getActiveItem().isOf(Items.BOW);
        aim(t);
        if (shield && shooting && dist > 3) {
            move(dist);
            if (pick(x -> x.isIn(ItemTags.SWORDS))) mc.options.useKey.setPressed(true);
            return;
        }
        if (dist > guide.get("arco_desde", 8) && item(Items.BOW) && item(Items.ARROW)) {
            release(); // quieto para disparar
            if (!pick(Items.BOW)) return;
            look(t.getPos().add(0, t.getHeight() * 0.7 + dist * dist * 0.0035, 0));
            mc.options.useKey.setPressed(++bowTicks < 22);
            if (bowTicks >= 24) bowTicks = 0;
            return;
        }
        bowTicks = 0;
        move(dist);
        if (guide.get("telarana", 1) >= 1 && wait == 0 && dist < 4 && t.isOnGround()
                && mc.world.isAir(t.getBlockPos()) && pick(Items.COBWEB)) {
            mc.options.useKey.setPressed(false);
            interact(t.getBlockPos().down());
            wait = 80;
            return;
        }
        boolean axe = t.isBlocking() && pick(x -> x.isIn(ItemTags.AXES));
        if (!axe && !pick(x -> x.isIn(ItemTags.SWORDS))) return;
        float charge = mc.player.getAttackCooldownProgress(0);
        // Bloquea mientras recarga; baja el escudo para pegar.
        if (shield && dist < 4 && charge < 0.55f) { mc.options.useKey.setPressed(true); return; }
        mc.options.useKey.setPressed(false);
        if (axe) { if (dist < 3.2 && charge >= 0.9f) hit(t); }
        else crit(t);
    }
}
