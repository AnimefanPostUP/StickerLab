package android.graphics;

import java.util.Arrays;

/**
 * Desktop stand-in for android.graphics.Matrix: a 3×3 matrix with Android's (SkMatrix's) semantics,
 * values row-major as in {@link #getValues}. "pre" multiplies on the right, "post" on the left.
 */
public class Matrix {
    public static final int MSCALE_X = 0, MSKEW_X = 1, MTRANS_X = 2, MSKEW_Y = 3, MSCALE_Y = 4, MTRANS_Y = 5,
            MPERSP_0 = 6, MPERSP_1 = 7, MPERSP_2 = 8;

    public enum ScaleToFit { FILL, START, CENTER, END }

    public static final Matrix IDENTITY_MATRIX = new Matrix();

    final float[] m = {1, 0, 0, 0, 1, 0, 0, 0, 1};

    public Matrix() {}
    public Matrix(Matrix src) { if (src != null) set(src); }

    // --- basics ---
    public boolean isIdentity() { return m[0] == 1 && m[1] == 0 && m[2] == 0 && m[3] == 0 && m[4] == 1 && m[5] == 0 && m[6] == 0 && m[7] == 0 && m[8] == 1; }
    public boolean isAffine() { return m[6] == 0 && m[7] == 0 && m[8] == 1; }
    public boolean rectStaysRect() {
        if (!isAffine()) return false;
        return (m[1] == 0 && m[3] == 0 && m[0] != 0 && m[4] != 0) || (m[0] == 0 && m[4] == 0 && m[1] != 0 && m[3] != 0);
    }
    public void set(Matrix src) { if (src == null) reset(); else System.arraycopy(src.m, 0, m, 0, 9); }
    public void reset() { m[0] = 1; m[1] = 0; m[2] = 0; m[3] = 0; m[4] = 1; m[5] = 0; m[6] = 0; m[7] = 0; m[8] = 1; }
    public void getValues(float[] values) { System.arraycopy(m, 0, values, 0, 9); }
    public void setValues(float[] values) { System.arraycopy(values, 0, m, 0, 9); }

    // --- set ---
    public void setTranslate(float dx, float dy) { reset(); m[2] = dx; m[5] = dy; }
    public void setScale(float sx, float sy) { reset(); m[0] = sx; m[4] = sy; }
    public void setScale(float sx, float sy, float px, float py) { setScale(sx, sy); m[2] = px - sx * px; m[5] = py - sy * py; }
    public void setRotate(float degrees) { setRotate(degrees, 0f, 0f); }
    public void setRotate(float degrees, float px, float py) {
        double r = Math.toRadians(degrees);
        setSinCos(snap((float) Math.sin(r)), snap((float) Math.cos(r)), px, py);
    }
    public void setSinCos(float sinValue, float cosValue) { setSinCos(sinValue, cosValue, 0f, 0f); }
    public void setSinCos(float sinValue, float cosValue, float px, float py) {
        reset();
        float oneMinusCos = 1 - cosValue;
        m[0] = cosValue; m[1] = -sinValue; m[2] = sinValue * py + oneMinusCos * px;
        m[3] = sinValue; m[4] = cosValue; m[5] = -sinValue * px + oneMinusCos * py;
    }
    public void setSkew(float kx, float ky) { reset(); m[1] = kx; m[3] = ky; }
    public void setSkew(float kx, float ky, float px, float py) { setSkew(kx, ky); m[2] = -kx * py; m[5] = -ky * px; }
    public boolean setConcat(Matrix a, Matrix b) { float[] r = mul(a.m, b.m); System.arraycopy(r, 0, m, 0, 9); return true; }

    // --- pre / post ---
    public boolean preTranslate(float dx, float dy) { Matrix t = new Matrix(); t.setTranslate(dx, dy); return preConcat(t); }
    public boolean preScale(float sx, float sy) { Matrix t = new Matrix(); t.setScale(sx, sy); return preConcat(t); }
    public boolean preScale(float sx, float sy, float px, float py) { Matrix t = new Matrix(); t.setScale(sx, sy, px, py); return preConcat(t); }
    public boolean preRotate(float degrees) { Matrix t = new Matrix(); t.setRotate(degrees); return preConcat(t); }
    public boolean preRotate(float degrees, float px, float py) { Matrix t = new Matrix(); t.setRotate(degrees, px, py); return preConcat(t); }
    public boolean preSkew(float kx, float ky) { Matrix t = new Matrix(); t.setSkew(kx, ky); return preConcat(t); }
    public boolean preSkew(float kx, float ky, float px, float py) { Matrix t = new Matrix(); t.setSkew(kx, ky, px, py); return preConcat(t); }
    public boolean preConcat(Matrix other) { float[] r = mul(m, other.m); System.arraycopy(r, 0, m, 0, 9); return true; }

