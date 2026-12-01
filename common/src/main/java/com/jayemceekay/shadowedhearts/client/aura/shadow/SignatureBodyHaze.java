package com.jayemceekay.shadowedhearts.client.aura.shadow;

import com.jayemceekay.shadowedhearts.client.ModShaders;
import com.jayemceekay.shadowedhearts.client.ClientEffects;
import com.jayemceekay.shadowedhearts.client.aura.shadow.style.ShadowAuraStyle;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/** Base-model vertices from one posed Cobblemon draw, consumed in the matching aura density pass. */
final class SignatureBodyHaze implements AutoCloseable {
    private static ByteBufferBuilder spare;
    private ByteBufferBuilder storage;
    private final BufferBuilder vertices;
    private final Matrix4f modelFromPosition;
    private final ResourceLocation texture;

    private SignatureBodyHaze(Matrix4f modelFromPosition, ResourceLocation texture) {
        this.modelFromPosition = modelFromPosition;
        this.texture = texture;
        storage = spare == null ? new ByteBufferBuilder(16384) : spare;
        spare = null;
        vertices = new BufferBuilder(storage, VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
    }

    @Nullable
    static SignatureBodyHaze capture(PoseStack pose, ResourceLocation texture) {
        if (texture == null || ModShaders.SHADOW_POKEMON_AURA_MASK == null) return null;
        Matrix4f modelFromPosition = new Matrix4f(pose.last().pose()).invert();
        return modelFromPosition.isFinite() ? new SignatureBodyHaze(modelFromPosition, texture) : null;
    }

    VertexConsumer tee(VertexConsumer original) {
        return VertexMultiConsumer.create(original, vertices);
    }

    /** Call before any additive smoke in the batch, with the posed draw's camera matrices active. */
    boolean draw(float strength, float animationTicks, boolean gui, @Nullable SignatureBodyRimBounds rimBounds) {
        if (storage == null) return false;
        try {
            var shader = ModShaders.SHADOW_POKEMON_AURA_MASK;
            if (shader == null || strength <= 0) return false;
            MeshData mesh = vertices.build();
            if (mesh == null) return false;
            try (mesh) {
                if (rimBounds != null) {
                    rimBounds.include(mesh);
                }
                int depthFunction = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
                boolean reversed = depthFunction == GL11.GL_GREATER || depthFunction == GL11.GL_GEQUAL;
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(reversed ? GL11.GL_GEQUAL : GL11.GL_LEQUAL);
                RenderSystem.depthMask(false);
                RenderSystem.disableCull();
                RenderSystem.disableBlend();
                RenderSystem.setShader(() -> shader);
                RenderSystem.setShaderTexture(0, texture);
                shader.safeGetUniform("HazeModelFromPosition").set(modelFromPosition);
                shader.safeGetUniform("HazeTime").set(animationTicks % 1200.0f);
                shader.safeGetUniform("HazeStrength").set(strength);
                shader.safeGetUniform("HazeDepthSign").set(reversed ? -1.0f : 1.0f);
                int divisor = ShadowPokemonAuraFBO.renderSettings(ShadowAuraStyle.SIGNATURE,
                        ClientEffects.auraPerformanceMode()).resolutionDivisor();
                shader.safeGetUniform("HazeDepthFootprint").set(0.53f / divisor);
                shader.safeGetUniform("HazeGui").set(gui ? 1.0f : 0.0f);
                try {
                    BufferUploader.drawWithShader(mesh);
                } finally {
                    RenderSystem.depthFunc(depthFunction);
                }
            }
            // Retain one fully consumed buffer on the render thread. Abandoned captures are freed.
            if (spare == null) {
                spare = storage;
                storage = null;
            }
            return true;
        } finally {
            close();
        }
    }

    @Override
    public void close() {
        if (storage != null) {
            storage.close();
            storage = null;
        }
    }
}
