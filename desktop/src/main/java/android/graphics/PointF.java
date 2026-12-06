package android.graphics;

/** Desktop stand-in for android.graphics.PointF. */
public final class PointF {
    public float x, y;
    public PointF() {}
    public PointF(float x, float y) { this.x = x; this.y = y; }
    public PointF(PointF p) { x = p.x; y = p.y; }
    public PointF(Point p) { x = p.x; y = p.y; }
    public void set(float x, float y) { this.x = x; this.y = y; }
    public void set(PointF p) { x = p.x; y = p.y; }
    public void offset(float dx, float dy) { x += dx; y += dy; }
    public void negate() { x = -x; y = -y; }
    public float length() { return (float) Math.hypot(x, y); }
    public static float length(float x, float y) { return (float) Math.hypot(x, y); }
    public boolean equals(float x, float y) { return this.x == x && this.y == y; }
    @Override public boolean equals(Object o) { return o instanceof PointF && ((PointF) o).x == x && ((PointF) o).y == y; }
    @Override public int hashCode() { return 31 * Float.hashCode(x) + Float.hashCode(y); }
    @Override public String toString() { return "PointF(" + x + ", " + y + ")"; }
}
