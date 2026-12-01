package com.jayemceekay.shadowedhearts.client.aura.shadow;

import com.jayemceekay.shadowedhearts.client.ModShaders;
import com.jayemceekay.shadowedhearts.client.render.DensityFboPipeline.PixelBounds;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.MeshData;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.nio.ByteBuffer;

/** Bounds of the posed vertices submitted to one body mask, in its density target's coordinates. */
final class SignatureBodyRimBounds {
    private final Matrix4f clipFromPosition;
    private final Vector4f clip = new Vector4f();
    private float minU = Float.POSITIVE_INFINITY, minV = Float.POSITIVE_INFINITY;
    private float maxU = Float.NEGATIVE_INFINITY, maxV = Float.NEGATIVE_INFINITY;
    private boolean full;

    SignatureBodyRimBounds(Matrix4f clipFromPosition) {
        this.clipFromPosition = clipFromPosition;
    }

    @Nullable
    static SignatureBodyRimBounds forCurrentView() {
        if (ModShaders.SHADOW_POKEMON_AURA_BODY_RIM == null) return null;
        return new SignatureBodyRimBounds(new Matrix4f(RenderSystem.getProjectionMatrix())
                .mul(RenderSystem.getModelViewMatrix()));
    }

    void include(MeshData mesh) {
        // Shader packs can extend the requested entity format when constructing the buffer.
        var state = mesh.drawState();
        include(mesh.vertexBuffer(), state.vertexCount(), state.format().getVertexSize());
    }

    void include(ByteBuffer vertices, int vertexCount, int stride) {
        if (full || vertexCount == 0) return;
        float minX = Float.POSITIVE_INFINITY, minY = minX, minZ = minX;
        float maxX = Float.NEGATIVE_INFINITY, maxY = maxX, maxZ = maxX;
        int offset = vertices.position();
        for (int i = 0; i < vertexCount; i++, offset += stride) {
            float x = vertices.getFloat(offset);
            float y = vertices.getFloat(offset + 4);
            float z = vertices.getFloat(offset + 8);
            minX = Math.min(x, minX);
            minY = Math.min(y, minY);
            minZ = Math.min(z, minZ);
            maxX = Math.max(x, maxX);
            maxY = Math.max(y, maxY);
            maxZ = Math.max(z, maxZ);
        }
        float left = Float.POSITIVE_INFINITY, bottom = left;
        float right = Float.NEGATIVE_INFINITY, top = right;
        for (int corner = 0; corner < 8; corner++) {
            clip.set((corner & 1) == 0 ? minX : maxX, (corner & 2) == 0 ? minY : maxY,
                    (corner & 4) == 0 ? minZ : maxZ, 1.0f);
            clipFromPosition.transform(clip);
            // A box crossing a depth clip plane can contain visible vertices beyond its projected corners.
            // Checking both depth planes also covers reversed-depth projections.
            if (!clip.isFinite() || clip.w <= 0.00001f || Math.abs(clip.z) >= clip.w) {
                full = true;
                return;
            }
            float u = 0.5f + 0.5f * clip.x / clip.w;
            float v = 0.5f + 0.5f * clip.y / clip.w;
            left = Math.min(left, u);
            bottom = Math.min(bottom, v);
            right = Math.max(right, u);
            top = Math.max(top, v);
        }
        if (right < 0 || left > 1 || top < 0 || bottom > 1) return;
        minU = Math.min(minU, left);
        minV = Math.min(minV, bottom);
        maxU = Math.max(maxU, right);
        maxV = Math.max(maxV, top);
    }

    @Nullable
    PixelBounds pixels(int width, int height, float radius) {
        if (full) return new PixelBounds(0, 0, width, height);
        if (maxU < minU) return null;
        int padding = (int) Math.ceil(radius) + 1;
        return new PixelBounds(
                (int) Math.floor(Math.max(0, minU * width - padding)),
                (int) Math.floor(Math.max(0, minV * height - padding)),
                (int) Math.ceil(Math.min(width, maxU * width + padding)),
                (int) Math.ceil(Math.min(height, maxV * height + padding)));
    }
}
