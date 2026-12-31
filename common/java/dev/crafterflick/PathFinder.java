package dev.crafterflick;

import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

/** A* over blocks the player can stand on. Steps up one block, drops at most three, avoids hazards. */
public final class PathFinder {
    public interface Terrain {
        /** Height the player's feet would be at in this block, or NaN if you can't stand there safely. */
        double floor(int x, int y, int z);

        /** True if the player's body can pass through this block. */
        boolean free(int x, int y, int z);
    }

    public record Point(int x, int y, int z, double floor) {}

    private static final int MAX_NODES = 12000;
    private static final double EYE_HEIGHT = 1.62;
    private static final double MAX_JUMP = 1.2;
    private static final double MAX_DROP = 3.01;
    private static final int[][] DIRECTIONS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private static final class Node {
        final Point point;
        final double left;
        Node parent;
        double cost;

        Node(Point point, double left) {
            this.point = point;
            this.left = left;
        }
    }

    private record Entry(Node node, double cost, double total) {}

    private PathFinder() {}

    /**
     * Path to a spot from where any of the targets is within reach. If there is none, the path to the
     * spot that gets clearly closer. Empty if walking does not help.
     */
    public static List<Point> find(Terrain terrain, int x, int y, int z, List<BlockPos> targets, double reach) {
        double startFloor = terrain.floor(x, y, z);
        if (Double.isNaN(startFloor) || targets.isEmpty()) return List.of();

        Map<BlockPos, Node> nodes = new HashMap<>();
        PriorityQueue<Entry> open = new PriorityQueue<>(Comparator.comparingDouble(Entry::total));
        Point startPoint = new Point(x, y, z, startFloor);
        Node start = new Node(startPoint, distanceLeft(startPoint, targets, reach));
        nodes.put(new BlockPos(x, y, z), start);
        open.add(new Entry(start, 0, start.left));
        Node best = start;

        for (int visited = 0; !open.isEmpty() && visited < MAX_NODES; visited++) {
            Entry entry = open.poll();
            Node node = entry.node;
            if (entry.cost > node.cost) continue; // a shorter way here was found meanwhile
            if (node.left < best.left) best = node;
            if (node.left <= 0) return pathTo(node);

            for (int[] d : DIRECTIONS) {
                Point next = step(terrain, node.point, d[0], d[1]);
                if (next == null) continue;
                double cost = node.cost + (d[0] != 0 && d[1] != 0 ? 1.414 : 1)
                        + Math.abs(next.floor - node.point.floor) * 0.5;
                BlockPos key = new BlockPos(next.x, next.y, next.z);
                Node known = nodes.get(key);
                if (known == null) {
                    known = new Node(next, distanceLeft(next, targets, reach));
                    nodes.put(key, known);
                } else if (known.cost <= cost) {
                    continue;
                }
                known.cost = cost;
                known.parent = node;
                open.add(new Entry(known, cost, cost + known.left));
            }
        }
        return best.left < start.left - 3 ? pathTo(best) : List.of();
    }

    private static Point step(Terrain t, Point from, int dx, int dz) {
        int x = from.x + dx;
        int z = from.z + dz;
        if (dx != 0 && dz != 0) {
            // Diagonal only on level ground with nothing to bump into or fall off at the corners.
            double floor = t.floor(x, from.y, z);
            boolean level = Math.abs(floor - from.floor) < 0.1
                    && Math.abs(t.floor(x, from.y, from.z) - from.floor) < 0.1
                    && Math.abs(t.floor(from.x, from.y, z) - from.floor) < 0.1;
            return level ? new Point(x, from.y, z, floor) : null;
        }
        double floor = t.floor(x, from.y, z);
        if (reachable(from.floor, floor)) return new Point(x, from.y, z, floor);

        floor = t.floor(x, from.y + 1, z);
        if (reachable(from.floor, floor) && t.free(from.x, from.y + 2, from.z)) {
            return new Point(x, from.y + 1, z, floor);
        }
        if (!t.free(x, from.y, z) || !t.free(x, from.y + 1, z)) return null;
        for (int y = from.y - 1; y >= from.y - 3; y--) {
            floor = t.floor(x, y, z);
            if (reachable(from.floor, floor)) return new Point(x, y, z, floor);
            if (!t.free(x, y, z)) return null;
        }
        return null;
    }

    /** False for NaN as well. */
    private static boolean reachable(double from, double to) {
        return to - from <= MAX_JUMP && from - to <= MAX_DROP;
    }

    private static double distanceLeft(Point p, List<BlockPos> targets, double reach) {
        double best = Double.MAX_VALUE;
        for (BlockPos target : targets) {
            best = Math.min(best, distanceSquared(p.x + 0.5, p.floor + EYE_HEIGHT, p.z + 0.5, target));
        }
        return Math.max(0, Math.sqrt(best) - reach);
    }

    /** From a point to the nearest spot on a block. */
    public static double distanceSquared(double x, double y, double z, BlockPos block) {
        double dx = x - MathHelper.clamp(x, block.getX(), block.getX() + 1.0);
        double dy = y - MathHelper.clamp(y, block.getY(), block.getY() + 1.0);
        double dz = z - MathHelper.clamp(z, block.getZ(), block.getZ() + 1.0);
        return dx * dx + dy * dy + dz * dz;
    }

    private static List<Point> pathTo(Node node) {
        List<Point> path = new ArrayList<>();
        for (Node n = node; n != null; n = n.parent) path.add(n.point);
        Collections.reverse(path);
        return path;
    }
}
