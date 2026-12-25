package berny.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.*;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.decoration.*;
import net.minecraft.entity.effect.*;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.passive.PassiveEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.vehicle.VehicleEntity;
import net.minecraft.item.*;
import net.minecraft.network.packet.c2s.play.*;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.Vec3d;
import java.util.*;
import java.util.function.*;

public class Modules {
    public static final List<Module> ALL = new ArrayList<>();
    static final MinecraftClient mc = MinecraftClient.getInstance();
    static int age() { return mc.player.age; }

    public static boolean outline(Entity e) {
        if (e == mc.player) return false;
        Module m = espFor(e);
        return m != null && m.mode == 0 && mc.player != null && mc.player.distanceTo(e) <= m.value;
    }
    public static int outlineColor(Entity e) {
        if (!outline(e)) return -1;
        Module m = espFor(e);
        return m.color >= 0 ? m.color : Theme.accent;
    }

    static Module add(String n, String c) { Module m = new Module(n, c); ALL.add(m); return m; }
    static void tick(String n, String c, Runnable r) { add(n, c).tick = r; }
    static void tick(String n, String c, Runnable r, Runnable off) { Module m = add(n, c); m.tick = r; m.off = off; }
    static void esp(String n, Predicate<Entity> p) { add(n, "ESP").esp = p; }
    static void hud(String n, Supplier<String> s) { add(n, "HUD").hud = s; }

    static void aura(String n, Predicate<Entity> p) {
        tick(n, "Combate", () -> {
            if (isOn("AutoCrit") || Bots.active() || mc.player.getAttackCooldownProgress(0) < 1) return;
            for (Entity e : mc.world.getEntities())
                if (e != mc.player && !Friends.is(e) && !(e instanceof ArmorStandEntity) && e instanceof LivingEntity l && l.isAlive() && p.test(e) && mc.player.squaredDistanceTo(e) < Math.pow(get(n).value, 2)) {
                    mc.interactionManager.attackEntity(mc.player, e);
                    mc.player.swingHand(Hand.MAIN_HAND);
                    auraTarget = l; auraTime = mc.player.age;
                    return;
                }
        });
    }

    static int hotbar(Predicate<ItemStack> p) {
        for (int i = 0; i < 9; i++) if (p.test(mc.player.getInventory().getStack(i))) return i;
        return -1;
    }
    static void select(int slot) { if (slot >= 0) mc.player.getInventory().selectedSlot = slot; }
    static void offhand(Item item) {
        if ((mc.currentScreen != null && !(mc.currentScreen instanceof net.minecraft.client.gui.screen.ingame.InventoryScreen))
                || mc.player.getOffHandStack().isOf(item)) return;
        for (int i = 9; i < 45; i++)
            if (mc.player.playerScreenHandler.getSlot(i).getStack().isOf(item)) {
                mc.interactionManager.clickSlot(mc.player.playerScreenHandler.syncId, i, 40, SlotActionType.SWAP, mc.player);
                return;
            }
    }
    static void use(Item item) {
        int s = hotbar(x -> x.isOf(item));
        if (s < 0) return;
        int old = mc.player.getInventory().selectedSlot;
        select(s);
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        select(old);
    }
    static void vel(double x, double y, double z) { mc.player.setVelocity(x, y, z); }
    static boolean moving() { return mc.player.input.movementForward != 0 || mc.player.input.movementSideways != 0; }
    static void boost(double speed) {
        double yaw = Math.toRadians(mc.player.getYaw() - Math.toDegrees(Math.atan2(
            mc.player.input.movementSideways, mc.player.input.movementForward)));
        vel(-Math.sin(yaw) * speed, mc.player.getVelocity().y, Math.cos(yaw) * speed);
    }
    static int count(Item item) {
        int n = 0;
        for (int i = 0; i < mc.player.getInventory().size(); i++) {
            ItemStack s = mc.player.getInventory().getStack(i);
            if (s.isOf(item)) n += s.getCount();
        }
        return n;
    }
    static void effect(String name, net.minecraft.registry.entry.RegistryEntry<StatusEffect> e, int level) {
        tick(name, "Jugador", () -> mc.player.addStatusEffect(new StatusEffectInstance(e, 400, level, false, false)),
            () -> mc.player.removeStatusEffect(e));
    }
    static void removes(String name, net.minecraft.registry.entry.RegistryEntry<StatusEffect> e) {
        tick(name, "Jugador", () -> mc.player.removeStatusEffect(e));
    }


