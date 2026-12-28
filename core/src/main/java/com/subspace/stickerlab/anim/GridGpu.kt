package com.subspace.stickerlab.anim

import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES31
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * [GridRun.record] on the graphics chip: a compute shader, one group of [GROUP] threads that share the points and go many
 * steps per call. On a thread and context of its own. Null = not possible here (then the processor does it).
 */
object GridGpu {
    private const val GROUP = 128
    /** Steps per call: the chip has to draw in between. */
    private const val AT_ONCE = 96

    @Volatile private var broken = false
    /** Why it does not work here. */
    @Volatile var why: String? = null
        private set
    val available: Boolean get() = !broken && GpuFx.available
    private var program = 0
    private val thread by lazy { Executors.newSingleThreadExecutor { r -> Thread(r, "grid physics").apply { isDaemon = true } } }

    // (one at a time: its turn on the thread does not count as its own time)
    @Synchronized
    fun record(m: GridModel, drive: FloatArray): FloatArray? {
        if (!available) return null
        return try {
            val job = thread.submit<FloatArray> { run(m, drive) }
            job.get(4, TimeUnit.SECONDS).takeIf { r -> r.all { it.isFinite() } } ?: throw IllegalStateException("not a number")
        } catch (t: Throwable) {
            broken = true
            why = (t.cause ?: t).let { "${it.javaClass.simpleName}: ${it.message}" }.take(200)
            Log.w("StickerLab", "grid physics on the graphics chip failed, using the processor", t)
            null
        }
    }

