package com.jayemceekay.shadowedhearts.mixin.rctapi;

import com.google.gson.annotations.SerializedName;
import com.jayemceekay.shadowedhearts.integration.rctmod.RCTPokemonProperties;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "com.gitlab.srcmc.rctapi.api.models.PokemonModel", remap = false)
public abstract class MixinRCTPokemonModel implements RCTPokemonProperties {
    @Unique
    @SerializedName("properties")
    private String[] shadowedhearts$properties;

    @Override
    public String[] shadowedhearts$getProperties() {
        return shadowedhearts$properties;
    }
}