    record Note(String text, long time) {}
    static final List<Note> NOTES = new ArrayList<>();
    static void notify(String t) { NOTES.add(new Note(t, System.currentTimeMillis())); if (NOTES.size() > 5) NOTES.remove(0); }
    static Module get(String n) { return ALL.stream().filter(m -> m.name.equals(n)).findFirst().orElse(null); }
    public static boolean isOn(String n) { var m = get(n); return m != null && m.on; }
    static void setting(String n, String label, double v, double min, double max, double step) {
        Module m = get(n); m.label = label; m.value = v; m.min = min; m.max = max; m.step = step;
    }
    static void dust(double x, double y, double z) {
        mc.world.addParticle(new net.minecraft.particle.DustParticleEffect(Theme.accent, 1f), x, y, z, 0, 0, 0);
    }
    static void ring(double x, double y, double z, double r) {
        for (int i = 0; i < 32; i++) dust(x + Math.cos(i * Math.PI / 16) * r, y, z + Math.sin(i * Math.PI / 16) * r);
    }
    static LivingEntity auraTarget;
    static int auraTime;
    static LivingEntity target() { return mc.targetedEntity instanceof LivingEntity l && !Friends.is(l) ? l : null; }
    static LivingEntity currentTarget() {
        var t = target();
        return t != null ? t : auraTarget != null && mc.player.age - auraTime < 30 ? auraTarget : null;
    }
    static Module espFor(Entity e) {
        if (Friends.is(e)) return null;
        for (Module m : ALL) if (m.on && m.esp != null && m.esp.test(e)) return m;
        return null;
    }

    static boolean eating;
    static void stopEating() { if (eating) mc.options.useKey.setPressed(false); eating = false; }

    static void restore() {
        Fx.clear();
        if (isOn("Freecam")) { get("Freecam").on = false; Freecam.stop(); }
        if (mc.player != null) for (Module m : ALL) if (m.on) m.off.run();
        stopEating();
    }

    static boolean wasGround;
    static Vec3d jumpAt; static int jumpTicks;
    static void visuals() {
        tick("JumpCircles", "Visual", () -> {
            boolean g = mc.player.isOnGround();
            if (wasGround && !g && mc.player.getVelocity().y > 0) Fx.wave(mc.player.getPos().add(0, 0.05, 0), 700, get("JumpCircles").value);
            wasGround = g;
        });
        setting("JumpCircles", "Radio", 2, 0.5, 5, 0.5);
        tick("TargetAura", "Visual", () -> {
            var t = currentTarget();
            if (t == null) return;
            for (int i = 0; i < 2; i++) {
                double a = age() * 0.35 + i * Math.PI;
                Fx.glow(t.getPos().add(Math.cos(a) * 0.75, t.getHeight() * (0.5 + Math.sin(age() * 0.1) * 0.4), Math.sin(a) * 0.75), Vec3d.ZERO, 450, 0.3f);
            }
        });
        tick("HitParticles", "Visual", () -> {
            var t = currentTarget();
            if (t != null && t.hurtTime == 9) {
                Fx.burst(t.getPos().add(0, t.getHeight() * 0.6, 0));
                Fx.wave(t.getPos().add(0, 0.05, 0), 500, 1.4);
            }
        });
        tick("Trail", "Visual", () -> { if (moving()) Fx.glow(mc.player.getPos().add(0, 0.15, 0), new Vec3d(0, 0.2, 0), 600, 0.28f); });
        add("ChinaHat", "Visual");
        add("Notifications", "Visual");
        add("TargetESP", "Visual");
        add("GhostESP", "Visual");
        add("Nametags", "Visual");
        add("CircleESP", "Visual");
        setting("CircleESP", "Radio", 3, 1, 8, 0.5);
    }

