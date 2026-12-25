package berny.client;

import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.Vec3d;
import static berny.client.Modules.*;

/** Mira como peleas tu y ensena al bot de esa modalidad. */
public class Train {
    public static String status = "";
    private static int samples, last;
    private static final int[] next = new int[Brain.Action.values().length];
    private static double distSum, healSum;
    private static int distCount, healCount;

    static void init() {
        for (String bot : new String[]{"BotNethPot", "BotCrystal", "BotMace", "BotUHC"}) {
            String name = "Entrenar: " + bot;
            tick(name, "Entrenar", () -> observe(bot), () -> finish(bot));
            get(name).hud = () -> status;
        }
    }

    private static PlayerEntity rival() {
        PlayerEntity best = null;
        for (PlayerEntity p : mc.world.getPlayers())
            if (p != mc.player && p.isAlive() && !Friends.is(p) && mc.player.distanceTo(p) < 24
                    && (best == null || mc.player.distanceTo(p) < mc.player.distanceTo(best))) best = p;
        return best;
    }

    /** Que esta haciendo el jugador en este tick, o null. */
    private static Brain.Action action(PlayerEntity t) {
        var held = mc.player.getMainHandStack();
        boolean use = mc.options.useKey.isPressed();
        if (use && held.isOf(Items.SPLASH_POTION)) {
            if (Bots.has(held, StatusEffects.INSTANT_HEALTH)) return Brain.Action.HEAL;
            return Brain.Action.BUFF;
        }
        if (mc.player.isUsingItem() && mc.player.getActiveItem().contains(DataComponentTypes.FOOD)) return Brain.Action.EAT;
        if (use && held.isOf(Items.EXPERIENCE_BOTTLE)) return Brain.Action.XP;
        if (use && (held.isOf(Items.RESPAWN_ANCHOR) || held.isOf(Items.GLOWSTONE))) return Brain.Action.ANCHOR;
        Vec3d away = mc.player.getPos().subtract(t.getPos()).multiply(1, 0, 1).normalize();
        if (mc.player.isSprinting() && mc.player.getVelocity().dotProduct(away) > 0.15) return Brain.Action.RUN;
        return mc.options.attackKey.isPressed() ? Brain.Action.ATTACK : null;
    }

    private static void observe(String bot) {
        PlayerEntity t = rival();
        if (t == null || !mc.player.isAlive()) { status = "Entrenando " + bot + ": busca un rival"; return; }
        Brain.Action a = action(t);
        if (a == null || mc.player.age < next[a.ordinal()] && mc.player.age >= last) return;
        next[a.ordinal()] = mc.player.age + 10;
        last = mc.player.age;
        float hp = mc.player.getHealth() + mc.player.getAbsorptionAmount();
        float dist = mc.player.distanceTo(t);
        Bots.learner(bot).imitate(Learner.state(Math.min(1, hp / 20), dist, Bots.armor()), a.ordinal());
        if (a == Brain.Action.ATTACK && dist < 6) { distSum += dist; distCount++; }
        if (a == Brain.Action.HEAL || a == Brain.Action.EAT) { healSum += hp; healCount++; }
        status = "Entrenando " + bot + ": " + ++samples + " muestras (" + a + ")";
    }

    /** Al apagarlo guarda lo aprendido y ajusta la guia con tu forma de jugar. */
    private static void finish(String bot) {
        Bots.learner(bot).save();
        var dir = Bots.guides();
        if (distCount >= 10) Guide.blend(dir, bot, "distancia", distSum / distCount, 0.5);
        if (healCount >= 3) {
            Guide.blend(dir, bot, "curar_con_vida", healSum / healCount, 0.5);
            Guide.blend(dir, bot, "comer_con_vida", healSum / healCount, 0.5);
        }
        distSum = healSum = 0;
        distCount = healCount = samples = 0;
        status = "";
    }
}
