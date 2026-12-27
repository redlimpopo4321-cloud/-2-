package dev.inertiahands.anim;

/** Затухающая пружина с фиксированным подшагом, чтобы не зависеть от FPS. */
final class Spring {
    private final float stiffness, damping;
    float value, velocity;

    Spring(float stiffness, float damping) { this.stiffness = stiffness; this.damping = damping; }

    float update(float target, float dt) {
        while (dt > 0f) {
            float h = Math.min(dt, 1f / 240f);
            velocity += ((target - value) * stiffness - velocity * damping) * h;
            value += velocity * h;
            dt -= h;
        }
        return value;
    }
}
