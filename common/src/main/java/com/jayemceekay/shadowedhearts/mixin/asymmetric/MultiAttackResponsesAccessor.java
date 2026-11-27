package com.jayemceekay.shadowedhearts.mixin.asymmetric;

import com.cobblemon.mod.common.battles.ShowdownActionResponse;
import com.jayemceekay.shadowedhearts.common.snag.MultiAttackResponses;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

@Pseudo
@Mixin(targets = "com.necro.asymmetric.battles.common.api.actor.MultiAttackBattleActor", remap = false)
public interface MultiAttackResponsesAccessor extends MultiAttackResponses {
    @Override
    @Invoker("getMultiAttackResponses")
    List<List<ShowdownActionResponse>> shadowedhearts$getMultiAttackResponses();
}
