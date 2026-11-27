package com.jayemceekay.shadowedhearts.mixin;

import com.cobblemon.mod.common.api.battles.model.actor.BattleActor;
import com.jayemceekay.shadowedhearts.common.snag.SnagBattleActions;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = BattleActor.class, remap = false)
public abstract class MixinBattleActorSnagActions {
    // ABA's HEAD injector sends its own choices and cancels the vanilla writer.
    @WrapMethod(method = "writeShowdownResponse()V")
    private void shadowedhearts$checkPendingSnagActions(Operation<Void> original) {
        SnagBattleActions.cancelCapturedChoices((BattleActor) (Object) this);
        original.call();
    }
}
