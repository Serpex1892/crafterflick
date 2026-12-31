package dev.crafterflick.compat;

import dev.crafterflick.Lines;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayers;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;

import java.util.function.Consumer;
import java.util.function.Predicate;

/** Everything that differs between Minecraft versions. This one is for 1.21.11. */
public final class Compat {
    private static final KeyBinding.Category CATEGORY =
            KeyBinding.Category.create(Identifier.of("crafterflick", "main"));

    private Compat() {}

    public static KeyBinding key(String id, int code) {
        return new KeyBinding(id, InputUtil.Type.KEYSYM, code, CATEGORY);
    }

    public static void texture(DrawContext ctx, Identifier id, int x, int y, int u, int v, int w, int h) {
        ctx.drawTexture(RenderPipelines.GUI_TEXTURED, id, x, y, (float) u, (float) v, w, h, 256, 256);
    }

    public static void sprite(DrawContext ctx, Identifier id, int x, int y, int w, int h) {
        ctx.drawGuiTexture(RenderPipelines.GUI_TEXTURED, id, x, y, w, h);
    }

    /** Calls the drawer once per frame with a pen that draws lines in the world. */
    public static void onWorldRender(Consumer<Lines> drawer) {
        WorldRenderEvents.BEFORE_DEBUG_RENDER.register(context -> {
            Vec3d camera = context.worldState().cameraRenderState.pos;
            VertexConsumer buffer = context.consumers().getBuffer(RenderLayers.lines());
            MatrixStack.Entry matrix = context.matrices().peek();
            drawer.accept((x1, y1, z1, x2, y2, z2, color) -> {
                float dx = (float) (x2 - x1);
                float dy = (float) (y2 - y1);
                float dz = (float) (z2 - z1);
                float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (length == 0) return;
                buffer.vertex(matrix, (float) (x1 - camera.x), (float) (y1 - camera.y), (float) (z1 - camera.z))
                        .color(color).normal(matrix, dx / length, dy / length, dz / length).lineWidth(2.5f);
                buffer.vertex(matrix, (float) (x2 - camera.x), (float) (y2 - camera.y), (float) (z2 - camera.z))
                        .color(color).normal(matrix, dx / length, dy / length, dz / length).lineWidth(2.5f);
            });
        });
    }

    /** Tells the listener which key binds match a key pressed on this screen. */
    public static void onKeyPress(Screen screen, Consumer<Predicate<KeyBinding>> listener) {
        ScreenKeyboardEvents.afterKeyPress(screen).register((s, input) ->
                listener.accept(bind -> bind.matchesKey(input)));
    }
}