    public boolean postTranslate(float dx, float dy) {
        if (isAffine()) { m[2] += dx; m[5] += dy; return true; }
        Matrix t = new Matrix(); t.setTranslate(dx, dy); return postConcat(t);
    }
    public boolean postScale(float sx, float sy) { Matrix t = new Matrix(); t.setScale(sx, sy); return postConcat(t); }
    public boolean postScale(float sx, float sy, float px, float py) { Matrix t = new Matrix(); t.setScale(sx, sy, px, py); return postConcat(t); }
    public boolean postRotate(float degrees) { Matrix t = new Matrix(); t.setRotate(degrees); return postConcat(t); }
    public boolean postRotate(float degrees, float px, float py) { Matrix t = new Matrix(); t.setRotate(degrees, px, py); return postConcat(t); }
    public boolean postSkew(float kx, float ky) { Matrix t = new Matrix(); t.setSkew(kx, ky); return postConcat(t); }
    public boolean postSkew(float kx, float ky, float px, float py) { Matrix t = new Matrix(); t.setSkew(kx, ky, px, py); return postConcat(t); }
    public boolean postConcat(Matrix other) { float[] r = mul(other.m, m); System.arraycopy(r, 0, m, 0, 9); return true; }

    // --- fitting ---
    public boolean setRectToRect(RectF src, RectF dst, ScaleToFit stf) {
        if (src.isEmpty()) { reset(); return false; }
        if (dst.isEmpty()) { setScale(0, 0); return true; }
        float sx = dst.width() / src.width(), sy = dst.height() / src.height();
        boolean xLarger = false;
        if (stf != ScaleToFit.FILL) { if (sx > sy) { xLarger = true; sx = sy; } else sy = sx; }
        float tx = dst.left - src.left * sx, ty = dst.top - src.top * sy;
        if (stf == ScaleToFit.CENTER || stf == ScaleToFit.END) {
            float diff = xLarger ? dst.width() - src.width() * sy : dst.height() - src.height() * sy;
            if (stf == ScaleToFit.CENTER) diff *= 0.5f;
            if (xLarger) tx += diff; else ty += diff;
        }
        reset(); m[0] = sx; m[4] = sy; m[2] = tx; m[5] = ty;
        return true;
    }

    public boolean setPolyToPoly(float[] src, int srcIndex, float[] dst, int dstIndex, int pointCount) {
        if (pointCount < 0 || pointCount > 4) throw new IllegalArgumentException("pointCount");
        double[] s = new double[8], d = new double[8];
        for (int i = 0; i < pointCount * 2; i++) { s[i] = src[srcIndex + i]; d[i] = dst[dstIndex + i]; }
        switch (pointCount) {
            case 0: reset(); return true;
            case 1: setTranslate((float) (d[0] - s[0]), (float) (d[1] - s[1])); return true;
            case 2: {
                double vx = s[2] - s[0], vy = s[3] - s[1], wx = d[2] - d[0], wy = d[3] - d[1];
                double l = vx * vx + vy * vy;
                if (l == 0) return false;
                double a = (wx * vx + wy * vy) / l, b = (wy * vx - wx * vy) / l;
                reset();
                m[0] = (float) a; m[1] = (float) -b; m[3] = (float) b; m[4] = (float) a;
                m[2] = (float) (d[0] - (a * s[0] - b * s[1]));
                m[5] = (float) (d[1] - (b * s[0] + a * s[1]));
                return true;
            }
            case 3: {
                // x' = a x + b y + c ; y' = d x + e y + f
                double[][] A = new double[3][];
                for (int i = 0; i < 3; i++) A[i] = new double[]{s[2 * i], s[2 * i + 1], 1};
                double[] rx = solve(A, new double[]{d[0], d[2], d[4]});
                double[] ry = solve(A, new double[]{d[1], d[3], d[5]});
                if (rx == null || ry == null) return false;
                reset();
                m[0] = (float) rx[0]; m[1] = (float) rx[1]; m[2] = (float) rx[2];
                m[3] = (float) ry[0]; m[4] = (float) ry[1]; m[5] = (float) ry[2];
                return true;
            }
            default: {
                double[][] A = new double[8][];
                double[] B = new double[8];
                for (int i = 0; i < 4; i++) {
                    double x = s[2 * i], y = s[2 * i + 1], u = d[2 * i], v = d[2 * i + 1];
                    A[2 * i] = new double[]{x, y, 1, 0, 0, 0, -u * x, -u * y};
                    B[2 * i] = u;
                    A[2 * i + 1] = new double[]{0, 0, 0, x, y, 1, -v * x, -v * y};
                    B[2 * i + 1] = v;
                }
                double[] h = solve(A, B);
                if (h == null) return false;
                for (int i = 0; i < 8; i++) m[i] = (float) h[i];
                m[8] = 1;
                return true;
            }
        }
    }

    /** Gaussian elimination with partial pivoting; null = singular. */
    private static double[] solve(double[][] a, double[] b) {
        int n = b.length;
        double[][] A = new double[n][];
        for (int i = 0; i < n; i++) A[i] = Arrays.copyOf(a[i], n);
        double[] B = Arrays.copyOf(b, n);
        for (int c = 0; c < n; c++) {
            int p = c;
            for (int r = c + 1; r < n; r++) if (Math.abs(A[r][c]) > Math.abs(A[p][c])) p = r;
            if (Math.abs(A[p][c]) < 1e-12) return null;
            double[] t = A[c]; A[c] = A[p]; A[p] = t;
            double tb = B[c]; B[c] = B[p]; B[p] = tb;
            for (int r = c + 1; r < n; r++) {
                double f = A[r][c] / A[c][c];
                for (int k = c; k < n; k++) A[r][k] -= f * A[c][k];
                B[r] -= f * B[c];
            }
        }
        double[] x = new double[n];
        for (int r = n - 1; r >= 0; r--) {
            double v = B[r];
            for (int k = r + 1; k < n; k++) v -= A[r][k] * x[k];
            x[r] = v / A[r][r];
        }
        return x;
    }

