package com.jayemceekay.shadowedhearts.mixin.cobblemonbattleextras;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import com.jayemceekay.shadowedhearts.client.gui.ShadowOpponentLevel;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowAspectUtil;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "name.modid.client.BattleEntityOverlayRenderer", remap = false)
public abstract class MixinBattleExtrasEntityLevel {
    @Unique private static String shadowedhearts$levelLabel;

    @WrapMethod(method = "renderBattleOverlay")
    private static void shadowedhearts$withEntityLevel(Entity entity, PoseStack pose, MultiBufferSource buffers,
                                                       Camera camera, float delta, double x, double y, double z,
                                                       Operation<Void> original) {
        String previous = shadowedhearts$levelLabel;
        shadowedhearts$levelLabel = entity instanceof PokemonEntity pokemon && ShadowAspectUtil.hasShadowAspect(pokemon.getPokemon())
                ? ShadowOpponentLevel.labelForPokemon(pokemon.getPokemon().getUuid(), pokemon.getPokemon().getLevel()) : null;
        if (shadowedhearts$levelLabel != null) shadowedhearts$levelLabel = "Lv." + shadowedhearts$levelLabel;
        try {
            original.call(entity, pose, buffers, camera, delta, x, y, z);
        } finally {
            shadowedhearts$levelLabel = previous;
        }
    }

    // The four nameplate layouts each measure their own level string before the shared final draw.
    @ModifyVariable(method = "renderNameAndLevel", at = @At("LOAD"), name = "levelText", require = 5, allow = 5)
    private static String shadowedhearts$formatEntityLevel(String original) {
        return shadowedhearts$levelLabel != null ? shadowedhearts$levelLabel : original;
    }
}
