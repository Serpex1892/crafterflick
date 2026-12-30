package dev.crafterflick;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.network.packet.c2s.play.CloseHandledScreenC2SPacket;
import net.minecraft.screen.CrafterScreenHandler;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Works through the crafters one at a time: open it (without showing the screen), switch the slots
 * that are wrong, wait until the server confirms, close it, go to the next one in reach.
 */
public final class Flicker {
    public enum State { STOPPED, RUNNING, PAUSED }

    private enum Phase { OPENING, READING, SENDING, CONFIRMING }

    private static final int OPEN_TIMEOUT = 60;
    private static final int READ_DELAY = 2;
    private static final int CONFIRM_TIMEOUT = 40;
    private static final int MAX_TRIES = 3;

    private final Config config;
    private final Selection selection;

    private State state = State.STOPPED;
    private int run;
    private final Set<BlockPos> done = new HashSet<>();
    private final Set<BlockPos> failed = new HashSet<>();
    private final Set<BlockPos> blockedByItems = new HashSet<>();
    private final Map<BlockPos, Integer> tries = new HashMap<>();
    private int cooldown;
    private int scanTimer;

    // The crafter being worked on right now
    private BlockPos current;
    private int currentRun;
    private boolean[] wanted;
    private Phase phase;
    private int phaseTicks;
    private int nextSlot;
    private CrafterScreenHandler handler;

    public Flicker(Config config, Selection selection) {
        this.config = config;
        this.selection = selection;
    }

    public State state() {
        return state;
    }

    public void start() {
        if (state == State.PAUSED) {
            state = State.RUNNING;
            CrafterFlick.say("§aResumed.");
            return;
        }
        if (state == State.RUNNING) {
            CrafterFlick.say("§eAlready running.");
            return;
        }
        if (!selection.ready()) {
            CrafterFlick.say("§cNo area selected here. Hold a bone and left click point A, then point B.");
            return;
        }
        resetProgress();
        state = State.RUNNING;
        CrafterFlick.say("§aStarted. Crafters found: §f" + selection.scan().crafters().size());
    }

    public void pause() {
        switch (state) {
            case RUNNING -> {
                state = State.PAUSED;
                CrafterFlick.say("§ePaused. §7Progress is kept.");
            }
            case PAUSED -> start();
            case STOPPED -> CrafterFlick.say("§eNothing is running.");
        }
    }

    public void stop() {
        if (state == State.STOPPED) {
            CrafterFlick.say("§eNothing is running.");
            return;
        }
        state = State.STOPPED;
        CrafterFlick.say("§cStopped. §7Finished " + done.size() + " crafters.");
    }

    /** The pattern or the area changed, so crafters finished earlier have to be checked again. */
    public void resetProgress() {
        run++;
        done.clear();
        failed.clear();
        blockedByItems.clear();
        tries.clear();
        cooldown = 0;
        scanTimer = 0;
    }

    /** Left the world. */
    public void abort() {
        state = State.STOPPED;
        current = null;
        handler = null;
        resetProgress();
    }

    /** Called by the mixin. Returns true if we opened this crafter and no screen should be shown. */
    public boolean onOpenScreen(int syncId, ScreenHandlerType<?> type) {
        if (current == null || phase != Phase.OPENING || type != ScreenHandlerType.CRAFTER_3X3) return false;
        ClientPlayerEntity player = MinecraftClient.getInstance().player;
        if (player == null) return false;
        handler = ScreenHandlerType.CRAFTER_3X3.create(syncId, player.getInventory());
        player.currentScreenHandler = handler;
        enter(Phase.READING);
        return true;
    }

    public void tick(MinecraftClient mc) {
        // A crafter that is already open is always finished cleanly, even after pause or stop.
        if (current != null) {
            tickCurrent(mc);
            return;
        }
        if (state != State.RUNNING) return;
        if (cooldown > 0) {
            cooldown--;
            return;
        }
        if (scanTimer > 0) {
            scanTimer--;
            return;
        }
        pickNext(mc);
    }

