package com.jayemceekay.shadowedhearts.mixin.client;

import com.cobblemon.mod.common.client.gui.battle.BattleOverlay;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.jayemceekay.shadowedhearts.client.gui.ShadowOpponentLevel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BattleOverlay.class, remap = false)
public abstract class MixinBattleOverlayOpponentLevel {
    @ModifyExpressionValue(method = "drawBattleTile", at = @At(value = "INVOKE",
            target = "Ljava/lang/String;valueOf(I)Ljava/lang/String;"), allow = 1)
    private String shadowedhearts$formatOpponentLevel(String original, @Local(argsOnly = true, ordinal = 0) int level,
                                                       @Local(argsOnly = true) PosableState state) {
        return ShadowOpponentLevel.label(original, level, state);
    }
}
