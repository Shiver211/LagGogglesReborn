package com.shiver.laggoggles.client.gui;

import com.shiver.laggoggles.LagGoggles;

import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;

/** Draws one set of world vertices through the custom shader or Minecraft's tessellator. */
final class OverlayRenderer {
    private static final int STRIDE = 7 * Float.BYTES;
    private static final String VERTEX = "#version 130\n"
            + "in vec3 position; in vec4 color; uniform vec4 camera0, camera1, camera2, camera3; out vec4 tint;\n"
            + "void main() {"
            + " gl_Position = mat4(camera0, camera1, camera2, camera3) * vec4(position, 1.0); tint = color; }";
    private static final String FRAGMENT = "#version 130\n"
            + "in vec4 tint; out vec4 fragment;\n"
            + "void main() { fragment = tint; }";

    private final FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
    private final float[] modelView = new float[16];
    private final float[] projection = new float[16];
    private final float[] camera = new float[16];
    final Vertices triangles = new Vertices();
    final Vertices lines = new Vertices();
    private final int[] cameraUniforms = new int[4];

    private int program;
    private int vao;
    private int vbo;
    private boolean cameraReady;
    private boolean matrixFailureLogged;
    private boolean shaderUnavailable;
    private boolean tessellatorUnavailable;
    private Tessellator tessellator;

    void beginFrame() {
        triangles.data.clear();
        lines.data.clear();
        cameraReady = false;
        try {
            // Actinium redirects this facade to its software matrix stack.
            readMatrix(GL11.GL_MODELVIEW_MATRIX, modelView);
            readMatrix(GL11.GL_PROJECTION_MATRIX, projection);
            for (int col = 0; col < 4; col++) {
                for (int row = 0; row < 4; row++) {
                    camera[col * 4 + row] = projection[row] * modelView[col * 4]
                            + projection[4 + row] * modelView[col * 4 + 1]
                            + projection[8 + row] * modelView[col * 4 + 2]
                            + projection[12 + row] * modelView[col * 4 + 3];
                }
            }
            cameraReady = true;
        } catch (RuntimeException | LinkageError error) {
            if (!matrixFailureLogged) {
                matrixFailureLogged = true;
                LagGoggles.LOGGER.warn(
                        "Cannot read the heat overlay camera matrices; using Minecraft geometry without projected labels",
                        error);
            }
        }
    }

    private void readMatrix(int name, float[] dest) {
        matrix.clear();
        // A failed native query can leave the output untouched instead of throwing.
        for (int i = 0; i < 16; i++) {
            matrix.put(i, Float.NaN);
        }
        GlStateManager.getFloat(name, matrix);
        boolean nonzero = false;
        for (int i = 0; i < dest.length; i++) {
            dest[i] = matrix.get(i);
            if (!Float.isFinite(dest[i])) {
                throw new IllegalStateException("Camera matrix unavailable: " + name);
            }
            nonzero |= dest[i] != 0;
        }
        if (!nonzero) {
            throw new IllegalStateException("Empty camera matrix: " + name);
        }
    }

    boolean hasGeometryPath() {
        return !tessellatorUnavailable || (cameraReady && !shaderUnavailable);
    }

    boolean project(double x, double y, double z, float[] screen) {
        if (!cameraReady) {
            return false;
        }
        double w = component(3, x, y, z);
        if (w <= 0) {
            return false;
        }
        double depth = component(2, x, y, z);
        if (depth < -w || depth > w) {
            return false;
        }
        double nx = component(0, x, y, z) / w;
        double ny = component(1, x, y, z) / w;
        if (Math.abs(nx) > 1 || Math.abs(ny) > 1) {
            return false;
        }
        screen[0] = (float) ((nx + 1) * 0.5);
        screen[1] = (float) ((1 - ny) * 0.5);
        return true;
    }

    private double component(int row, double x, double y, double z) {
        return camera[row] * x + camera[row + 4] * y + camera[row + 8] * z + camera[row + 12];
    }

