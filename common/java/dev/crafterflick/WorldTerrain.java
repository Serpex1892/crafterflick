package dev.crafterflick;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/** Reads the blocks around the player for the path finder. Made new for every search. */
public final class WorldTerrain implements PathFinder.Terrain {
    private static final double UNSAFE = 99;
    private static final Set<Block> HAZARDS = Set.of(
            Blocks.FIRE, Blocks.SOUL_FIRE, Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.MAGMA_BLOCK,
            Blocks.CACTUS, Blocks.SWEET_BERRY_BUSH, Blocks.WITHER_ROSE, Blocks.POWDER_SNOW, Blocks.COBWEB,
            Blocks.POINTED_DRIPSTONE, Blocks.NETHER_PORTAL, Blocks.END_PORTAL, Blocks.END_GATEWAY);

    private final ClientWorld world;
    private final Map<BlockPos, Double> heights = new HashMap<>();

    public WorldTerrain(ClientWorld world) {
        this.world = world;
    }

    /** 0 = nothing in the way, otherwise how high the block's collision reaches. */
    private double height(int x, int y, int z) {
        return heights.computeIfAbsent(new BlockPos(x, y, z), pos -> {
            BlockState state = world.getBlockState(pos);
            if (HAZARDS.contains(state.getBlock()) || !state.getFluidState().isEmpty()) return UNSAFE;
            var shape = state.getCollisionShape(world, pos);
            return shape.isEmpty() ? 0 : shape.getMax(Direction.Axis.Y);
        });
    }

    @Override
    public boolean free(int x, int y, int z) {
        return height(x, y, z) == 0;
    }

    @Override
    public double floor(int x, int y, int z) {
        if (!free(x, y + 1, z)) return Double.NaN;
        double inside = height(x, y, z);
        if (inside > 0.5) return Double.NaN;
        if (inside > 0) return y + inside; // on a slab, carpet, ...
        double below = height(x, y - 1, z);
        return below > 0.5 && below <= 1 ? y - 1 + below : Double.NaN;
    }
}