    // --- inverse ---
    public boolean invert(Matrix inverse) {
        double a = m[0], b = m[1], c = m[2], d = m[3], e = m[4], f = m[5], g = m[6], h = m[7], i = m[8];
        double A = e * i - f * h, B = -(d * i - f * g), C = d * h - e * g;
        double det = a * A + b * B + c * C;
        if (det == 0 || Double.isNaN(det) || Math.abs(det) < 1e-30) return false;
        double inv = 1.0 / det;
        if (inverse != null) {
            float[] r = inverse.m;
            r[0] = (float) (A * inv); r[1] = (float) (-(b * i - c * h) * inv); r[2] = (float) ((b * f - c * e) * inv);
            r[3] = (float) (B * inv); r[4] = (float) ((a * i - c * g) * inv); r[5] = (float) (-(a * f - c * d) * inv);
            r[6] = (float) (C * inv); r[7] = (float) (-(a * h - b * g) * inv); r[8] = (float) ((a * e - b * d) * inv);
        }
        return true;
    }

    // --- mapping ---
    public void mapPoints(float[] dst, int dstIndex, float[] src, int srcIndex, int pointCount) {
        boolean affine = isAffine();
        for (int k = 0; k < pointCount; k++) {
            float x = src[srcIndex + 2 * k], y = src[srcIndex + 2 * k + 1];
            float nx = m[0] * x + m[1] * y + m[2];
            float ny = m[3] * x + m[4] * y + m[5];
            if (!affine) {
                float w = m[6] * x + m[7] * y + m[8];
                if (w != 0) { w = 1 / w; nx *= w; ny *= w; }
            }
            dst[dstIndex + 2 * k] = nx; dst[dstIndex + 2 * k + 1] = ny;
        }
    }
    public void mapPoints(float[] dst, float[] src) { mapPoints(dst, 0, src, 0, src.length >> 1); }
    public void mapPoints(float[] pts) { mapPoints(pts, 0, pts, 0, pts.length >> 1); }

    public void mapVectors(float[] dst, int dstIndex, float[] src, int srcIndex, int vectorCount) {
        for (int k = 0; k < vectorCount; k++) {
            float x = src[srcIndex + 2 * k], y = src[srcIndex + 2 * k + 1];
            dst[dstIndex + 2 * k] = m[0] * x + m[1] * y;
            dst[dstIndex + 2 * k + 1] = m[3] * x + m[4] * y;
        }
    }
    public void mapVectors(float[] dst, float[] src) { mapVectors(dst, 0, src, 0, src.length >> 1); }
    public void mapVectors(float[] vecs) { mapVectors(vecs, 0, vecs, 0, vecs.length >> 1); }

    public boolean mapRect(RectF dst, RectF src) {
        float[] p = {src.left, src.top, src.right, src.top, src.right, src.bottom, src.left, src.bottom};
        mapPoints(p);
        float l = Math.min(Math.min(p[0], p[2]), Math.min(p[4], p[6]));
        float r = Math.max(Math.max(p[0], p[2]), Math.max(p[4], p[6]));
        float t = Math.min(Math.min(p[1], p[3]), Math.min(p[5], p[7]));
        float b = Math.max(Math.max(p[1], p[3]), Math.max(p[5], p[7]));
        dst.set(l, t, r, b);
        return rectStaysRect();
    }
    public boolean mapRect(RectF rect) { return mapRect(rect, rect); }

    public float mapRadius(float radius) {
        float[] v = {radius, 0, 0, radius};
        mapVectors(v);
        double d0 = Math.hypot(v[0], v[1]), d1 = Math.hypot(v[2], v[3]);
        return (float) Math.sqrt(d0 * d1);
    }

    // --- helpers ---
    static float[] mul(float[] a, float[] b) {
        float[] r = new float[9];
        for (int i = 0; i < 3; i++)
            for (int j = 0; j < 3; j++)
                r[3 * i + j] = a[3 * i] * b[j] + a[3 * i + 1] * b[3 + j] + a[3 * i + 2] * b[6 + j];
        return r;
    }

    private static float snap(float v) { return Math.abs(v) <= 1f / 4096f ? 0f : v; }

    /** The values (row-major), for Skia. */
    public float[] values() { return m.clone(); }

    @Override public boolean equals(Object o) { return o instanceof Matrix && Arrays.equals(m, ((Matrix) o).m); }
    @Override public int hashCode() { return Arrays.hashCode(m); }
    @Override public String toString() { return "Matrix" + Arrays.toString(m); }
    public String toShortString() { return Arrays.toString(m); }
}