    void draw() {
        if (triangles.data.position() == 0 && lines.data.position() == 0) {
            return;
        }
        if (cameraReady && !shaderUnavailable) {
            try {
                if (program == 0 && !supportsShaderPath()) {
                    shaderUnavailable = true;
                } else {
                    drawShader();
                    return;
                }
            } catch (RuntimeException | LinkageError error) {
                shaderUnavailable = true;
                LagGoggles.LOGGER.warn("Heat overlay shader path failed; using Minecraft's tessellator", error);
            }
        }
        if (!tessellatorUnavailable) {
            try {
                drawTessellator();
            } catch (RuntimeException | LinkageError error) {
                tessellatorUnavailable = true;
                tessellator = null;
                LagGoggles.LOGGER.warn("Minecraft's heat overlay geometry path failed", error);
            }
        }
    }

    private static boolean supportsShaderPath() {
        String version = GL11.glGetString(GL11.GL_VERSION);
        return version != null && !version.isEmpty() && version.charAt(0) >= '3' && version.charAt(0) <= '9';
    }

    private void drawShader() {
        int oldProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        int oldVao = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
        int oldVbo = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        try (WorldDrawState state = new WorldDrawState()) {
            try {
                if (program == 0) {
                    initialize();
                }
                state.apply();
                GL20.glUseProgram(program);
                GL30.glBindVertexArray(vao);
                GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
                for (int i = 0; i < cameraUniforms.length; i++) {
                    int column = i * 4;
                    GL20.glUniform4f(
                            cameraUniforms[i],
                            camera[column],
                            camera[column + 1],
                            camera[column + 2],
                            camera[column + 3]);
                }
                triangles.drawShader(GL11.GL_TRIANGLES);
                lines.drawShader(GL11.GL_LINES);
            } finally {
                try {
                    GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, oldVbo);
                    GL30.glBindVertexArray(oldVao);
                } finally {
                    GL20.glUseProgram(oldProgram);
                }
            }
        }
    }

    private void drawTessellator() {
        // Own the buffer so an interrupted fallback draw cannot strand Minecraft's shared buffer.
        if (tessellator == null) {
            tessellator = new Tessellator(4096);
        }
        try (WorldDrawState state = new WorldDrawState();
                TessellatorState vanilla = new TessellatorState(matrix)) {
            state.apply();
            vanilla.apply();
            // Positions are already camera-relative. Minecraft applies the original world matrices.
            triangles.drawTessellator(GL11.GL_TRIANGLES, tessellator);
            lines.drawTessellator(GL11.GL_LINES, tessellator);
        }
    }

    private void initialize() {
        int vertex = shader(GL20.GL_VERTEX_SHADER, VERTEX);
        int fragment = 0;
        int linked = 0;
        try {
            fragment = shader(GL20.GL_FRAGMENT_SHADER, FRAGMENT);
            linked = GL20.glCreateProgram();
            GL20.glAttachShader(linked, vertex);
            GL20.glAttachShader(linked, fragment);
            GL20.glBindAttribLocation(linked, 0, "position");
            GL20.glBindAttribLocation(linked, 1, "color");
            GL20.glLinkProgram(linked);
            if (GL20.glGetProgrami(linked, GL20.GL_LINK_STATUS) == GL11.GL_FALSE) {
                throw new IllegalStateException(GL20.glGetProgramInfoLog(linked, 4096));
            }
            for (int i = 0; i < cameraUniforms.length; i++) {
                cameraUniforms[i] = GL20.glGetUniformLocation(linked, "camera" + i);
            }
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            if (vao == 0 || vbo == 0) {
                throw new IllegalStateException("Could not allocate heat overlay vertex buffers");
            }
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            if (GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING) != vao
                    || GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING) != vbo) {
                throw new IllegalStateException("Could not bind heat overlay vertex buffers");
            }
            GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, STRIDE, 0L);
            GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, STRIDE, 3L * Float.BYTES);
            GL20.glEnableVertexAttribArray(0);
            GL20.glEnableVertexAttribArray(1);
            program = linked;
        } finally {
            if (program == 0) {
                if (linked != 0) {
                    GL20.glDeleteProgram(linked);
                }
                if (vbo != 0) {
                    GL15.glDeleteBuffers(vbo);
                }
                if (vao != 0) {
                    GL30.glDeleteVertexArrays(vao);
                }
            }
            GL20.glDeleteShader(vertex);
            if (fragment != 0) {
                GL20.glDeleteShader(fragment);
            }
        }
    }

    private static int shader(int type, String source) {
        int id = GL20.glCreateShader(type);
        GL20.glShaderSource(id, source);
        GL20.glCompileShader(id);
        if (GL20.glGetShaderi(id, GL20.GL_COMPILE_STATUS) == GL11.GL_FALSE) {
            String error = GL20.glGetShaderInfoLog(id, 4096);
            GL20.glDeleteShader(id);
            throw new IllegalStateException(error);
        }
        return id;
    }

    private static final class WorldDrawState implements AutoCloseable {
        private final BlendState blend = new BlendState();
        private final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
        private final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);

        void apply() {
            GlStateManager.enableBlend();
            GlStateManager.disableDepth();
            GlStateManager.disableCull();
            GL20.glBlendEquationSeparate(GL14.GL_FUNC_ADD, GL14.GL_FUNC_ADD);
            GlStateManager.tryBlendFuncSeparate(
                    GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        }

        @Override
        public void close() {
            if (depth) {
                GlStateManager.enableDepth();
            } else {
                GlStateManager.disableDepth();
            }
            if (cull) {
                GlStateManager.enableCull();
            } else {
                GlStateManager.disableCull();
            }
            blend.restore();
        }
    }

    private static final class TessellatorState implements AutoCloseable {
        private final boolean lighting = GL11.glIsEnabled(GL11.GL_LIGHTING);
        private final boolean fog = GL11.glIsEnabled(GL11.GL_FOG);
        private final boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
        private final int program = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        private final int vbo = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
        private final int textureUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
        private final boolean baseTexture;
        private final boolean lightmapTexture;
        private final float red;
        private final float green;
        private final float blue;
        private final float alpha;

        TessellatorState(FloatBuffer color) {
            color.clear();
            for (int i = 0; i < 4; i++) {
                color.put(i, Float.NaN);
            }
            GL11.glGetFloat(GL11.GL_CURRENT_COLOR, color);
            red = color.get(0);
            green = color.get(1);
            blue = color.get(2);
            alpha = color.get(3);
            if (!Float.isFinite(red) || !Float.isFinite(green) || !Float.isFinite(blue) || !Float.isFinite(alpha)) {
                throw new IllegalStateException("Could not save Minecraft's current vertex color");
            }
            try {
                GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
                baseTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
                GlStateManager.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                lightmapTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
            } finally {
                GlStateManager.setActiveTexture(textureUnit);
            }
        }

        void apply() {
            // Minecraft's uploader (or the core-profile mod's adapter) owns client vertex state.
            if (program != 0) {
                OpenGlHelper.glUseProgram(0);
            }
            if (vbo != 0) {
                OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
            }
            GlStateManager.disableLighting();
            GlStateManager.disableFog();
            GlStateManager.disableAlpha();
            setTexture(OpenGlHelper.lightmapTexUnit, false);
            setTexture(OpenGlHelper.defaultTexUnit, false);
        }

        @Override
        public void close() {
            setTexture(OpenGlHelper.lightmapTexUnit, lightmapTexture);
            setTexture(OpenGlHelper.defaultTexUnit, baseTexture);
            GlStateManager.setActiveTexture(textureUnit);
            GlStateManager.resetColor();
            GlStateManager.color(red, green, blue, alpha);
            if (alphaTest) {
                GlStateManager.enableAlpha();
            } else {
                GlStateManager.disableAlpha();
            }
            if (lighting) {
                GlStateManager.enableLighting();
            } else {
                GlStateManager.disableLighting();
            }
            if (fog) {
                GlStateManager.enableFog();
            } else {
                GlStateManager.disableFog();
            }
            OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
            OpenGlHelper.glUseProgram(program);
        }

        private static void setTexture(int unit, boolean enabled) {
            GlStateManager.setActiveTexture(unit);
            if (enabled) {
                GlStateManager.enableTexture2D();
            } else {
                GlStateManager.disableTexture2D();
            }
        }
    }

    static final class BlendState {
        private final boolean enabled = GL11.glIsEnabled(GL11.GL_BLEND);
        private final int src = GL11.glGetInteger(GL14.GL_BLEND_SRC_RGB);
        private final int dst = GL11.glGetInteger(GL14.GL_BLEND_DST_RGB);
        private final int srcAlpha = GL11.glGetInteger(GL14.GL_BLEND_SRC_ALPHA);
        private final int dstAlpha = GL11.glGetInteger(GL14.GL_BLEND_DST_ALPHA);
        private final int equation = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        private final int equationAlpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);

        void restore() {
            GL20.glBlendEquationSeparate(equation, equationAlpha);
            GlStateManager.tryBlendFuncSeparate(src, dst, srcAlpha, dstAlpha);
            if (enabled) {
                GlStateManager.enableBlend();
            } else {
                GlStateManager.disableBlend();
            }
        }
    }

    static final class Vertices {
        private FloatBuffer data = BufferUtils.createFloatBuffer(1024);

        void point(double x, double y, double z, int rgb, float alpha) {
            if (data.remaining() < 7) {
                FloatBuffer expanded = BufferUtils.createFloatBuffer(data.capacity() * 2);
                data.flip();
                expanded.put(data);
                data = expanded;
            }
            data.put((float) x)
                    .put((float) y)
                    .put((float) z)
                    .put((rgb >> 16 & 255) / 255f)
                    .put((rgb >> 8 & 255) / 255f)
                    .put((rgb & 255) / 255f)
                    .put(alpha);
        }

        void quad(double ax, double ay, double az, double bx, double by, double bz,
                double cx, double cy, double cz, double dx, double dy, double dz, int rgb, float alpha) {
            point(ax, ay, az, rgb, alpha);
            point(bx, by, bz, rgb, alpha);
            point(cx, cy, cz, rgb, alpha);
            point(ax, ay, az, rgb, alpha);
            point(cx, cy, cz, rgb, alpha);
            point(dx, dy, dz, rgb, alpha);
        }

        void box(double x, double y, double z, int rgb, float alpha) {
            double u = x + 1;
            double v = y + 1;
            double w = z + 1;
            quad(x, y, z, u, y, z, u, v, z, x, v, z, rgb, alpha);
            quad(x, y, w, u, y, w, u, v, w, x, v, w, rgb, alpha);
            quad(x, y, z, x, y, w, x, v, w, x, v, z, rgb, alpha);
            quad(u, y, z, u, y, w, u, v, w, u, v, z, rgb, alpha);
            quad(x, y, z, u, y, z, u, y, w, x, y, w, rgb, alpha);
            quad(x, v, z, u, v, z, u, v, w, x, v, w, rgb, alpha);
        }

        private void drawShader(int mode) {
            int count = data.position() / 7;
            if (count == 0) {
                return;
            }
            // Keep the written range intact if the tessellator needs to replay it in this frame.
            FloatBuffer upload = data.duplicate();
            upload.flip();
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, upload, GL15.GL_STREAM_DRAW);
            GL11.glDrawArrays(mode, 0, count);
        }

        private void drawTessellator(int mode, Tessellator tessellator) {
            int end = data.position();
            if (end == 0) {
                return;
            }
            BufferBuilder buffer = tessellator.getBuffer();
            buffer.begin(mode, DefaultVertexFormats.POSITION_COLOR);
            for (int i = 0; i < end; i += 7) {
                buffer.pos(data.get(i), data.get(i + 1), data.get(i + 2))
                        .color(data.get(i + 3), data.get(i + 4), data.get(i + 5), data.get(i + 6))
                        .endVertex();
            }
            tessellator.draw();
        }
    }
}