    static boolean walking;
    static void stopCrit() {
        if (walking) mc.options.forwardKey.setPressed(false);
        walking = false;
    }
    /** Juega solo: busca objetivo, se acerca, salta y golpea al caer (critico). */
    static void autoCrit() {
        Module m = get("AutoCrit");
        if (mc.player.getHealth() <= 8) { stopCrit(); m.toggle(); notify("AutoCrit parado: poca vida"); return; }
        LivingEntity best = null;
        double bestDist = m.value * m.value;
        for (Entity e : mc.world.getEntities()) {
            if (!(e instanceof LivingEntity l) || e == mc.player || !l.isAlive() || Friends.is(e)) continue;
            boolean wanted = e instanceof Monster || (m.onlyPlayers && e instanceof PlayerEntity p && !p.isCreative() && !p.isSpectator());
            double d = mc.player.squaredDistanceTo(e);
            if (wanted && d < bestDist && mc.player.canSee(e)) { best = l; bestDist = d; }
        }
        if (best == null) { stopCrit(); return; }
        Vec3d to = best.getPos().add(0, best.getHeight() * 0.7, 0).subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(to.y, Math.hypot(to.x, to.z)));
        float turn = net.minecraft.util.math.MathHelper.wrapDegrees(yaw - mc.player.getYaw());
        mc.player.setYaw(mc.player.getYaw() + Math.max(-30, Math.min(30, turn)));
        mc.player.setPitch(pitch);
        if (bestDist > 9) {
            mc.options.forwardKey.setPressed(true);
            walking = true;
            if (mc.player.horizontalCollision && mc.player.isOnGround()) mc.player.jump();
            return;
        }
        stopCrit();
        if (Math.abs(turn) > 30) return;
        auraTarget = best; auraTime = mc.player.age;
        Bots.crit(best);
    }

    public static int skyColor() {
        var m = get("SkyColor");
        return 0xFF000000 | (m.color >= 0 ? m.color : Theme.accent);
    }

    static void init() {
        for (String n : new String[]{"SkyColor", "Halo", "TargetGlow", "BlockTrail"}) add(n, "Visual");
        for (String n : new String[]{"PotionHUD", "KeybindHUD"}) add(n, "HUD");
        visuals();
        Bots.init();
        Extra.init();
        More.init();
        Combo.init();
        Vega.init();
        Soup.init();
        Train.init();
        Module as = add("AntiStaff", "Jugador");
        as.tick = () -> { if (age() % 10 == 0) berny.client.staff.AntiStaffManager.tick(mc, Modules::notify); };
        as.off = berny.client.staff.AntiStaffManager::reset;
        // Combate
        aura("KillAura", e -> true);
        aura("PlayerAura", e -> e instanceof PlayerEntity);
        aura("MobAura", e -> e instanceof Monster);
        tick("AutoCrit", "Combate", Modules::autoCrit, Modules::stopCrit);
        setting("AutoCrit", "Buscar (bloques)", 12, 4, 24, 2);
        tick("TriggerBot", "Combate", () -> {
            Module t = get("TriggerBot");
            var e = mc.targetedEntity;
            boolean valid = e instanceof LivingEntity && !(e instanceof ArmorStandEntity) && !Friends.is(e)
                && (!t.onlyPlayers || e instanceof PlayerEntity) && (!t.holdClick || mc.options.attackKey.isPressed());
            if (!valid || mc.player.getAttackCooldownProgress(0) < 1) { t.wait = 0; return; }
            if (t.wait++ < (int) t.value) return;
            t.wait = 0;
            mc.interactionManager.attackEntity(mc.player, e);
            mc.player.swingHand(Hand.MAIN_HAND);
        });
        setting("TriggerBot", "Retardo (ticks)", 0, 0, 10, 1);
        tick("AutoTotem", "Combate", () -> offhand(Items.TOTEM_OF_UNDYING));
        tick("OffhandGapple", "Combate", () -> offhand(Items.ENCHANTED_GOLDEN_APPLE));
        tick("OffhandCrystal", "Combate", () -> offhand(Items.END_CRYSTAL));
        tick("AutoSword", "Combate", () -> {
            if (mc.targetedEntity instanceof LivingEntity)
                select(hotbar(s -> s.isOf(Items.NETHERITE_SWORD) || s.isOf(Items.DIAMOND_SWORD)));
        });
        tick("CrystalBreaker", "Combate", () -> {
            for (Entity e : mc.world.getEntities())
                if (e instanceof net.minecraft.entity.decoration.EndCrystalEntity && mc.player.squaredDistanceTo(e) < 16
                        && mc.player.getHealth() > 14
                        && mc.world.getPlayers().stream().noneMatch(f -> Friends.is(f) && f.squaredDistanceTo(e) < 100)) {
                    mc.interactionManager.attackEntity(mc.player, e);
                    return;
                }
        });
        tick("AutoXP", "Combate", () -> { if (mc.options.useKey.isPressed()) use(Items.EXPERIENCE_BOTTLE); });

        for (String n : new String[]{"KillAura", "PlayerAura", "MobAura"}) setting(n, "Alcance", 3, 2, 6, 0.25);

        // Movimiento
        tick("Sprint", "Movimiento", () -> { if (!isOn("AutoCrit") && !Bots.active() && mc.player.input.movementForward > 0) mc.player.setSprinting(true); });
        tick("AutoWalk", "Movimiento", () -> mc.options.forwardKey.setPressed(true), () -> mc.options.forwardKey.setPressed(false));
        tick("AutoJump", "Movimiento", () -> { if (mc.player.isOnGround() && moving()) mc.player.jump(); });
        tick("AutoSneak", "Movimiento", () -> mc.options.sneakKey.setPressed(true), () -> mc.options.sneakKey.setPressed(false));
        tick("AutoSwim", "Movimiento", () -> { if (mc.player.isTouchingWater()) mc.options.jumpKey.setPressed(true); },
            () -> mc.options.jumpKey.setPressed(false));
        tick("Speed", "Movimiento", () -> { if (mc.player.isOnGround() && moving()) boost(get("Speed").value); });
        tick("Step", "Movimiento", () -> mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(get("Step").value),
            () -> mc.player.getAttributeInstance(EntityAttributes.STEP_HEIGHT).setBaseValue(0.6));
        tick("Spider", "Movimiento", () -> { if (mc.player.horizontalCollision) { var v = mc.player.getVelocity(); vel(v.x, 0.2, v.z); } });
        tick("Glide", "Movimiento", () -> { var v = mc.player.getVelocity(); if (!mc.player.isOnGround() && v.y < -0.1) vel(v.x, -0.1, v.z); });
        tick("Flight", "Movimiento", () -> mc.player.getAbilities().flying = true, () -> { if (!mc.player.isCreative() && !mc.player.isSpectator()) mc.player.getAbilities().flying = false; });
        tick("Jesus", "Movimiento", () -> { if (mc.player.isTouchingWater()) { var v = mc.player.getVelocity(); vel(v.x, 0.11, v.z); } });
        tick("ElytraBoost", "Movimiento", () -> {
            if (mc.player.isGliding() && mc.options.forwardKey.isPressed()) {
                Vec3d d = mc.player.getRotationVector(), v = mc.player.getVelocity();
                if (v.length() < 1.6) mc.player.setVelocity(v.add(d.multiply(0.05)));
            }
        });
        tick("AutoElytra", "Movimiento", () -> {
            if (!mc.player.isOnGround() && !mc.player.isGliding() && mc.player.fallDistance > 1)
                mc.player.networkHandler.sendPacket(new ClientCommandC2SPacket(mc.player, ClientCommandC2SPacket.Mode.START_FALL_FLYING));
        });
        tick("AutoFirework", "Movimiento", () -> { if (mc.player.isGliding() && age() % 60 == 0) use(Items.FIREWORK_ROCKET); });
        tick("BoatFly", "Movimiento", () -> {
            Entity v = mc.player.getVehicle();
            if (v != null) v.setVelocity(v.getVelocity().x, mc.options.jumpKey.isPressed() ? 0.3 : 0, v.getVelocity().z);
        });

        // Jugador
        tick("NoFall", "Jugador", () -> {
            if (mc.player.fallDistance > 2.5f)
                mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.OnGroundOnly(true, mc.player.horizontalCollision));
        });
        tick("AutoEat", "Jugador", () -> {
            if (Bots.active()) return;
            boolean hungry = mc.player.getHungerManager().getFoodLevel() < get("AutoEat").value;
            if (hungry) select(hotbar(x -> x.contains(DataComponentTypes.FOOD)));
            if (hungry && mc.player.getMainHandStack().contains(DataComponentTypes.FOOD)) {
                mc.options.useKey.setPressed(true);
                eating = true;
            } else stopEating();
        }, Modules::stopEating);
        tick("AutoDisconnect", "Jugador", () -> {
            if (mc.player.getHealth() < get("AutoDisconnect").value)
                mc.player.networkHandler.getConnection().disconnect(Text.literal("AutoDisconnect: poca vida"));
        });
        tick("AutoRespawn", "Jugador", () -> { if (mc.player.isDead()) mc.player.requestRespawn(); });
        tick("AutoFish", "Jugador", () -> {
            var h = mc.player.fishHook;
            if (age() % 10 != 0) return;
            if (h == null) use(Items.FISHING_ROD);
            else if (h.isTouchingWater() && h.getVelocity().y < -0.04) use(Items.FISHING_ROD);
        });
        tick("AutoClicker", "Jugador", () -> {
            if (mc.options.attackKey.isPressed() && age() % 4 == 0) mc.player.swingHand(Hand.MAIN_HAND);
        });
        tick("AntiAFK", "Jugador", () -> { if (age() % 200 == 0) { mc.player.setYaw(mc.player.getYaw() + 30); mc.player.swingHand(Hand.MAIN_HAND); } });
        effect("Fullbright", StatusEffects.NIGHT_VISION, 0);
        effect("Haste", StatusEffects.HASTE, 1);
        removes("NoBlindness", StatusEffects.BLINDNESS);
        removes("NoDarkness", StatusEffects.DARKNESS);
        removes("NoNausea", StatusEffects.NAUSEA);

        setting("Speed", "Velocidad", 0.35, 0.2, 1, 0.05);
        setting("Step", "Altura", 1.1, 1, 2.5, 0.25);
        setting("AutoEat", "Hambre", 14, 4, 19, 1);
        setting("AutoDisconnect", "Vida", 8, 2, 18, 1);

        // ESP
        esp("PlayerESP", e -> e instanceof PlayerEntity);
        esp("MonsterESP", e -> e instanceof Monster);
        esp("AnimalESP", e -> e instanceof PassiveEntity);
        esp("ItemESP", e -> e instanceof ItemEntity);
        esp("CrystalESP", e -> e instanceof net.minecraft.entity.decoration.EndCrystalEntity);
        esp("VehicleESP", e -> e instanceof VehicleEntity);
        esp("ProjectileESP", e -> e instanceof ProjectileEntity);
        esp("FrameESP", e -> e instanceof ItemFrameEntity);
        esp("ArmorStandESP", e -> e instanceof ArmorStandEntity);

        for (Module m : ALL) if (m.esp != null) setting(m.name, "Distancia", 128, 16, 256, 16);

        // HUD
        hud("Coords", () -> "XYZ " + mc.player.getBlockPos().toShortString());
        hud("NetherCoords", () -> {
            var p = mc.player.getBlockPos();
            boolean n = mc.world.getRegistryKey() == net.minecraft.world.World.NETHER;
            return (n ? "Overworld " : "Nether ") + (n ? p.getX() * 8 : p.getX() / 8) + ", " + (n ? p.getZ() * 8 : p.getZ() / 8);
        });
        hud("FPS", () -> "FPS " + mc.getCurrentFps());
        hud("Ping", () -> {
            var e = mc.player.networkHandler.getPlayerListEntry(mc.player.getUuid());
            return "Ping " + (e == null ? 0 : e.getLatency());
        });
        hud("Velocidad", () -> String.format("%.1f b/s", Math.hypot(mc.player.getX() - mc.player.prevX, mc.player.getZ() - mc.player.prevZ) * 20));
        hud("Direccion", () -> "Mirando " + mc.player.getHorizontalFacing().asString());
        hud("HoraMundo", () -> "Hora " + (mc.world.getTimeOfDay() % 24000));
        hud("Vida", () -> "Vida " + (int) (mc.player.getHealth() + mc.player.getAbsorptionAmount()));
        hud("Totems", () -> "Totems " + count(Items.TOTEM_OF_UNDYING));
        hud("Cristales", () -> "Cristales " + count(Items.END_CRYSTAL));
        hud("Gapples", () -> "Gapples " + count(Items.ENCHANTED_GOLDEN_APPLE));
        hud("Durabilidad", () -> {
            var s = mc.player.getMainHandStack();
            return "Durabilidad " + (s.isDamageable() ? s.getMaxDamage() - s.getDamage() : 0);
        });
        hud("Jugadores", () -> "Online " + mc.player.networkHandler.getPlayerList().size());
        hud("Cercanos", () -> "Cerca: " + String.join(", ", mc.world.getPlayers().stream().filter(p -> p != mc.player)
            .map(p -> p.getName().getString() + " " + (int) p.distanceTo(mc.player) + "m").toList()));
        hud("ModuleList", () -> "Activos " + ALL.stream().filter(m -> m.on).count());
    }
}
