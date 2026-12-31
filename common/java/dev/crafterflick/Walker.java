package dev.crafterflick;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.Comparator;
import java.util.List;

/** Walks to crafters that are out of reach by holding the normal forward and jump keys. */
public final class Walker {
    public enum Result { WALKING, NO_WAY, FLYING }

    private static final int MAX_TARGETS = 32;
    private static final int STUCK_TICKS = 40;
    private static final int RETRY_TICKS = 30;

    private List<PathFinder.Point> path = List.of();
    private int index;
    private int ticksOnPoint;
    private int retry;
    private boolean holdingKeys;

    public boolean walking() {
        return index < path.size();
    }

    /** Looks for a way to the nearest target and starts walking. */
    public Result walkTo(MinecraftClient mc, List<BlockPos> targets, double reach) {
        ClientPlayerEntity player = mc.player;
        if (player.getAbilities().flying) return Result.FLYING;
        if (retry > 0) {
            retry--;
            return Result.NO_WAY;
        }
        if (!player.isOnGround()) return Result.WALKING; // still landing

        List<BlockPos> nearest = targets.stream()
                .sorted(Comparator.comparingDouble(t ->
                        PathFinder.distanceSquared(player.getX(), player.getY(), player.getZ(), t)))
                .limit(MAX_TARGETS)
                .toList();
        path = PathFinder.find(new WorldTerrain(mc.world),
                MathHelper.floor(player.getX()), MathHelper.floor(player.getY() + 0.2), MathHelper.floor(player.getZ()),
                nearest, reach - 0.4);
        index = 0;
        ticksOnPoint = 0;
        if (path.isEmpty()) {
            retry = RETRY_TICKS;
            return Result.NO_WAY;
        }
        return Result.WALKING;
    }

    public void tick(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        var keys = mc.options;
        if (player.getAbilities().flying) {
            stop(mc);
            return;
        }
        // The player steers: let go and look for a new way afterwards.
        if (keys.backKey.isPressed() || keys.leftKey.isPressed() || keys.rightKey.isPressed()) {
            stop(mc);
            return;
        }

        PathFinder.Point point = path.get(index);
        double dx = point.x() + 0.5 - player.getX();
        double dz = point.z() + 0.5 - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        double climb = point.floor() - player.getY();
        if (distance < 0.3 && Math.abs(climb) < 0.6) {
            index++;
            ticksOnPoint = 0;
            if (!walking()) release(mc);
            return;
        }
        if (++ticksOnPoint > STUCK_TICKS || distance > 4) {
            stop(mc); // blocked or pushed away, the next search starts from here
            retry = 5;
            return;
        }

        if (distance > 0.1) player.setYaw((float) Math.toDegrees(Math.atan2(-dx, dz)));
        keys.forwardKey.setPressed(distance > 0.15);
        keys.jumpKey.setPressed(climb > 0.6 && distance < 1.3 && player.isOnGround());
        holdingKeys = true;
    }

    public void stop(MinecraftClient mc) {
        path = List.of();
        index = 0;
        release(mc);
    }

    public void reset() {
        retry = 0;
    }

    private void release(MinecraftClient mc) {
        if (!holdingKeys) return;
        holdingKeys = false;
        mc.options.forwardKey.setPressed(false);
        mc.options.jumpKey.setPressed(false);
    }
}
