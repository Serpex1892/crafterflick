package dev.crafterflick;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;

import java.util.List;

/** The WorldEdit-style view: red grid around the area, point A green, point B blue, every crafter marked. */
public final class Outline {
    private static final int GRID = 0xFFE04040;
    private static final int POINT_A = 0xFF33DD33;
    private static final int POINT_B = 0xFF4040FF;
    private static final int TODO = 0xFFFFD020;
    private static final int WORKING = 0xFFFFFFFF;
    private static final int DONE = 0xFF20FF60;
    private static final int PROBLEM = 0xFFFF40FF;
    private static final int MAX_GRID_LINES = 48;

    private final Selection selection;
    private final Flicker flicker;
    private boolean visible;
    private int[] a;
    private int[] b;
    private List<BlockPos> crafters = List.of();
    private int timer;

    public Outline(Selection selection, Flicker flicker) {
        this.selection = selection;
        this.flicker = flicker;
    }

    public void hide() {
        visible = false;
    }

    /** Once per tick. Shown while holding the bone and while the mod is working. */
    public void tick(MinecraftClient mc) {
        boolean show = mc.player.getMainHandStack().isOf(CrafterFlick.WAND)
                || flicker.state() != Flicker.State.STOPPED;
        if (!show || !selection.started()) {
            visible = false;
            return;
        }
        if (!visible) timer = 0;
        visible = true;
        a = selection.a();
        b = selection.b();
        if (--timer <= 0) {
            timer = 10;
            crafters = selection.ready() ? selection.scan().crafters() : List.of();
        }
    }

    public void draw(Lines lines) {
        if (!visible) return;
        if (b != null) {
            grid(lines);
            for (BlockPos pos : crafters) {
                block(lines, pos.getX(), pos.getY(), pos.getZ(), 0.015, switch (flicker.markOf(pos)) {
                    case TODO -> TODO;
                    case WORKING -> WORKING;
                    case DONE -> DONE;
                    case PROBLEM -> PROBLEM;
                });
            }
            block(lines, b[0], b[1], b[2], 0.008, POINT_B);
        }
        block(lines, a[0], a[1], a[2], 0.01, POINT_A);
    }

    private static void block(Lines lines, int x, int y, int z, double grow, int color) {
        lines.box(x - grow, y - grow, z - grow, x + 1 + grow, y + 1 + grow, z + 1 + grow, color);
    }

    private void grid(Lines lines) {
        double grow = 0.004;
        for (int axis = 0; axis < 3; axis++) {
            int u = axis == 0 ? 1 : 0;
            int v = axis == 2 ? 1 : 2;
            int from = Math.min(a[axis], b[axis]);
            int to = Math.max(a[axis], b[axis]) + 1;
            // One line per block, fewer in huge areas so the frame rate stays fine.
            int step = Math.max(1, (int) Math.ceil((to - from) / (double) MAX_GRID_LINES));
            for (int t = from; ; t = Math.min(to, t + step)) {
                double at = t == from ? t - grow : t == to ? t + grow : t;
                lines.rectangle(axis, at,
                        Math.min(a[u], b[u]) - grow, Math.min(a[v], b[v]) - grow,
                        Math.max(a[u], b[u]) + 1 + grow, Math.max(a[v], b[v]) + 1 + grow, GRID);
                if (t == to) break;
            }
        }
    }
}
