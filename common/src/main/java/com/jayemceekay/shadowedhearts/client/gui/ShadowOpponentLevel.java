package com.jayemceekay.shadowedhearts.client.gui;

import com.cobblemon.mod.common.api.battles.model.actor.ActorType;
import com.cobblemon.mod.common.client.CobblemonClient;
import com.cobblemon.mod.common.client.battle.ClientBattle;
import com.cobblemon.mod.common.client.battle.ClientBattlePokemon;
import com.cobblemon.mod.common.client.render.models.blockbench.PosableState;
import com.jayemceekay.shadowedhearts.common.shadow.SHAspects;
import com.jayemceekay.shadowedhearts.common.shadow.battle.ShadowBattleClientState;
import net.minecraft.client.Minecraft;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

public final class ShadowOpponentLevel {
    private ShadowOpponentLevel() {}

    public static String label(String original, int level, PosableState state) {
        if (level <= 0 || !state.getCurrentAspects().contains(SHAspects.SHADOW)) return original;
        var settings = ShadowBattleClientState.INSTANCE.current();
        var player = Minecraft.getInstance().player;
        if (settings == null || settings.opponentLevelOffset() < 0 || player == null) return original;
        var pokemon = findOpponent(CobblemonClient.INSTANCE.getBattle(), player.getUUID(), state);
        return pokemon == null ? original : format(level, pokemon.getUuid(), settings.opponentLevelOffset());
    }

    /** Entity labels identify the Pokémon by UUID. Return just the numeric text so each UI keeps its level prefix. */
    public static @Nullable String labelForPokemon(UUID pokemonId, int level) {
        if (level <= 0) return null;
        var settings = ShadowBattleClientState.INSTANCE.current();
        var player = Minecraft.getInstance().player;
        if (settings == null || settings.opponentLevelOffset() < 0 || player == null) return null;
        var pokemon = findOpponent(CobblemonClient.INSTANCE.getBattle(), player.getUUID(), null, pokemonId);
        if (pokemon == null || pokemon.getLevel() <= 0 || !pokemon.getState().getCurrentAspects().contains(SHAspects.SHADOW)) {
            return null;
        }
        return format(level, pokemonId, settings.opponentLevelOffset());
    }

    /** Cobblemon passes the active Pokémon's pose state into its HUD tile, without the owning actor. */
    static @Nullable ClientBattlePokemon findOpponent(@Nullable ClientBattle battle, UUID viewer, PosableState state) {
        return findOpponent(battle, viewer, state, null);
    }

    private static @Nullable ClientBattlePokemon findOpponent(@Nullable ClientBattle battle, UUID viewer,
                                                               @Nullable PosableState state, @Nullable UUID pokemonId) {
        if (battle == null || battle.getSpectating()) return null;
        var participant = battle.getParticipatingActor(viewer);
        if (participant == null || participant.getType() != ActorType.PLAYER) return null;

        var opponents = participant.getSide() == battle.getSide1() ? battle.getSide2() : battle.getSide1();
        for (var actor : opponents.getActors()) {
            if (actor.getType() != ActorType.NPC) continue;
            for (var active : actor.getActivePokemon()) {
                var pokemon = active.getBattlePokemon();
                if (pokemon != null && (pokemon.getState() == state || pokemon.getUuid().equals(pokemonId))) return pokemon;
            }
        }
        return null;
    }

    public static String format(int level, UUID pokemonId, int maxOffset) {
        if (maxOffset < 0 || level <= 0) return Integer.toString(level);
        int offset = maxOffset == 0 ? 0 : 1 + Math.floorMod(pokemonId.hashCode(), maxOffset);
        return Math.max(1, level - offset) + "+";
    }
}
