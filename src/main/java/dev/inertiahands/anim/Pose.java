package dev.inertiahands.anim;

/** Смещение (в блоках) и поворот (в градусах) руки в пространстве камеры. */
public final class Pose {
    public float x, y, z, rx, ry, rz;

    public Pose add(float x, float y, float z, float rx, float ry, float rz) {
        this.x += x; this.y += y; this.z += z; this.rx += rx; this.ry += ry; this.rz += rz;
        return this;
    }

    public Pose add(Pose p, float w) {
        return add(p.x * w, p.y * w, p.z * w, p.rx * w, p.ry * w, p.rz * w);
    }

    /** Плавно приближает позу к цели. */
    public void approach(Pose t, float k) {
        x += (t.x - x) * k; y += (t.y - y) * k; z += (t.z - z) * k;
        rx += (t.rx - rx) * k; ry += (t.ry - ry) * k; rz += (t.rz - rz) * k;
    }
}