    private fun start() {
        val d = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val v = IntArray(2)
        check(EGL14.eglInitialize(d, v, 0, v, 1)) { "no display" }
        val found = arrayOfNulls<EGLConfig>(1); val count = IntArray(1)
        // (0x40 = OpenGL ES 3)
        EGL14.eglChooseConfig(d, intArrayOf(EGL14.EGL_RENDERABLE_TYPE, 0x40, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT, EGL14.EGL_NONE), 0, found, 0, 1, count, 0)
        check(count[0] > 0) { "no config" }
        val c = EGL14.eglCreateContext(d, found[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 3, EGL14.EGL_NONE), 0)
        val s = EGL14.eglCreatePbufferSurface(d, found[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(d, s, s, c)) { "no context" }
        val sh = GLES31.glCreateShader(GLES31.GL_COMPUTE_SHADER)
        GLES31.glShaderSource(sh, SHADER); GLES31.glCompileShader(sh)
        val ok = IntArray(1)
        GLES31.glGetShaderiv(sh, GLES31.GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { "shader: " + GLES31.glGetShaderInfoLog(sh) }
        val p = GLES31.glCreateProgram()
        GLES31.glAttachShader(p, sh); GLES31.glLinkProgram(p)
        GLES31.glGetProgramiv(p, GLES31.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { "program: " + GLES31.glGetProgramInfoLog(p) }
        GLES31.glDeleteShader(sh)
        program = p
    }

    /** Numbers of what the shader works in: twice the points (place, speed, turn), where they were, the bones, the threads' sums. */
    fun room(m: GridModel) = m.n * 14 + m.nb * 10 + GROUP * m.nb * 3

    private fun run(m: GridModel, drive: FloatArray): FloatArray {
        if (program == 0) start()
        val size = 2 * Jiggle.N * GridRun.row(m)
        val ids = IntArray(4)
        GLES31.glGenBuffers(4, ids, 0)
        try {
            fun fill(i: Int, vararg v: FloatArray, n: Int = v.sumOf { it.size }) {
                val b = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder())
                b.asFloatBuffer().let { f -> v.forEach(f::put) }
                GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, ids[i])
                GLES31.glBufferData(GLES31.GL_SHADER_STORAGE_BUFFER, n * 4, b, GLES31.GL_DYNAMIC_COPY)
                GLES31.glBindBufferBase(GLES31.GL_SHADER_STORAGE_BUFFER, i, ids[i])
            }
            fill(0, m.pts); fill(1, n = room(m)); fill(2, m.bones, drive); fill(3, n = size)
            GLES31.glUseProgram(program)
            fun set(name: String, v: Int) = GLES31.glUniform1i(GLES31.glGetUniformLocation(program, name), v)
            set("nx", m.nx); set("ny", m.ny); set("nb", m.nb); set("steps", m.steps); set("per", m.steps / Jiggle.N)
            GLES31.glBindBuffer(GLES31.GL_SHADER_STORAGE_BUFFER, ids[3])
            val half = size / 2; val tail = GridRun.TAIL * GridRun.row(m)
            /** [n] numbers of the kept ones from [at] on. */
            fun read(at: Int, n: Int): FloatArray {
                val got = GLES31.glMapBufferRange(GLES31.GL_SHADER_STORAGE_BUFFER, at * 4, n * 4, GLES31.GL_MAP_READ_BIT) as? ByteBuffer ?: error("nothing to read")
                return FloatArray(n).also { got.order(ByteOrder.nativeOrder()).asFloatBuffer().get(it); GLES31.glUnmapBuffer(GLES31.GL_SHADER_STORAGE_BUFFER) }
            }
            // the loops go into the two halves by turns, until two in a row end the same
            var loop = 0; var before = FloatArray(0); var same = false
            while (true) {
                for (g in 0 until m.steps step AT_ONCE) {
                    set("first", loop * m.steps + g); set("count", minOf(AT_ONCE, m.steps - g))
                    GLES31.glDispatchCompute(1, 1, 1)
                    GLES31.glMemoryBarrier(GLES31.GL_SHADER_STORAGE_BARRIER_BIT)
                    GLES31.glFlush()
                }
                GLES31.glMemoryBarrier(GLES31.GL_BUFFER_UPDATE_BARRIER_BIT)
                if (loop == GridRun.LOOPS - 1) break
                val end = read((loop % 2 + 1) * half - tail, tail)
                if (loop > 0 && GridRun.settled(m, before, end)) { same = true; break }
                before = end; loop++
            }
            GridRun.loops = loop + 1
            val out = if (same) read(loop % 2 * half, half).let { it + it } else read(0, size).let { if (loop % 2 == 1) it else it.copyOfRange(half, size) + it.copyOfRange(0, half) }
            GLES31.glGetError().let { check(it == GLES31.GL_NO_ERROR) { "error $it" } }
            return out
        } finally {
            GLES31.glDeleteBuffers(4, ids, 0)
        }
    }

    /** [GridRun.step] and [GridRun.record], line by line. */
    val SHADER = """#version 310 es
precision highp float; precision highp int;
layout(local_size_x = $GROUP) in;
layout(std430, binding = 0) readonly buffer Points { float a[]; };
layout(std430, binding = 1) coherent buffer State { float s[]; };
layout(std430, binding = 2) readonly buffer Bones { float b[]; };
layout(std430, binding = 3) writeonly buffer Kept { float o[]; };
uniform int nx; uniform int ny; uniform int nb; uniform int steps; uniform int per; uniform int first; uniform int count;
const int DX[16] = int[16](${GridModel.DX.joinToString()});
const int DY[16] = int[16](${GridModel.DY.joinToString()});
int n; int before; int pose; int turn; int sums;
void both() { memoryBarrierBuffer(); barrier(); }
vec2 put(int i, vec2 p) {
    vec2 t = p; int q = i * ${GridModel.POINT};
    for (int k = 0; k < 4; k++) {
        float w = a[q + 7 + k * 2];
        if (w <= 0.0) continue;
        int j = int(a[q + 6 + k * 2]); int g = pose + j * 8; int h = j * ${GridModel.BONE};
        vec2 r = p - vec2(b[h + 1], b[h + 2]);
        t += w * (vec2(s[g + 6] + s[g + 2] * r.x + s[g + 3] * r.y, s[g + 7] + s[g + 4] * r.x + s[g + 5] * r.y) - p);
    }
    return t;
}
void bones(int at) {
    for (int i = 0; i < nb; i++) {
        int q = i * ${GridModel.BONE}; int p = int(b[q]); int e = at + 6 + i * 3; int g = pose + i * 8;
        float f = s[turn + i]; float f2 = f * f;
        float fc = 1.0 - f2 / 2.0 * (1.0 - f2 / 12.0 * (1.0 - f2 / 30.0)); float fs = f * (1.0 - f2 / 6.0 * (1.0 - f2 / 20.0 * (1.0 - f2 / 42.0)));
        vec2 c = vec2(b[e] * fc - b[e + 1] * fs, b[e + 1] * fc + b[e] * fs);
        vec2 r = vec2(b[q + 1], b[q + 2]);
        if (p >= 0) {
            int u = pose + p * 8; vec2 d = r - vec2(b[p * ${GridModel.BONE} + 1], b[p * ${GridModel.BONE} + 2]);
            r = vec2(s[u + 6] + s[u + 2] * d.x + s[u + 3] * d.y, s[u + 7] + s[u + 4] * d.x + s[u + 5] * d.y);
            c = vec2(c.x * s[u] - c.y * s[u + 1], c.y * s[u] + c.x * s[u + 1]);
        }
        float l = b[e + 2]; vec2 d = vec2(b[q + 3], b[q + 4]);
        float xx = 1.0 + l * d.x * d.x; float xy = l * d.x * d.y; float yy = 1.0 + l * d.y * d.y;
        s[g] = c.x; s[g + 1] = c.y;
        s[g + 2] = c.x * xx - c.y * xy; s[g + 3] = c.x * xy - c.y * yy; s[g + 4] = c.y * xx + c.x * xy; s[g + 5] = c.y * xy + c.x * yy;
        s[g + 6] = r.x; s[g + 7] = r.y;
    }
}
void main() {
    n = nx * ny; before = n * 12; pose = n * 14; turn = pose + nb * 8; sums = turn + nb * 2;
    int me = int(gl_LocalInvocationID.x); int mine = sums + me * nb * 3;
    float dt = 1.0 / float(steps);
    for (int z = 0; z < count; z++) {
        int g = first + z; int at = nb * ${GridModel.BONE} + (g % steps) * (6 + nb * 3);
        int from = (g % 2) * n * 6; int to = n * 6 - from;
        int k0 = g % (steps * 2); bool keep = k0 % per == 0; int row = (k0 / per) * (n * 2 + nb);
        if (me == 0) {
            bones(at);
            if (keep) for (int i = 0; i < nb; i++) o[row + n * 2 + i] = s[turn + i];
        }
        both();
        if (g == 0) {
            for (int i = me; i < n; i += $GROUP) {
                vec2 t = put(i, vec2(a[i * ${GridModel.POINT}], a[i * ${GridModel.POINT} + 1]));
                int q = i * 6;
                s[q] = t.x; s[q + 1] = t.y; s[q + 2] = 0.0; s[q + 3] = 0.0; s[q + 4] = 1.0; s[q + 5] = 0.0;
                s[before + i * 2] = t.x; s[before + i * 2 + 1] = t.y;
            }
            both();
        }
        for (int i = 0; i < nb * 3; i++) s[mine + i] = 0.0;
        for (int i = me; i < n; i += $GROUP) {
            int q = i * ${GridModel.POINT}; int f = from + i * 6; int w = to + i * 6;
            vec2 p = vec2(a[q], a[q + 1]); vec2 t = put(i, p);
            vec2 x = vec2(s[f], s[f + 1]); vec2 v = vec2(s[f + 2], s[f + 3]); vec2 c = vec2(s[f + 4], s[f + 5]);
            vec2 d = x - t;
            if (keep) { o[row + i * 2] = d.x; o[row + i * 2 + 1] = d.y; }
            float h2 = a[q + 2];
            vec2 was = vec2(s[before + i * 2], s[before + i * 2 + 1]);
            vec2 e = vec2(a[q + 4], a[q + 5]) - vec2(b[at] * p.x + b[at + 1] * p.y + b[at + 2], b[at + 3] * p.x + b[at + 4] * p.y + b[at + 5]) - h2 * d - a[q + 3] * (v - (t - was) / dt);
            s[before + i * 2] = t.x; s[before + i * 2 + 1] = t.y;
            vec2 r = vec2(0.0); int cx = i % nx; int cy = i / nx;
            for (int k = 0; k < 16; k++) {
                float u = a[q + ${GridModel.LINKS} + k];
                if (u <= 0.0) continue;
                int j = (cy + DY[k]) * nx + cx + DX[k]; int m = from + j * 6;
                vec2 l = vec2(a[j * ${GridModel.POINT}], a[j * ${GridModel.POINT} + 1]) - p;
                vec2 y = vec2(s[m], s[m + 1]) - x;
                vec2 h = (c + vec2(s[m + 4], s[m + 5])) * 0.5;
                e += u * (y - vec2(h.x * l.x - h.y * l.y, h.y * l.x + h.x * l.y) + float(${GridModel.TIE_DAMP}) * (vec2(s[m + 2], s[m + 3]) - v));
                r += u * vec2(l.x * y.x + l.y * y.y, l.x * y.y - l.y * y.x);
            }
            float len = sqrt(r.x * r.x + r.y * r.y);
            c = len > 1e-9 ? r / len : vec2(1.0, 0.0);
            v += e * (dt / (1.0 + a[q + 3] * dt * 0.5)); x += v * dt;
            vec2 off = x - t; float far = sqrt(off.x * off.x + off.y * off.y);
            if (far > float(${GridModel.MOST})) { x = t + off * (float(${GridModel.MOST}) / far); v = vec2(0.0); }
            s[w] = x.x; s[w + 1] = x.y; s[w + 2] = v.x; s[w + 3] = v.y; s[w + 4] = c.x; s[w + 5] = c.y;
            for (int k = 0; k < 4; k++) {
                float u = a[q + 7 + k * 2] * h2;
                if (u <= 0.0) continue;
                int m = mine + int(a[q + 6 + k * 2]) * 3;
                s[m] += u * d.x; s[m + 1] += u * d.y; s[m + 2] += u * (t.x * d.y - t.y * d.x);
            }
        }
        both();
        for (int i = me; i < nb * 3; i += $GROUP) {
            float u = 0.0;
            for (int k = 0; k < $GROUP; k++) u += s[sums + k * nb * 3 + i];
            // (where the matrices were: they are done with, but for the roots)
            s[pose + (i / 3) * 8 + i % 3] = u;
        }
        both();
        if (me == 0) for (int i = nb - 1; i >= 0; i--) {
            int q = i * ${GridModel.BONE}; int m = pose + i * 8; int p = int(b[q]);
            if (p >= 0) for (int k = 0; k < 3; k++) s[pose + p * 8 + k] += s[m + k];
            if (b[q + 8] <= 0.0) continue;
            float torque = s[m + 2] - (s[m + 6] * s[m + 1] - s[m + 7] * s[m]);
            float f = s[turn + i]; float w = s[turn + nb + i];
            w += (b[q + 8] * torque / b[q + 5] - b[q + 6] * f - b[q + 7] * w) * dt; f += w * dt;
            if (abs(f) > 1.0) { f = clamp(f, -1.0, 1.0); w = 0.0; }
            s[turn + i] = f; s[turn + nb + i] = w;
        }
        both();
    }
}
"""
}
