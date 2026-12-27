package dev.inertiahands.anim;

/** Ключевые кадры {t, x, y, z, rx, ry, rz} со сплайном Катмулла-Рома. */
final class Track {
    private final float[][] k;

    Track(float[]... keys) { k = keys; }

    Pose sample(float t) {
        t = Math.max(k[0][0], Math.min(t, k[k.length - 1][0]));
        int i = 0;
        while (i < k.length - 2 && t > k[i + 1][0]) i++;
        float[] a = k[Math.max(i - 1, 0)], b = k[i], c = k[i + 1], d = k[Math.min(i + 2, k.length - 1)];
        float u = (t - b[0]) / (c[0] - b[0]), u2 = u * u, u3 = u2 * u;
        float[] r = new float[7];
        for (int n = 1; n < 7; n++) {
            float m1 = (c[n] - a[n]) * 0.5f, m2 = (d[n] - b[n]) * 0.5f;
            r[n] = (2 * u3 - 3 * u2 + 1) * b[n] + (u3 - 2 * u2 + u) * m1
                    + (-2 * u3 + 3 * u2) * c[n] + (u3 - u2) * m2;
        }
        return new Pose().add(r[1], r[2], r[3], r[4], r[5], r[6]);
    }
}
