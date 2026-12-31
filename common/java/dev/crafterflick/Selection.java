package dev.crafterflick;

import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.CrafterBlockEntity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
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

    /** True if at least point A is set here. */
    public boolean started() {
        return config.a != null && worldKey().equals(config.world);
    }

    public int[] a() {
        return config.a;
    }

    public int[] b() {
        return config.b;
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

    /** unloaded holds one spot of the area per chunk that is too far away to be loaded. */
    public record Scan(List<BlockPos> crafters, List<BlockPos> unloaded) {}

    /** Finds crafters through the loaded chunks' block entities, so big areas stay cheap. */
    public Scan scan() {
        List<BlockPos> found = new ArrayList<>();
        List<BlockPos> unloaded = new ArrayList<>();
        var chunks = MinecraftClient.getInstance().world.getChunkManager();
        for (int cx = min(0) >> 4; cx <= max(0) >> 4; cx++) {
            for (int cz = min(2) >> 4; cz <= max(2) >> 4; cz++) {
                WorldChunk chunk = chunks.getWorldChunk(cx, cz);
                if (chunk == null) {
                    unloaded.add(new BlockPos(
                            Math.max(min(0), Math.min(max(0), cx * 16 + 8)),
                            (min(1) + max(1)) / 2,
                            Math.max(min(2), Math.min(max(2), cz * 16 + 8))));
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (be instanceof CrafterBlockEntity && contains(be.getPos())) {
                        found.add(be.getPos().toImmutable());
                    }
                }
            }
        }
        return new Scan(found, unloaded);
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
