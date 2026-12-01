package com.jayemceekay.shadowedhearts.mixin.client;

import com.cobblemon.mod.common.client.render.models.blockbench.PosableModel;
import com.cobblemon.mod.common.client.render.models.blockbench.pose.Bone;
import com.cobblemon.mod.common.client.render.models.blockbench.repository.RenderContext;
import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.jayemceekay.shadowedhearts.client.aura.shadow.ShadowPokemonAuraGuiRenderer;
import com.jayemceekay.shadowedhearts.client.aura.shadow.ShadowPokemonAuraSystem;
import com.jayemceekay.shadowedhearts.client.ball.DarkBallCaptureVfx;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = PosableModel.class, remap = false)
public abstract class MixinPosableModelAuraMask {

    @WrapOperation(
            method = "render(Lcom/cobblemon/mod/common/client/render/models/blockbench/repository/RenderContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/cobblemon/mod/common/client/render/models/blockbench/pose/Bone;render(Lcom/cobblemon/mod/common/client/render/models/blockbench/repository/RenderContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V",
                    ordinal = 0
            ),
            require = 1,
            allow = 1
    )
    private void shadowedhearts$captureBaseModel(Bone rootPart, RenderContext context, PoseStack stack,
                                                 VertexConsumer buffer, int light, int overlay, int color,
                                                 Operation<Void> original) {
        // Cobblemon draws the base skin here. Overlay layers render the root again below this call.
        if (context.getEntity() instanceof PokemonEntity pokemon) {
            VertexConsumer consumer = ShadowPokemonAuraSystem.beginRenderedModelAnchorCapture(pokemon, context, stack, rootPart, buffer);
            DarkBallCaptureVfx.beginModelSnapshotCapture(pokemon, stack, rootPart);
            try {
                original.call(rootPart, context, stack, consumer, light, overlay, color);
            } finally {
                ShadowPokemonAuraSystem.endRenderedModelAnchorCapture(pokemon);
                DarkBallCaptureVfx.endModelSnapshotCapture(pokemon);
            }
        } else if (context.getEntity() == null) {
            VertexConsumer consumer = ShadowPokemonAuraGuiRenderer.beginRenderedModelCapture(context, stack, rootPart, buffer);
            try {
                original.call(rootPart, context, stack, consumer, light, overlay, color);
            } finally {
                ShadowPokemonAuraGuiRenderer.endRenderedModelCapture();
            }
        } else {
            original.call(rootPart, context, stack, buffer, light, overlay, color);
        }
    }
}
