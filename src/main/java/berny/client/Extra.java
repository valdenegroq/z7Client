package berny.client;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.*;
import java.util.*;
import static berny.client.Modules.*;

public class Extra {
    record Mark(BlockPos pos, int color) {}
    static final List<Mark> storage = new ArrayList<>(), spawners = new ArrayList<>(), holes = new ArrayList<>();
    private static int oldFov = 70;

    static void init() {
        tick("Zoom", "Visual", () -> {
            int fov = mc.options.getFov().getValue();
            if (fov > 30) { oldFov = fov; mc.options.getFov().setValue(30); }
        }, () -> mc.options.getFov().setValue(oldFov));
        add("Crosshair", "Visual");
        tick("Freecam", "Visual", () -> { if (!Freecam.active) Freecam.start(); }, Freecam::stop);
        setting("Freecam", "Velocidad", 12, 4, 40, 4);

        tick("AutoTool", "Jugador", () -> {
            if (!mc.options.attackKey.isPressed() || !(mc.crosshairTarget instanceof BlockHitResult hit)) return;
            BlockState state = mc.world.getBlockState(hit.getBlockPos());
            if (state.isAir()) return;
            int best = mc.player.getInventory().selectedSlot;
            float speed = mc.player.getInventory().getStack(best).getMiningSpeedMultiplier(state);
            for (int i = 0; i < 9; i++) {
                float s = mc.player.getInventory().getStack(i).getMiningSpeedMultiplier(state);
                if (s > speed) { speed = s; best = i; }
            }
            select(best);
        });

        tick("AimAssist", "Combate", () -> {
            if (!mc.options.attackKey.isPressed()) return;
            for (PlayerEntity p : mc.world.getPlayers()) {
                if (p == mc.player || !p.isAlive() || Friends.is(p) || mc.player.distanceTo(p) > 5) continue;
                Vec3d to = p.getEyePos().subtract(mc.player.getEyePos());
                float turn = MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(-to.x, to.z)) - mc.player.getYaw());
                if (Math.abs(turn) > 45) continue;
                mc.player.setYaw(mc.player.getYaw() + turn * 0.2f);
                return;
            }
        });

        tick("StorageESP", "ESP", () -> scanEntities(storage, false), storage::clear);
        tick("SpawnerESP", "ESP", () -> scanEntities(spawners, true), spawners::clear);
        tick("HoleESP", "ESP", Extra::scanHoles, holes::clear);
    }

    private static void scanEntities(List<Mark> out, boolean onlySpawners) {
        if (mc.player.age % 20 != 0) return;
        out.clear();
        ChunkPos c = mc.player.getChunkPos();
        for (int x = c.x - 6; x <= c.x + 6; x++)
            for (int z = c.z - 6; z <= c.z + 6; z++)
                for (BlockEntity b : mc.world.getChunk(x, z).getBlockEntities().values()) {
                    int color = -1;
                    if (onlySpawners) { if (b instanceof MobSpawnerBlockEntity) color = 0xFF33AA; }
                    else if (b instanceof ShulkerBoxBlockEntity) color = 0xB366FF;
                    else if (b instanceof EnderChestBlockEntity) color = 0x33FF88;
                    else if (b instanceof ChestBlockEntity || b instanceof BarrelBlockEntity) color = 0xFFD633;
                    if (color >= 0 && out.size() < 200) out.add(new Mark(b.getPos(), color));
                }
    }

    private static boolean safe(BlockPos p) {
        BlockState s = mc.world.getBlockState(p);
        return s.isOf(Blocks.BEDROCK) || s.isOf(Blocks.OBSIDIAN);
    }

    private static void scanHoles() {
        if (mc.player.age % 10 != 0) return;
        holes.clear();
        BlockPos me = mc.player.getBlockPos();
        for (BlockPos p : BlockPos.iterate(me.add(-8, -4, -8), me.add(8, 2, 8)))
            if (mc.world.isAir(p) && mc.world.isAir(p.up()) && safe(p.down()) && safe(p.north())
                    && safe(p.south()) && safe(p.east()) && safe(p.west()) && holes.size() < 40)
                holes.add(new Mark(p.toImmutable(), 0x33AAFF));
    }
}
