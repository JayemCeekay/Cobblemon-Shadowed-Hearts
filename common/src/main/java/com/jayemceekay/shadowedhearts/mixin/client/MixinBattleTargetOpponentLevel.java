package com.jayemceekay.shadowedhearts.mixin.client;

import com.cobblemon.mod.common.client.battle.ClientBattlePokemon;
import com.cobblemon.mod.common.client.gui.battle.subscreen.BattleTargetSelection;
import com.jayemceekay.shadowedhearts.client.gui.ShadowOpponentLevel;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BattleTargetSelection.TargetTile.class, remap = false)
public abstract class MixinBattleTargetOpponentLevel {
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE",
            target = "Ljava/lang/String;valueOf(I)Ljava/lang/String;"), allow = 1)
    private String shadowedhearts$formatOpponentLevel(String original, @Local ClientBattlePokemon pokemon) {
        return ShadowOpponentLevel.label(original, pokemon.getLevel(), pokemon.getState());
    }
}
