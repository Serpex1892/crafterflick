package dev.crafterflick;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import dev.crafterflick.compat.Compat;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.client.player.ClientPreAttackCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.CrafterScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.item.Item;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommandManager.literal;

public final class CrafterFlick implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("crafterflick");
    /** The selection tool. */
    static final Item WAND = Items.BONE;

    private Flicker flicker;
    private Outline outline;
    private Config config;
    private Selection selection;
    private boolean openEditor;

    @Override
    public void onInitializeClient() {
        config = Config.load();
        selection = new Selection(config);
        flicker = new Flicker(config, selection);
        outline = new Outline(selection, flicker);
        Compat.onWorldRender(outline::draw);

        KeyBinding start = KeyBindingHelper.registerKeyBinding(Compat.key("key.crafterflick.start", GLFW.GLFW_KEY_K));
        KeyBinding pause = KeyBindingHelper.registerKeyBinding(Compat.key("key.crafterflick.pause", GLFW.GLFW_KEY_J));
        KeyBinding stop = KeyBindingHelper.registerKeyBinding(Compat.key("key.crafterflick.stop", GLFW.GLFW_KEY_H));
        KeyBinding edit = KeyBindingHelper.registerKeyBinding(Compat.key("key.crafterflick.edit", GLFW.GLFW_KEY_UNKNOWN));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            if (mc.player == null || mc.world == null || mc.interactionManager == null) {
                flicker.abort(mc);
                outline.hide();
                return;
            }
            while (start.wasPressed()) flicker.start();
            while (pause.wasPressed()) flicker.pause();
            while (stop.wasPressed()) flicker.stop();
            while (edit.wasPressed()) openEditor = true;

            if (openEditor) {
                openEditor = false;
                mc.setScreen(new EditScreen(config, flicker::resetProgress));
            }
            flicker.tick(mc);
            outline.tick(mc);
        });

        // Minecraft ignores normal key binds while a screen is open, so listen on the crafters we open too.
        ScreenEvents.AFTER_INIT.register((mc, screen, width, height) -> {
            if (!(screen instanceof CrafterScreen) || !flicker.working()) return;
            Compat.onKeyPress(screen, pressed -> {
                if (pressed.test(pause)) flicker.pause();
                if (pressed.test(stop)) flicker.stop();
            });
        });

        // Left click with the bone selects instead of breaking the block.
        ClientPreAttackCallback.EVENT.register((mc, player, clickCount) -> {
            if (!player.getMainHandStack().isOf(WAND) || player.isSpectator()) return false;
            if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return false;
            if (clickCount > 0) {
                if (flicker.state() == Flicker.State.STOPPED) {
                    selection.click(hit.getBlockPos());
                } else {
                    say("§cStop first (/crafter stop) before selecting a new area.");
                }
            }
            return true;
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("crafter")
                .executes(c -> run(this::status))
                // The chat closes after the command runs, so the editor opens on the next tick.
                .then(literal("edit").executes(c -> run(() -> openEditor = true)))
                .then(literal("start").executes(c -> run(flicker::start)))
                .then(literal("stop").executes(c -> run(flicker::stop)))
                .then(literal("pause").executes(c -> run(flicker::pause)))
                .then(literal("speed")
                        .executes(c -> run(() -> say("§aSpeed: §f" + config.speed + "§7/10")))
                        .then(argument("value", IntegerArgumentType.integer(1, 10)).executes(c -> {
                            config.speed = IntegerArgumentType.getInteger(c, "value");
                            config.save();
                            say("§aSpeed set to §f" + config.speed + "§7/10");
                            return 1;
                        })))));
    }

    private static int run(Runnable action) {
        action.run();
        return 1;
    }

    private void status() {
        StringBuilder grid = new StringBuilder();
        for (int slot = 0; slot < 9; slot++) {
            grid.append(config.disabled[slot] ? "§c■" : "§a□");
            if (slot % 3 == 2 && slot < 8) grid.append("§7 | ");
        }
        say("§7" + flicker.state().name().toLowerCase() + ", speed " + config.speed + ", pattern " + grid
                + "§7, area " + (selection.ready() ? "§aselected" : "§cnot selected"));
        say("§7/crafter edit, start, stop, pause, speed <1-10>");
    }

    public static void say(String message) {
        send("§6[Crafter] §r" + message, false);
    }

    public static void hud(String message) {
        send(message, true);
    }

    private static void send(String message, boolean overlay) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player != null) mc.player.sendMessage(Text.literal(message), overlay);
    }
}
