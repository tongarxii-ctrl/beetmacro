package beet;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

public class BeetMacro implements ClientModInitializer {
    private record Frame(boolean[] keys, float yaw, float pitch, int slot) {}
    private enum State { IDLE, RECORDING, PLAYING }

    private final List<Frame> frames = new ArrayList<>();
    private State state = State.IDLE;
    private int index;
    private boolean[] last = new boolean[9];
    private KeyMapping recordKey, playKey;

    @Override
    public void onInitializeClient() {
        recordKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "อัด/หยุดอัด", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "BeetMacro"));
        playKey = KeyBindingHelper.registerKeyBinding(new KeyMapping(
                "เล่นวน/หยุด", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "BeetMacro"));
        ClientTickEvents.START_CLIENT_TICK.register(this::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> stop(mc));
    }

    private KeyMapping[] keys(Minecraft mc) {
        var o = mc.options;
        return new KeyMapping[]{o.keyUp, o.keyDown, o.keyLeft, o.keyRight,
                o.keyJump, o.keyShift, o.keySprint, o.keyAttack, o.keyUse};
    }

    private void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (!mc.player.isAlive() && state != State.IDLE) { stop(mc); return; }

        while (recordKey.consumeClick()) {
            if (state == State.RECORDING) {
                state = State.IDLE;
                say(mc, "อัดเสร็จ " + frames.size() / 20 + " วินาที");
            } else if (state == State.IDLE) {
                frames.clear();
                state = State.RECORDING;
                say(mc, "เริ่มอัด");
            }
        }
        while (playKey.consumeClick()) {
            if (state == State.IDLE && !frames.isEmpty()) {
                index = 0;
                state = State.PLAYING;
                say(mc, "เริ่มวน");
            } else if (state != State.IDLE && state != State.RECORDING) {
                stop(mc);
                say(mc, "หยุดแล้ว");
                return;
            }
        }

        if (state == State.RECORDING) record(mc);
        else if (state == State.PLAYING) play(mc);
    }

    private void record(Minecraft mc) {
        if (mc.screen != null) return;
        KeyMapping[] k = keys(mc);
        boolean[] down = new boolean[k.length];
        for (int i = 0; i < k.length; i++) down[i] = k[i].isDown();
        frames.add(new Frame(down, mc.player.getYRot(), mc.player.getXRot(),
                mc.player.getInventory().selected));
    }

    private void play(Minecraft mc) {
        if (mc.screen != null) { release(mc); return; }

        Frame f = frames.get(index);
        mc.player.setYRot(f.yaw());
        mc.player.setXRot(f.pitch());
        mc.player.getInventory().selected = f.slot();
        KeyMapping[] k = keys(mc);
        for (int i = 0; i < k.length; i++) {
            k[i].setDown(f.keys()[i]);
            if (f.keys()[i] && !last[i]) KeyMapping.click(KeyBindingHelper.getBoundKeyOf(k[i]));
        }
        last = f.keys();
        index = (index + 1) % frames.size();
    }

    private void release(Minecraft mc) {
        for (KeyMapping k : keys(mc)) k.setDown(false);
        last = new boolean[9];
    }

    private void stop(Minecraft mc) {
        if (state != State.IDLE && state != State.RECORDING) release(mc);
        state = State.IDLE;
    }

    private void say(Minecraft mc, String text) {
        mc.player.displayClientMessage(Component.literal("[BeetMacro] " + text), true);
    }
}
