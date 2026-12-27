package dev.inertiahands.anim;

/**
 * Состояния и смешивание анимаций. Не зависит от Minecraft.
 * Приоритет: использование/блок > атака > доставание/убирание > осмотр > движение > покой.
 */
public final class AnimationController {
    public enum Style { HAND, SWORD, TOOL, OTHER, KARAMBIT }

    /** Входные данные кадра. Скорости в блоках за тик, углы в градусах. */
    public static final class Input {
        public float yaw, pitch, forward, strafe, vertical;
        public boolean onGround = true, sneaking, sprinting, using, blocking, attacking;
    }

    private static final class HandState {
        Object item;
        int slot = -1;
        float draw = 1f, spin, inspectAt;
        boolean backhand, swinging;
        final Pose attack = new Pose();
    }

    public float swayScale = 1f, bobScale = 1f;

    private final Spring yawLag = new Spring(130, 15), pitchLag = new Spring(130, 15);
    private final Spring fwd = new Spring(90, 11), side = new Spring(90, 11);
    private final Spring jump = new Spring(110, 12), land = new Spring(170, 16);
    private final HandState[] hands = { new HandState(), new HandState() };
    private float lastYaw, lastPitch, time, phase, move, sprint, sneak, fall, use, block, fallSpeed;
    private float inspectTime = -1f, inspect, dt, inspectLength = 3.2f;
    private boolean first = true, wasOnGround = true;
    private final Pose base = new Pose(), gun = new Pose();

    /** Только инерция и приземление, для оружия со своими анимациями. */
    public Pose gun() { return gun; }

