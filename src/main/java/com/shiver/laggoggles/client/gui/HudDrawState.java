package com.shiver.laggoggles.client.gui;

import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import java.nio.FloatBuffer;

/** Saves the small set of states touched by vanilla GUI rectangles and text. */
final class HudDrawState implements AutoCloseable {
    private static final FloatBuffer COLOR = BufferUtils.createFloatBuffer(16);

    private final OverlayRenderer.BlendState blend = new OverlayRenderer.BlendState();
    private final int activeTexture = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);
    // The Forge Post(ALL) GUI already has alpha testing enabled. The compatibility
    // layer owns GUI color and texturing on core profile; only use its Minecraft facade.
    private final int boundTexture;
    private final float red;
    private final float green;
    private final float blue;
    private final float alpha;

    HudDrawState() {
        COLOR.clear();
        GlStateManager.getFloat(GL11.GL_CURRENT_COLOR, COLOR);
        red = COLOR.get(0);
        green = COLOR.get(1);
        blue = COLOR.get(2);
        alpha = COLOR.get(3);
        GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
        boundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
    }

    @Override
    public void close() {
        GlStateManager.bindTexture(boundTexture);
        GlStateManager.setActiveTexture(activeTexture);
        GlStateManager.color(red, green, blue, alpha);
        blend.restore();
    }
}
