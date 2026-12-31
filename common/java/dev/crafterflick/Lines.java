package dev.crafterflick;

/** Draws one line in the world. World coordinates, colour as 0xAARRGGBB. */
@FunctionalInterface
public interface Lines {
    void line(double x1, double y1, double z1, double x2, double y2, double z2, int color);

    default void box(double x1, double y1, double z1, double x2, double y2, double z2, int color) {
        rectangle(1, y1, x1, z1, x2, z2, color);
        rectangle(1, y2, x1, z1, x2, z2, color);
        line(x1, y1, z1, x1, y2, z1, color);
        line(x2, y1, z1, x2, y2, z1, color);
        line(x1, y1, z2, x1, y2, z2, color);
        line(x2, y1, z2, x2, y2, z2, color);
    }

    /** A rectangle standing at position t on the axis (0 = x, 1 = y, 2 = z), spanning the other two. */
    default void rectangle(int axis, double t, double u1, double v1, double u2, double v2, int color) {
        double[][] c = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
        for (int i = 0; i < 4; i++) {
            double[] p = c[i];
            double[] q = c[(i + 1) % 4];
            switch (axis) {
                case 0 -> line(t, p[0], p[1], t, q[0], q[1], color);
                case 1 -> line(p[0], t, p[1], q[0], t, q[1], color);
                default -> line(p[0], p[1], t, q[0], q[1], t, color);
            }
        }
    }
}
