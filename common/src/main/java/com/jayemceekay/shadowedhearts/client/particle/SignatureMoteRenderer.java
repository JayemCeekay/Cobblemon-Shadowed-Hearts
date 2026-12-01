package com.jayemceekay.shadowedhearts.client.particle;

import com.jayemceekay.shadowedhearts.client.ModShaders;
import com.jayemceekay.shadowedhearts.client.render.iris.IrisCompat;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.TextureAtlas;
import org.lwjgl.opengl.GL11;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/** Draws the engine's visible Signature motes once. The caller scopes render state and installs the world matrices. */
public final class SignatureMoteRenderer {
    private static final int MAX_QUEUED_MOTES = 16384;
    private static final Set<LuminousMoteParticle> MOTES = Collections.newSetFromMap(new IdentityHashMap<>());
    private static ClientLevel sourceLevel;

    private SignatureMoteRenderer() { }

    /** ParticleEngine retains tick, lifetime and culling ownership. */
    static boolean queue(LuminousMoteParticle mote) {
        var iris = IrisCompat.IRIS_HANDLER;
        if (ModShaders.LUMINOUS_MOTE_FABULOUS == null || (iris != null && iris.isShadowRenderActive())) return false;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return false;
        if (sourceLevel != level) {
            MOTES.clear();
            sourceLevel = level;
        }
        if (MOTES.size() >= MAX_QUEUED_MOTES) return MOTES.contains(mote);
        MOTES.add(mote);
        return true;
    }

    public static boolean hasQueued() {
        return !MOTES.isEmpty() && sourceLevel == Minecraft.getInstance().level;
    }

    public static void clear() {
        MOTES.clear();
        sourceLevel = null;
    }

    /** Uses the world depth attached to the output target. */
    public static void render(Camera camera, float partialTicks, boolean reversedDepth) {
        draw(camera, partialTicks, reversedDepth, 0, 0, 0);
    }

    /** Iris retains opaque world depth separately from its final color target. */
    public static void renderWithSceneDepth(Camera camera, float partialTicks, boolean reversedDepth,
                                            int sceneDepth, int width, int height) {
        if (sceneDepth <= 0 || width <= 0 || height <= 0) {
            clear();
            return;
        }
        draw(camera, partialTicks, reversedDepth, sceneDepth, width, height);
    }

    private static void draw(Camera camera, float partialTicks, boolean reversedDepth,
                             int sceneDepth, int width, int height) {
        try {
            var shader = ModShaders.LUMINOUS_MOTE_FABULOUS;
            if (!hasQueued() || camera == null || shader == null) return;
            float depthSign = 0.0f;
            if (sceneDepth == 0) {
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(reversedDepth ? GL11.GL_GEQUAL : GL11.GL_LEQUAL);
            } else {
                RenderSystem.disableDepthTest();
                depthSign = reversedDepth ? -1.0f : 1.0f;
            }
            RenderSystem.depthMask(false);
            RenderSystem.disableCull();
            RenderSystem.disableScissor();
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE,
                    GlStateManager.SourceFactor.ZERO, GlStateManager.DestFactor.ONE);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, TextureAtlas.LOCATION_PARTICLES);
            RenderSystem.setShaderTexture(1, sceneDepth);
            shader.safeGetUniform("SceneDepthSign").set(depthSign);
            shader.safeGetUniform("ScreenSize").set((float) width, (float) height);
            var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.PARTICLE);
            for (LuminousMoteParticle mote : MOTES) {
                mote.renderSignatureLate(buffer, camera, partialTicks);
            }
            var mesh = buffer.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
        } finally {
            clear();
        }
    }
}
