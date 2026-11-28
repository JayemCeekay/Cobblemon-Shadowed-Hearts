package com.jayemceekay.shadowedhearts.mixin.rctapi;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.gitlab.srcmc.rctapi.api.errors.RCTErrors;
import com.gitlab.srcmc.rctapi.api.models.PokemonModel;
import com.jayemceekay.shadowedhearts.integration.rctmod.RCTPokemonProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.gitlab.srcmc.rctapi.api.models.converter.PokemonPropertiesModelConverter", remap = false)
public abstract class MixinRCTPokemonPropertiesModelConverter {
    @Inject(method = "toTarget(Lcom/gitlab/srcmc/rctapi/api/models/PokemonModel;"
            + "Lcom/gitlab/srcmc/rctapi/api/errors/RCTErrors;)Lcom/cobblemon/mod/common/api/pokemon/PokemonProperties;",
            at = @At("RETURN"))
    private void shadowedhearts$includeProperties(PokemonModel model, RCTErrors<?> errors, CallbackInfoReturnable<PokemonProperties> cir) {
        cir.getReturnValue().getCustomProperties().addAll(RCTPokemonProperties.parse(model, errors));
    }
}
