package dev.inertiahands;

import dev.inertiahands.anim.AnimationController;
import java.io.*;
import java.nio.file.*;
import java.util.Properties;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.UseAction;
import org.lwjgl.glfw.GLFW;

public final class InertiaHandsClient implements ClientModInitializer {
    public static final AnimationController CONTROLLER = new AnimationController();
    public static boolean enabled = true;

    private static final AnimationController.Input INPUT = new AnimationController.Input();
    private static ClientPlayerEntity tracked;
    private static double x, y, z;
    private static float vx, vy, vz;
    private static long last;

    @Override
    public void onInitializeClient() {
        loadConfig();
        BunnyHop.register();
        KeyBinding inspect = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.inertiahands.inspect", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_Y, "category.inertiahands"));
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.inertiahands.toggle", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "category.inertiahands"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (inspect.wasPressed()) CONTROLLER.startInspect();
            while (toggle.wasPressed()) enabled = !enabled;
            ClientPlayerEntity p = client.player;
            if (p == null) { tracked = null; return; }
            if (p == tracked) {
                vx = (float) (p.getX() - x); vy = (float) (p.getY() - y); vz = (float) (p.getZ() - z);
                if (vx * vx + vy * vy + vz * vz > 16f) vx = vy = vz = 0f; // телепорт
            } else vx = vy = vz = 0f;
            tracked = p;
            x = p.getX(); y = p.getY(); z = p.getZ();
        });
    }

    public static void frame(ClientPlayerEntity p, float tickProgress) {
        long now = System.nanoTime();
        float dt = last == 0 || MinecraftClient.getInstance().isPaused() ? 0f : (now - last) / 1e9f;
        last = now;
        AnimationController.Input in = INPUT;
        in.yaw = p.getYaw(tickProgress);
        in.pitch = p.getPitch(tickProgress);
        double r = Math.toRadians(in.yaw);
        float sin = (float) Math.sin(r), cos = (float) Math.cos(r);
        in.forward = -vx * sin + vz * cos;
        in.strafe = -vx * cos - vz * sin;
        in.vertical = vy;
        in.onGround = p.isOnGround() || p.getAbilities().flying || p.hasVehicle() || p.isTouchingWater() || p.isClimbing();
        in.sneaking = p.isSneaking() && !p.getAbilities().flying;
        in.sprinting = p.isSprinting();
        in.using = p.isUsingItem();
        in.blocking = in.using && p.getActiveItem().getUseAction() == UseAction.BLOCK;
        in.attacking = p.handSwinging;
        CONTROLLER.update(in, dt);
    }

    private static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("inertiahands.properties");
        try {
            if (!Files.exists(file)) Files.writeString(file, "sway=1.0\nbob=1.0\n");
            Properties props = new Properties();
            try (Reader reader = Files.newBufferedReader(file)) { props.load(reader); }
            CONTROLLER.swayScale = Float.parseFloat(props.getProperty("sway", "1"));
            CONTROLLER.bobScale = Float.parseFloat(props.getProperty("bob", "1"));
        } catch (IOException | NumberFormatException e) {
            System.err.println("[Inertia Hands] config: " + e.getMessage());
        }
    }
}
