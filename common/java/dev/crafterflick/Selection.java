package dev.crafterflick;

import dev.crafterflick.compat.Compat;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.CrafterBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;

import java.util.ArrayList;
import java.util.List;

/** The box between point A and point B. Lives in the config so it survives a restart. */
public final class Selection {
    private final Config config;

    public Selection(Config config) {
        this.config = config;
    }

    /** First click sets A, second sets B, third starts a new selection. */
    public void click(BlockPos pos) {
        String here = worldKey();
        boolean settingB = here.equals(config.world) && config.a != null && config.b == null;
        int[] point = {pos.getX(), pos.getY(), pos.getZ()};
        if (settingB) {
            config.b = point;
        } else {
            config.world = here;
            config.a = point;
            config.b = null;
        }
        config.save();

        String where = pos.getX() + ", " + pos.getY() + ", " + pos.getZ();
        if (settingB) {
            CrafterFlick.say("§aPoint B set §7(" + where + ")§a. Crafters found: §f" + scan().crafters().size());
        } else {
            CrafterFlick.say("§aPoint A set §7(" + where + ")§a. Now left click point B.");
        }
    }

    /** True if both points are set in the world and dimension the player is in now. */
    public boolean ready() {
        return config.a != null && config.b != null && worldKey().equals(config.world);
    }

    private int min(int axis) {
        return Math.min(config.a[axis], config.b[axis]);
    }

    private int max(int axis) {
        return Math.max(config.a[axis], config.b[axis]);
    }

    private boolean contains(BlockPos p) {
        return p.getX() >= min(0) && p.getX() <= max(0)
                && p.getY() >= min(1) && p.getY() <= max(1)
                && p.getZ() >= min(2) && p.getZ() <= max(2);
    }

    public record Scan(List<BlockPos> crafters, boolean everythingLoaded) {}

    /** Finds crafters through the loaded chunks' block entities, so big areas stay cheap. */
    public Scan scan() {
        List<BlockPos> found = new ArrayList<>();
        boolean loaded = true;
        var chunks = MinecraftClient.getInstance().world.getChunkManager();
        for (int cx = min(0) >> 4; cx <= max(0) >> 4; cx++) {
            for (int cz = min(2) >> 4; cz <= max(2) >> 4; cz++) {
                WorldChunk chunk = chunks.getWorldChunk(cx, cz);
                if (chunk == null) {
                    loaded = false;
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof CrafterBlockEntity && contains(be.getPos())) {
                        found.add(be.getPos().toImmutable());
                    }
                }
            }
        }
        return new Scan(found, loaded);
    }

    /** Draws the edges of the box with particles. */
    public void drawOutline() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (config.a == null || !worldKey().equals(config.world)) return;
        int[] b = config.b == null ? config.a : config.b;
        double[] lo = new double[3];
        double[] hi = new double[3];
        for (int i = 0; i < 3; i++) {
            lo[i] = Math.min(config.a[i], b[i]);
            hi[i] = Math.max(config.a[i], b[i]) + 1;
        }
        Vec3d eye = mc.player.getEyePos();
        for (int axis = 0; axis < 3; axis++) {
            int u = (axis + 1) % 3;
            int v = (axis + 2) % 3;
            double length = hi[axis] - lo[axis];
            int steps = (int) Math.max(1, Math.min(64, Math.ceil(length)));
            for (int corner = 0; corner < 4; corner++) {
                double[] p = new double[3];
                p[u] = (corner & 1) == 0 ? lo[u] : hi[u];
                p[v] = (corner & 2) == 0 ? lo[v] : hi[v];
                for (int s = 0; s <= steps; s++) {
                    p[axis] = lo[axis] + length * s / steps;
                    if (eye.squaredDistanceTo(p[0], p[1], p[2]) < 32 * 32) {
                        Compat.particle(mc.world, p[0], p[1], p[2]);
                    }
                }
            }
        }
    }

    private static String worldKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        String name;
        if (mc.getServer() != null) {
            name = "singleplayer/" + mc.getServer().getSaveProperties().getLevelName();
        } else if (mc.getCurrentServerEntry() != null) {
            name = mc.getCurrentServerEntry().address;
        } else {
            name = "unknown";
        }
        return name + "|" + mc.world.getRegistryKey().getValue();
    }
}
