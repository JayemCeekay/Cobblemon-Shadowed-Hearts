package com.jayemceekay.shadowedhearts.mixin.rctapi;

import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.battles.ActiveBattlePokemon;
import com.gitlab.srcmc.rctapi.api.models.Gimmicks;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowAspectUtil;
import com.jayemceekay.shadowedhearts.config.ShadowedHeartsConfigs;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.gitlab.srcmc.rctapi.api.ai.RCTBattleAI", remap = false)
public abstract class MixinRCTBattleAI {
    @ModifyExpressionValue(method = "choose", at = @At(value = "INVOKE",
            target = "Lcom/gitlab/srcmc/rctapi/api/trainer/TrainerNPC$GimmicksMap;of("
                    + "Lcom/cobblemon/mod/common/pokemon/Pokemon;)Lcom/gitlab/srcmc/rctapi/api/models/Gimmicks;"))
    private Gimmicks shadowedhearts$restrictTrainerGimmicks(Gimmicks configured,
                                                           @Local(argsOnly = true) ActiveBattlePokemon active) {
        // RCT looks up the original team member, but the battle copy may have been made Shadow.
        if (active.getActor().getType() != ActorType.NPC
                || !ShadowAspectUtil.hasShadowAspect(active.getBattlePokemon().getEffectedPokemon())) {
            return configured;
        }

        // RCT derives these two activation choices anew each turn, prioritizing Dynamax over Tera.
        var config = ShadowedHeartsConfigs.getInstance().getShadowConfig();
        return new Gimmicks(config.shadowCanTerastallize() ? configured.tera() : null,
                config.shadowCanDynamax() && configured.dynamax(), configured.gmax());
    }
}
