package com.jayemceekay.shadowedhearts.integration.rctmod;

import com.cobblemon.mod.common.api.pokemon.PokemonProperties;
import com.cobblemon.mod.common.api.properties.CustomPokemonProperty;
import com.cobblemon.mod.common.util.StringExtensionsKt;
import com.gitlab.srcmc.rctapi.api.errors.RCTError;
import com.gitlab.srcmc.rctapi.api.errors.RCTErrors;
import com.gitlab.srcmc.rctapi.api.models.PokemonModel;
import com.jayemceekay.shadowedhearts.pokemon.properties.ShadowEncounterMoves;

import java.util.ArrayList;
import java.util.List;

/** The optional list of Cobblemon custom properties on one RCT team member. */
public interface RCTPokemonProperties {
    String[] shadowedhearts$getProperties();

    static List<CustomPokemonProperty> parse(PokemonModel model, RCTErrors<?> errors) {
        String[] entries = ((RCTPokemonProperties) model).shadowedhearts$getProperties();
        if (entries == null || entries.length == 0) return List.of();

        List<CustomPokemonProperty> properties = new ArrayList<>();
        for (int i = 0; i < entries.length; i++) {
            String entry = entries[i];
            try {
                String expression = entry == null ? "" : entry.trim();
                if (expression.isEmpty() || StringExtensionsKt.splitMap(expression, " ", "=").size() != 1) {
                    throw new IllegalArgumentException("Expected one custom property per entry");
                }
                var parsed = PokemonProperties.Companion.parse(expression).getCustomProperties();
                if (parsed.isEmpty()) {
                    throw new IllegalArgumentException("Expected a registered Cobblemon custom property");
                }
                for (var property : parsed) {
                    if (property instanceof ShadowEncounterMoves moves) moves.validateRegistered();
                    properties.add(property);
                }
            } catch (RuntimeException invalid) {
                errors.add(RCTError.of("Invalid properties[" + i + "] '" + entry + "' on " + model.getSpecies()
                        + ": " + invalid.getMessage(), invalid));
                return List.of();
            }
        }
        return properties;
    }
}
