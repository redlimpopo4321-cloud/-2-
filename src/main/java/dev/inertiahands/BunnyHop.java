package dev.inertiahands;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

/** Банни-хоп: держите пробел и двигайтесь, стрейф в сторону поворота мыши разгоняет сильнее. */
final class BunnyHop {
    private static final double START = 0.34, PER_HOP = 0.02, STRAFE = 0.005, MAX = 0.62; // блоков за тик

    private static boolean enabled = true, wasOnGround = true;
    private static double speed = START;
    private static float lastYaw;
    private static int groundTicks;

    static void register() {
        KeyBinding toggle = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "Банни-хоп вкл/выкл", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_N, "category.inertiahands"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            ClientPlayerEntity p = client.player;
            while (toggle.wasPressed()) {
                enabled = !enabled;
                if (p != null) p.sendMessage(Text.literal("Банни-хоп: " + (enabled ? "вкл" : "выкл")), true);
            }
            if (p != null && !client.isPaused()) tick(p, client.currentScreen == null);
        });
    }

    private static void tick(ClientPlayerEntity p, boolean playing) {
        float yaw = p.getYaw();
        float turn = yaw - lastYaw;
        lastYaw = yaw;
        float forward = p.input.movementForward, side = p.input.movementSideways; // side > 0 значит влево
        boolean onGround = p.isOnGround();
        groundTicks = onGround ? groundTicks + 1 : 0;

        boolean active = enabled && playing && p.input.jumping && (forward != 0 || side != 0)
                && !p.getAbilities().flying && !p.hasVehicle() && !p.isTouchingWater() && !p.isInLava()
                && !p.isClimbing() && !p.isFallFlying() && !p.isSneaking() && p.hurtTime == 0;
        if (!active || p.horizontalCollision || groundTicks > 2) {
            speed = START;
            wasOnGround = onGround;
            return;
        }
        if (wasOnGround && !onGround) speed = Math.min(MAX, speed + PER_HOP);
        if (!onGround && side != 0 && turn * side < 0) speed = Math.min(MAX, speed + STRAFE);
        wasOnGround = onGround;

        double r = Math.toRadians(yaw), sin = Math.sin(r), cos = Math.cos(r);
        double x = side * cos - forward * sin, z = forward * cos + side * sin;
        double len = Math.hypot(x, z);
        Vec3d v = p.getVelocity();
        p.setVelocity(x / len * speed, v.y, z / len * speed);
    }
}
