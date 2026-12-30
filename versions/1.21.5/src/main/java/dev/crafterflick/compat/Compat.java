package dev.crafterflick.compat;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.util.Identifier;

/** Everything that differs between Minecraft versions. This one is for 1.21.5. */
public final class Compat {
    private Compat() {}

    public static KeyBinding key(String id, int code) {
        return new KeyBinding(id, InputUtil.Type.KEYSYM, code, "key.categories.crafterflick");
    }

    public static void texture(DrawContext ctx, Identifier id, int x, int y, int u, int v, int w, int h) {
        ctx.drawTexture(RenderLayer::getGuiTextured, id, x, y, (float) u, (float) v, w, h, 256, 256);
    }

    public static void sprite(DrawContext ctx, Identifier id, int x, int y, int w, int h) {
        ctx.drawGuiTexture(RenderLayer::getGuiTextured, id, x, y, w, h);
    }

    public static void particle(ClientWorld world, double x, double y, double z) {
        world.addParticleClient(ParticleTypes.HAPPY_VILLAGER, x, y, z, 0, 0, 0);
    }
}
