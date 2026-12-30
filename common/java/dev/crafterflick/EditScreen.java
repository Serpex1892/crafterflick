package dev.crafterflick;

import dev.crafterflick.compat.Compat;
import dev.crafterflick.compat.CompatScreen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.Arrays;

/** Looks like the vanilla crafter. Click a slot to switch it off or on in the pattern. */
public final class EditScreen extends CompatScreen {
    private static final Identifier CRAFTER = Identifier.ofVanilla("textures/gui/container/crafter.png");
    private static final Identifier DISABLED_SLOT = Identifier.ofVanilla("container/crafter/disabled_slot");
    private static final Identifier REDSTONE = Identifier.ofVanilla("container/crafter/unpowered_redstone");
    private static final int WIDTH = 176;
    private static final int TOP = 79;   // crafter part of the texture, without the player inventory
    private static final int BOTTOM = 7; // bottom border of the texture

    private final Config config;
    private final Runnable onChange;
    private int left;
    private int top;

    public EditScreen(Config config, Runnable onChange) {
        super(Text.literal("Crafter pattern"));
        this.config = config;
        this.onChange = onChange;
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - TOP - BOTTOM - 24) / 2;
        int y = top + TOP + BOTTOM + 4;
        addDrawableChild(ButtonWidget.builder(Text.literal("All off"), b -> setAll(true))
                .dimensions(left, y, 56, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("All on"), b -> setAll(false))
                .dimensions(left + 60, y, 56, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(left + 120, y, 56, 20).build());
    }

    private void setAll(boolean off) {
        Arrays.fill(config.disabled, off);
        changed();
    }

    private void changed() {
        config.save();
        onChange.run();
    }

    private int slotX(int slot) {
        return left + 26 + slot % 3 * 18;
    }

    private int slotY(int slot) {
        return top + 17 + slot / 3 * 18;
    }

    private int slotAt(double x, double y) {
        for (int slot = 0; slot < 9; slot++) {
            double dx = x - slotX(slot);
            double dy = y - slotY(slot);
            if (dx >= -1 && dx < 17 && dy >= -1 && dy < 17) return slot;
        }
        return -1;
    }

    @Override
    protected boolean clicked(double x, double y, int button) {
        int slot = slotAt(x, y);
        if (slot < 0 || button > 1) return false;
        config.disabled[slot] = !config.disabled[slot];
        if (client != null && client.player != null) {
            client.player.playSound(SoundEvents.UI_BUTTON_CLICK.value(), 0.4f, config.disabled[slot] ? 0.75f : 1.0f);
        }
        changed();
        return true;
    }

    @Override
    public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.renderBackground(ctx, mouseX, mouseY, delta);
        Compat.texture(ctx, CRAFTER, left, top, 0, 0, WIDTH, TOP);
        Compat.texture(ctx, CRAFTER, left, top + TOP, 0, 166 - BOTTOM, WIDTH, BOTTOM);
        Compat.sprite(ctx, REDSTONE, left + 97, top + 35, 16, 16);
        for (int slot = 0; slot < 9; slot++) {
            if (config.disabled[slot]) {
                Compat.sprite(ctx, DISABLED_SLOT, slotX(slot) - 1, slotY(slot) - 1, 18, 18);
            }
        }
        ctx.drawText(textRenderer, title, left + (WIDTH - textRenderer.getWidth(title)) / 2, top + 6, 0xFF404040, false);
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        super.render(ctx, mouseX, mouseY, delta);
        int slot = slotAt(mouseX, mouseY);
        if (slot >= 0) {
            ctx.fill(slotX(slot), slotY(slot), slotX(slot) + 16, slotY(slot) + 16, 0x80FFFFFF);
            ctx.drawTooltip(textRenderer,
                    Text.literal(config.disabled[slot] ? "Off - click to turn on" : "On - click to turn off"),
                    mouseX, mouseY);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
