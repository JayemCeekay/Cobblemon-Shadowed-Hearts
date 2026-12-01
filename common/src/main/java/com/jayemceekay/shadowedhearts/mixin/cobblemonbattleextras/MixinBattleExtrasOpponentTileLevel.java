package com.jayemceekay.shadowedhearts.mixin.cobblemonbattleextras;

import com.cobblemon.mod.common.api.pokedex.PokedexEntryProgress;
import com.cobblemon.mod.common.client.battle.ActiveClientBattlePokemon;
import com.jayemceekay.shadowedhearts.client.gui.ShadowOpponentLevel;
import com.jayemceekay.shadowedhearts.common.shadow.SHAspects;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "name.modid.client.CustomBattleTileRenderer", remap = false)
public abstract class MixinBattleExtrasOpponentTileLevel {
    @Unique private static String shadowedhearts$levelLabel;

    @WrapMethod(method = "renderTile")
    private static void shadowedhearts$withTileLevel(GuiGraphics graphics, float delta, ActiveClientBattlePokemon active,
                                                     boolean left, int rank, PokedexEntryProgress dexState,
                                                     boolean command, boolean hovered, boolean compact, Operation<Void> original) {
        String previous = shadowedhearts$levelLabel;
        var pokemon = active.getBattlePokemon();
        shadowedhearts$levelLabel = pokemon != null && pokemon.getState().getCurrentAspects().contains(SHAspects.SHADOW)
                ? ShadowOpponentLevel.labelForPokemon(pokemon.getUuid(), pokemon.getLevel()) : null;
        if (shadowedhearts$levelLabel != null) shadowedhearts$levelLabel = "Lv." + shadowedhearts$levelLabel;
        try {
            original.call(graphics, delta, active, left, rank, dexState, command, hovered, compact);
        } finally {
            shadowedhearts$levelLabel = previous;
        }
    }

    @ModifyVariable(method = "renderNameRow", at = @At("LOAD"), name = "levelText", require = 2, allow = 2)
    private static String shadowedhearts$formatTileLevel(String original) {
        return shadowedhearts$levelLabel != null ? shadowedhearts$levelLabel : original;
    }
}