    private static final Track INSPECT = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.45f, -0.22f, 0.12f, 0.06f, -8, 38, -16},
            new float[]{1.25f, -0.25f, 0.15f, 0.08f, -12, 50, -22},
            new float[]{1.85f, -0.18f, 0.10f, 0.05f, 22, -28, 26},
            new float[]{2.55f, -0.16f, 0.12f, 0.06f, 16, -36, 34},
            new float[]{3.20f, 0, 0, 0, 0, 0, 0});

    private static final Track SWORD = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.12f, 0.10f, 0.09f, 0.04f, 12, -18, -22},
            new float[]{0.38f, -0.38f, -0.10f, -0.18f, -52, 36, 42},
            new float[]{0.62f, -0.26f, -0.16f, -0.08f, -34, 22, 30},
            new float[]{1.00f, 0, 0, 0, 0, 0, 0});
    private static final Track TOOL = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.20f, 0.04f, 0.14f, 0.08f, 28, -6, -6},
            new float[]{0.48f, -0.14f, -0.10f, -0.16f, -62, 12, 10},
            new float[]{0.66f, -0.10f, -0.06f, -0.10f, -42, 8, 6},
            new float[]{1.00f, 0, 0, 0, 0, 0, 0});
    private static final Track PUNCH = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.14f, 0.05f, -0.02f, 0.10f, 6, -6, 0},
            new float[]{0.40f, -0.22f, 0.10f, -0.34f, -14, 18, -8},
            new float[]{1.00f, 0, 0, 0, 0, 0, 0});

    // Керамбит: показать клинок, два прокрута на кольце, поймать, показать другую сторону
    private static final Track KNIFE_INSPECT = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.50f, -0.24f, 0.14f, 0.05f, -6, 62, -10},
            new float[]{1.30f, -0.26f, 0.16f, 0.07f, -10, 72, -16},
            new float[]{1.80f, -0.16f, 0.12f, 0.02f, 4, 8, 6},
            new float[]{2.80f, -0.16f, 0.11f, 0.02f, 0, 4, 4},
            new float[]{3.40f, -0.20f, 0.13f, 0.06f, 14, -55, 24},
            new float[]{4.10f, -0.18f, 0.11f, 0.05f, 10, -62, 30},
            new float[]{4.60f, 0, 0, 0, 0, 0, 0});
    private static final Track SLASH = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.14f, 0.12f, 0.08f, 0.04f, 10, -25, -30},
            new float[]{0.40f, -0.42f, -0.04f, -0.22f, -22, 48, 55},
            new float[]{0.65f, -0.30f, -0.12f, -0.10f, -24, 30, 36},
            new float[]{1.00f, 0, 0, 0, 0, 0, 0});
    private static final Track BACKSLASH = new Track(
            new float[]{0.00f, 0, 0, 0, 0, 0, 0},
            new float[]{0.14f, -0.30f, -0.02f, -0.04f, -10, 30, 35},
            new float[]{0.42f, 0.04f, 0.14f, -0.26f, 16, -40, -45},
            new float[]{0.68f, 0.03f, 0.09f, -0.12f, 10, -24, -26},
            new float[]{1.00f, 0, 0, 0, 0, 0, 0});

    private static float smooth(float t) {
        t = Math.max(0f, Math.min(1f, t));
        return t * t * (3f - 2f * t);
    }

    /** Угол прокрута на кольце для последней нарисованной руки. */
    public float spin(boolean main) { return hands[main ? 0 : 1].spin; }

    private static float blend(float from, float to, float rate, float dt) {
        return from + (to - from) * (1f - (float) Math.exp(-rate * dt));
    }

    private static float clamp(float v, float limit) { return Math.max(-limit, Math.min(limit, v)); }

    private static float wrap(float a) {
        a %= 360f;
        return a >= 180f ? a - 360f : a < -180f ? a + 360f : a;
    }

    public void startInspect() {
        if (inspectTime < 0f && use < 0.1f) inspectTime = 0f;
    }

    /** Вызывается один раз за кадр. */
    public void update(Input in, float frame) {
        dt = Math.max(0f, Math.min(frame, 0.05f));
        if (dt == 0f) return;
        if (first) { lastYaw = in.yaw; lastPitch = in.pitch; first = false; }
        time += dt;

        float yawRate = clamp(wrap(in.yaw - lastYaw) / dt, 600f);
        float pitchRate = clamp((in.pitch - lastPitch) / dt, 600f);
        lastYaw = in.yaw; lastPitch = in.pitch;
        float yl = yawLag.update(clamp(yawRate * 0.035f, 11f), dt) * swayScale;
        float pl = pitchLag.update(clamp(pitchRate * 0.03f, 9f), dt) * swayScale;

        // Разница между пружиной и реальной скоростью даёт разгон, торможение и смену направления
        float df = (fwd.update(in.forward, dt) - in.forward) * swayScale;
        float ds = (side.update(in.strafe, dt) - in.strafe) * swayScale;

        float speed = (float) Math.hypot(in.forward, in.strafe);
        move = blend(move, in.onGround ? Math.min(speed / 0.2f, 1f) : 0f, 9, dt);
        sprint = blend(sprint, in.sprinting && !in.using ? 1f : 0f, 8, dt);
        sneak = blend(sneak, in.sneaking ? 1f : 0f, 10, dt);
        use = blend(use, in.using ? 1f : 0f, 12, dt);
        block = blend(block, in.blocking ? 1f : 0f, 16, dt);
        phase = (phase + dt * (in.onGround ? Math.min(speed, 0.4f) : 0f) * 40f) % ((float) Math.PI * 4f);

        if (wasOnGround && !in.onGround && in.vertical > 0.1f) jump.velocity -= 0.75f;
        if (!in.onGround) fallSpeed = Math.max(fallSpeed, -in.vertical);
        if (!wasOnGround && in.onGround) {
            if (fallSpeed > 0.2f) land.velocity -= Math.min(fallSpeed, 1.5f) * 1.6f;
            fallSpeed = 0f;
        }
        wasOnGround = in.onGround;
        fall = blend(fall, !in.onGround && in.vertical < -0.3f ? Math.min((-in.vertical - 0.3f) * 1.6f, 1f) : 0f, 7, dt);
        float j = jump.update(0, dt), l = land.update(0, dt);

        if (inspectTime >= 0f) {
            boolean cancel = in.attacking || in.using || in.sprinting;
            inspectTime += dt;
            if (cancel || inspectTime > inspectLength) inspectTime = -1f;
        }
        inspect = blend(inspect, inspectTime >= 0f ? 1f : 0f, 14, dt);

        float calm = 1f - 0.75f * use;
        float walk = move * (1f - sprint) * bobScale * calm;
        float run = move * sprint * bobScale * calm;
        float idle = (1f - move) * (1f - inspect) * calm;
        float s = (float) Math.sin(phase * 0.5f), step = (float) Math.abs(Math.cos(phase * 0.5f));

        base.x = base.y = base.z = base.rx = base.ry = base.rz = 0;
        // покой: дыхание
        base.add(0.004f * (float) Math.sin(time * 0.9f) * idle, 0.009f * (float) Math.sin(time * 1.8f) * idle, 0,
                0.5f * (float) Math.sin(time * 1.8f + 0.7f) * idle, 0, 0);
        // ходьба и бег
        base.add(s * 0.028f * walk, (step - 0.6f) * 0.030f * walk, 0, step * 0.9f * walk, s * 1.2f * walk, s * 1.6f * walk);
        base.add(s * 0.065f * run, (step - 0.6f) * 0.070f * run, s * 0.02f * run, step * 3f * run, s * 4f * run, s * 4.5f * run);
        base.add(-0.04f * sprint, -0.05f * sprint, 0.03f * sprint, -7f * sprint, 9f * sprint, -7f * sprint);
        // приседание, падение, прыжок, приземление
        base.add(-0.05f * sneak, -0.035f * sneak, 0.03f * sneak, 0, 0, -5f * sneak);
        base.add(0, 0.09f * fall, -0.03f * fall, 9f * fall, 0, 4f * fall * (float) Math.sin(time * 11f));
        base.add(0, j + l, 0, j * 55f + l * 70f, 0, l * 25f);
        // инерция камеры и движения
        base.add(-yl * 0.0065f, pl * 0.0065f, 0, -pl * 0.7f, yl * 0.8f, yl * 0.55f);
        base.add(clamp(ds * 0.45f, 0.09f), 0, clamp(-df * 0.45f, 0.09f), clamp(df * 22f, 6f), 0,
                clamp(ds * 40f - in.strafe * 12f * swayScale, 8f));

        // малая амплитуда: поворот идёт вокруг камеры, прицел не должен уезжать
        gun.x = gun.y = gun.z = gun.rx = gun.ry = gun.rz = 0;
        gun.add(-yl * 0.0015f, pl * 0.0015f + (j + l) * 0.35f, 0, (j + l) * 6f, yl * 0.12f, yl * 0.2f);
    }

    /**
     * Поза одной руки.
     * @param item что рисуется сейчас; @param pending предмет уже сменили, старый убирается
     * @param equipRaw ванильная опущенность 0..1; @param swing ванильный прогресс удара 0..1
     * @return поза, уже отражённая для левой руки (mirror = -1)
     */
    public Pose hand(boolean main, int mirror, Object item, int slot, boolean pending,
                     float equipRaw, float swing, Style style, boolean active) {
        HandState h = hands[main ? 0 : 1];
        if (item != h.item || (main && slot != h.slot && !pending)) {
            h.item = item; h.slot = slot; h.draw = 0f; h.spin = 0f;
            if (main) inspectTime = -1f;
        }
        h.draw = Math.min(1f, h.draw + dt / (style == Style.KARAMBIT ? 0.75f : 0.42f));

        Pose target = new Pose();
        boolean knife = style == Style.KARAMBIT;
        if (swing > 0f && !h.swinging) h.backhand = !h.backhand;
        h.swinging = swing > 0f;
        if (swing > 0f && knife) target = (h.backhand ? SLASH : BACKSLASH).sample(swing);
        else if (swing > 0f) {
            Track t = style == Style.SWORD ? SWORD : style == Style.HAND ? PUNCH : TOOL;
            target = t.sample(swing);
        }
        h.attack.approach(target, 1f - (float) Math.exp(-35f * dt));

        Pose p = new Pose();
        // доставание: выход снизу с разворотом и лёгким перелётом
        float inv = (knife ? Math.min(1f, h.draw * 1.7f) : h.draw) - 1f;
        float out = 1f - (1f + inv * inv * (2.4f * inv + 1.4f));
        p.add(0.10f * out, -0.55f * out, 0.08f * out, -32f * out, 22f * out, 30f * out);
        // убирание; просадку из-за перезарядки атаки оставляем слабой
        float down = pending ? equipRaw : equipRaw * 0.15f * h.draw;
        p.add(0.06f * down, -0.60f * down, 0.05f * down, -28f * down, 10f * down, 22f * down);
        p.add(h.attack, 1f);
        if (active) p.add(-0.03f * use, 0.03f * use, 0, 0, 0, 0)
                     .add(-0.10f * block, 0.06f * block, -0.06f * block, 4f * block, 6f * block, -5f * block);
        if (main) {
            inspectLength = knife ? 4.6f : 3.2f;
            if (inspectTime >= 0f) h.inspectAt = inspectTime; // при отмене поза гаснет с того же места
            if (inspect > 0.001f) p.add((knife ? KNIFE_INSPECT : INSPECT).sample(h.inspectAt), inspect);
        }
        if (knife) {
            if (h.draw < 1f) h.spin = -720f * (1f - smooth(h.draw));
            else if (main && inspectTime >= 0f) h.spin = 720f * smooth((inspectTime - 1.6f) / 1.3f);
            else h.spin = blend(h.spin, 360f * Math.round(h.spin / 360f), 18, dt);
        } else h.spin = 0f;

        p.x *= mirror; p.ry *= mirror; p.rz *= mirror;
        // инерция одинакова для обеих рук и не отражается
        return p.add(base, 1f);
    }
}