    private void pickNext(MinecraftClient mc) {
        ClientPlayerEntity player = mc.player;
        if (!selection.ready()) {
            state = State.STOPPED;
            CrafterFlick.say("§cStopped: the selected area is not in this world.");
            return;
        }
        // Don't fight with a chest, the inventory or the edit screen the player has open.
        if (mc.currentScreen instanceof HandledScreen || mc.currentScreen instanceof EditScreen) return;
        if (player.currentScreenHandler != player.playerScreenHandler) return;
        if (player.isSpectator() || !player.isAlive()) return;

        Selection.Scan scan = selection.scan();
        Vec3d eye = player.getEyePos();
        double reach = player.getBlockInteractionRange();
        BlockPos best = null;
        double bestDistance = reach * reach;
        int left = 0;
        for (BlockPos pos : scan.crafters()) {
            if (done.contains(pos) || failed.contains(pos)) continue;
            left++;
            double distance = eye.squaredDistanceTo(closestPoint(pos, eye));
            if (distance < bestDistance) {
                bestDistance = distance;
                best = pos;
            }
        }

        if (best != null) {
            // Sneaking with an item in hand would place the item instead of opening the crafter.
            boolean holding = !player.getMainHandStack().isEmpty() || !player.getOffHandStack().isEmpty();
            if (player.isSneaking() && holding) {
                CrafterFlick.hud("§eStop sneaking to continue");
                return;
            }
            open(mc, best, eye);
            return;
        }

        scanTimer = 5;
        if (left > 0) {
            CrafterFlick.hud("§a" + done.size() + " done §7- §e" + left + " left, walk closer to them");
        } else if (!scan.everythingLoaded()) {
            CrafterFlick.hud("§a" + done.size() + " done §7- §ewalk closer to the rest of the area");
        } else {
            state = State.STOPPED;
            String message = "§aDone! §f" + done.size() + "§a crafters are set.";
            if (!blockedByItems.isEmpty()) {
                message += " §e" + blockedByItems.size() + " had items in slots that should be off, empty those first.";
            }
            if (!failed.isEmpty()) message += " §c" + failed.size() + " did not respond.";
            CrafterFlick.say(message);
        }
    }

    private void open(MinecraftClient mc, BlockPos pos, Vec3d eye) {
        current = pos;
        currentRun = run;
        wanted = config.disabled.clone();
        handler = null;
        nextSlot = 0;
        enter(Phase.OPENING);

        Vec3d hit = closestPoint(pos, eye);
        mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND,
                new BlockHitResult(hit, sideOf(pos, eye), pos, false));
        mc.player.swingHand(Hand.MAIN_HAND);
    }

    private void tickCurrent(MinecraftClient mc) {
        phaseTicks++;
        if (phase == Phase.OPENING) {
            if (phaseTicks > OPEN_TIMEOUT) finish(mc, false);
            return;
        }
        if (mc.player.currentScreenHandler != handler) { // the server closed it, e.g. we walked away
            finish(mc, false);
            return;
        }
        switch (phase) {
            case READING -> {
                if (phaseTicks >= READ_DELAY) enter(Phase.SENDING);
            }
            case SENDING -> {
                int budget = config.speed == 10 ? 9 : config.speed >= 8 ? 3 : 1;
                while (nextSlot < 9 && budget > 0) {
                    if (needsFlick(nextSlot)) {
                        mc.interactionManager.slotChangedState(nextSlot, handler.syncId, !wanted[nextSlot]);
                        budget--;
                    }
                    nextSlot++;
                }
                if (nextSlot >= 9) enter(Phase.CONFIRMING);
            }
            case CONFIRMING -> {
                boolean correct = true;
                for (int slot = 0; slot < 9; slot++) correct &= !needsFlick(slot);
                if (correct) {
                    finish(mc, true);
                } else if (phaseTicks > CONFIRM_TIMEOUT) {
                    finish(mc, false);
                }
            }
            default -> { }
        }
    }

    /** The game refuses to switch off a slot that has an item in it, so those are left alone. */
    private boolean needsFlick(int slot) {
        return handler.isSlotDisabled(slot) != wanted[slot] && !hasItemInTheWay(slot);
    }

    private boolean hasItemInTheWay(int slot) {
        return wanted[slot] && handler.getSlot(slot).hasStack();
    }

    private void finish(MinecraftClient mc, boolean success) {
        if (currentRun == run) {
            if (success) {
                done.add(current);
                for (int slot = 0; slot < 9; slot++) {
                    if (hasItemInTheWay(slot)) blockedByItems.add(current);
                }
            } else if (tries.merge(current, 1, Integer::sum) >= MAX_TRIES) {
                failed.add(current);
            }
        }
        if (handler != null && mc.player.currentScreenHandler == handler) {
            mc.player.networkHandler.sendPacket(new CloseHandledScreenC2SPacket(handler.syncId));
            mc.player.currentScreenHandler = mc.player.playerScreenHandler;
        }
        current = null;
        handler = null;
        cooldown = (10 - config.speed) * 2;
    }

    private void enter(Phase next) {
        phase = next;
        phaseTicks = 0;
    }

    private static Vec3d closestPoint(BlockPos pos, Vec3d eye) {
        return new Vec3d(
                MathHelper.clamp(eye.x, pos.getX(), pos.getX() + 1.0),
                MathHelper.clamp(eye.y, pos.getY(), pos.getY() + 1.0),
                MathHelper.clamp(eye.z, pos.getZ(), pos.getZ() + 1.0));
    }

    /** The side of the block that faces the player. */
    private static Direction sideOf(BlockPos pos, Vec3d eye) {
        double x = eye.x - (pos.getX() + 0.5);
        double y = eye.y - (pos.getY() + 0.5);
        double z = eye.z - (pos.getZ() + 0.5);
        double ax = Math.abs(x);
        double ay = Math.abs(y);
        double az = Math.abs(z);
        if (ay >= ax && ay >= az) return y > 0 ? Direction.UP : Direction.DOWN;
        if (ax >= az) return x > 0 ? Direction.EAST : Direction.WEST;
        return z > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
