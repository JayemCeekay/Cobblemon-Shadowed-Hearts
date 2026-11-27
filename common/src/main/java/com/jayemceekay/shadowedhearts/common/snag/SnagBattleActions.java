package com.jayemceekay.shadowedhearts.common.snag;

import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.cobblemon.mod.common.battles.BagItemActionResponse;
import com.cobblemon.mod.common.battles.DefaultActionResponse;
import com.cobblemon.mod.common.battles.HealItemActionResponse;
import com.cobblemon.mod.common.battles.MoveActionResponse;
import com.cobblemon.mod.common.battles.PassActionResponse;
import com.cobblemon.mod.common.battles.ShiftActionResponse;
import com.cobblemon.mod.common.battles.ShowdownActionResponse;
import com.cobblemon.mod.common.battles.SwitchActionResponse;
import com.jayemceekay.shadowedhearts.cobblemon.battles.CallActionResponse;
import com.jayemceekay.shadowedhearts.common.shadow.SHAspects;
import com.jayemceekay.shadowedhearts.integration.rctmod.RCTItemDebit;

import java.util.List;

public final class SnagBattleActions {
    private SnagBattleActions() {}

    public static void cancelCapturedChoices(BattleActor actor) {
        // A ForcePass response consumes the next entry in this queue. Keep its position.
        cancelInvalidItems(actor.getExpectingPassActions());
        var responses = actor.getResponses();
        cancelInvalidItems(responses);

        var request = actor.getRequest();
        boolean moveRequest = request != null && !request.getWait() && request.getActive() != null
                && !request.getActive().isEmpty() && !request.getForceSwitch().contains(true);

        // ABA 1.5 validates a flat copy but serializes these per-slot choices directly.
        if (actor instanceof MultiAttackResponses multi) {
            var slots = multi.shadowedhearts$getMultiAttackResponses();
            for (int slot = 0; slot < slots.size(); slot++) {
                var choices = slots.get(slot);
                if (choices.isEmpty()) continue;
                boolean captured = moveRequest && isCapturedShadow(actor, slot);
                var primary = choices.getFirst();
                if (refundInvalidItem(primary) || (captured && requiresActivePokemon(primary))) {
                    choices.set(0, PassActionResponse.INSTANCE);
                }
                // ABA only accepts moves as extra actions. A cancelled extra cannot become a pass.
                var extras = choices.subList(1, choices.size());
                if (captured) {
                    extras.forEach(RCTItemDebit::refund);
                    extras.clear();
                } else {
                    extras.removeIf(SnagBattleActions::refundInvalidItem);
                }
            }
            return;
        }
        if (!moveRequest) return;
        var active = actor.getActivePokemon();
        for (int slot = 0; slot < Math.min(active.size(), responses.size()); slot++) {
            if (isCapturedShadow(actor, slot) && requiresActivePokemon(responses.get(slot))) {
                responses.set(slot, PassActionResponse.INSTANCE);
            }
        }
    }

    private static boolean isCapturedShadow(BattleActor actor, int slot) {
        var active = actor.getActivePokemon();
        if (slot >= active.size()) return false;
        var member = active.get(slot).getBattlePokemon();
        return member != null && member.getGone() && member.getEffectedPokemon().getAspects().contains(SHAspects.SHADOW);
    }

    private static boolean requiresActivePokemon(ShowdownActionResponse response) {
        // Trainers can still act, including using an item on a different teammate or forfeiting.
        return response instanceof MoveActionResponse || response instanceof SwitchActionResponse
                || response instanceof ShiftActionResponse || response instanceof DefaultActionResponse
                || response instanceof CallActionResponse || response instanceof HealItemActionResponse;
    }

    private static void cancelInvalidItems(List<ShowdownActionResponse> responses) {
        for (int index = 0; index < responses.size(); index++) {
            if (refundInvalidItem(responses.get(index))) responses.set(index, PassActionResponse.INSTANCE);
        }
    }

    private static boolean refundInvalidItem(ShowdownActionResponse response) {
        if (!(response instanceof BagItemActionResponse item) || !item.getTarget().getGone()) return false;
        RCTItemDebit.refund(item);
        return true;
    }
}
