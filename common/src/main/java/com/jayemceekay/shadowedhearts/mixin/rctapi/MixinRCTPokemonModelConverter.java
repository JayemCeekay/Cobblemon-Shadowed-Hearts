package com.jayemceekay.shadowedhearts.mixin.rctapi;

import com.cobblemon.mod.common.pokemon.Pokemon;
import com.gitlab.srcmc.rctapi.api.errors.RCTError;
import com.gitlab.srcmc.rctapi.api.errors.RCTErrors;
import com.gitlab.srcmc.rctapi.api.models.PokemonModel;
import com.jayemceekay.shadowedhearts.common.shadow.ShadowHeartGaugeInitialization;
import com.jayemceekay.shadowedhearts.integration.rctmod.RCTPokemonProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "com.gitlab.srcmc.rctapi.api.models.converter.PokemonModelConverter", remap = false)
public abstract class MixinRCTPokemonModelConverter {
    @Inject(method = "toTarget(Lcom/gitlab/srcmc/rctapi/api/models/PokemonModel;"
            + "Lcom/gitlab/srcmc/rctapi/api/errors/RCTErrors;)Lcom/cobblemon/mod/common/pokemon/Pokemon;",
            at = @At("RETURN"))
    private void shadowedhearts$applyProperties(PokemonModel model, RCTErrors<?> errors, CallbackInfoReturnable<Pokemon> cir) {
        var properties = RCTPokemonProperties.parse(model, errors);
        if (properties.isEmpty()) return;

        Pokemon pokemon = cir.getReturnValue();
        try {
            ShadowHeartGaugeInitialization.applyProperties(pokemon, () -> properties.forEach(property -> property.apply(pokemon)));
        } catch (RuntimeException invalid) {
            // RCT registers its template before checking accumulated errors. Discard a partially applied template.
            errors.add(RCTError.of("Could not apply properties on " + model.getSpecies(), invalid)).check();
        }
    }
}
