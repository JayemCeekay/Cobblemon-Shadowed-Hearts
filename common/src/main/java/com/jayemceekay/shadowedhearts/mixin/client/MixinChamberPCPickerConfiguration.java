package com.jayemceekay.shadowedhearts.mixin.client;

import com.cobblemon.mod.common.client.gui.pc.PCGUIConfiguration;
import com.jayemceekay.shadowedhearts.client.gui.ChamberPCPickerConfiguration;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = PCGUIConfiguration.class, remap = false)
public abstract class MixinChamberPCPickerConfiguration {
    // Cobblemon enables the party when initializing or closing its PC wallpaper panel.
    @ModifyVariable(method = "setShowParty", at = @At("HEAD"), argsOnly = true)
    private boolean shadowedhearts$keepPartyHiddenInChamberPicker(boolean showParty) {
        return showParty && !((Object) this instanceof ChamberPCPickerConfiguration);
    }
}
